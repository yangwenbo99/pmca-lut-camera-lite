package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.Camera;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.SurfaceHolder;
import java.lang.reflect.*;
import java.util.ArrayList;

/** Camera-looper coordinator; native processing owns its buffers on a separate worker. */
final class CameraSession {
    interface Listener {
        void status(String stage,String detail,boolean ready);
        void image(Bitmap image);
        void prepared();
        void model(String value);
        void display(boolean sonyGraphics,Runnable ready);
        void graphics();
        void closed();
        void event(String name,String detail);
        void settings(CameraSettings settings);
        void panel(ControlPanel panel);
        void controlHint(String text);
        void controlsMenu();
        void displayToggle();
        void viewfinder(ViewfinderState value);
        void adjustment(String key);
        void focusHold(boolean active);
    }
    private interface Operation {void run()throws Exception;}
    interface LutTask {void run(LutCapture capture)throws Exception;void done(String error);}
    interface OutputChange {void done(String error);}
    interface GalleryChange {void done(String error);}
    private interface Callback {void call(Object[] args)throws Exception;}
    private final Context context;
    private final Listener listener;
    private final HandlerThread thread=new HandlerThread("lite-camera"),processor=new HandlerThread("lite-process");
    private final Handler work,processing;
    private final CaptureAttempt attempt;
    private final ArrayList<Object> callbacks=new ArrayList<Object>();
    private final Object deliveries=new Object();
    private volatile boolean closing,released,readyForInput,inputInitialized;
    private volatile int readyGeneration;
    private boolean preparing,prepared,opened,focusHeld,waitingPreview,automaticPreview;
    private boolean waitingRearm;
    private boolean lutBusy;
    private boolean browsing;
    private int rearmShot;
    private Object shutterCallback,previewCallback;
    private final CameraSettingsReader settingsReader=new CameraSettingsReader();
    private boolean settingsPolling,settingsQueued,refreshBindings;
    private int settingsKey=-1;
    private String settingsSignature;
    private Object cameraEx,review;
    private Camera camera;
    private LutCapture pipeline;
    private ShootingControls controls;
    private InputBatch pendingInput;
    private int adjustmentRevision;
    private final FocusFeedback feedback=new FocusFeedback();
    private java.util.List<int[]> afFrames=new ArrayList<int[]>();
    private CameraSettings overlaySettings;
    private String afMode,focusSignature;
    private int grid=-1;
    private boolean nativeAfDone;
    private String previousResult="";
    private String stage="Starting";
    private long stageAt=SystemClock.elapsedRealtime();

    CameraSession(Context context,Listener listener){
        this.context=context;this.listener=listener;
        thread.start();processor.start();work=new Handler(thread.getLooper());processing=new Handler(processor.getLooper());
        attempt=new CaptureAttempt(new CaptureAttempt.Driver(){
            public void take()throws Exception{invoke("burstableTakePicture");}
            public void cancel()throws Exception{invoke("cancelTakePicture");}
            public void release(){releaseCamera();}
            public void event(String name,String detail){CameraSession.this.event(name,detail);}
        });
    }
    static Throwable cause(Throwable e){while(e instanceof InvocationTargetException&&e.getCause()!=null)e=e.getCause();return e;}
    static Object objectMethod(Object proxy,Method method,Object[] args){
        if("hashCode".equals(method.getName()))return System.identityHashCode(proxy);
        if("equals".equals(method.getName()))return proxy==args[0];return "LutLiteCallback";
    }
    private void event(String name,String detail){listener.event(name,"thread="+Thread.currentThread().getName()+" "+detail);}
    private void submit(final String label,final Operation action){synchronized(deliveries){
        pendingInput=null; // Ordered commands/callbacks fence adjustment coalescing.
        work.post(new Runnable(){public void run(){
        if(released)return;
        try{action.run();}catch(Throwable e){event(label+"_error","stage="+stage+" "+cause(e));listener.status("Error",label+" / "+stage+": "+cause(e)+". Use Exit to leave.",false);}
    }});}}
    private void stage(String name,String detail){
        long now=SystemClock.elapsedRealtime();event("stage_end",stage+" ms="+(now-stageAt));stage=name;stageAt=now;
        event("stage_begin",name);listener.status(name,detail,"Ready".equals(name)&&!closing);
    }
    private Object invoke(String name)throws Exception{return cameraEx.getClass().getMethod(name).invoke(cameraEx);}
    private void listen(Object owner,String setter,final String typeName,final Callback callback)throws Exception{
        Class<?> type=Class.forName(typeName);
        Object proxy=Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},new InvocationHandler(){
            public Object invoke(Object p,Method method,Object[] args){
                if(method.getDeclaringClass()==Object.class)return objectMethod(p,method,args);
                try{
                    final Object[] values=args==null?null:args.clone();
                    if(values!=null)for(int i=0;i<values.length;i++)if(values[i] instanceof int[])values[i]=((int[])values[i]).clone();
                    final Object[] copied=typeName.endsWith("$FocusAreaListener")?
                        new Object[]{args[0]==null?null:args[0].getClass().getField("focusAreaMode").get(args[0]),ViewfinderState.frames(args[0])}:values;
                    submit("callback",new Operation(){public void run()throws Exception{callback.call(copied);}});
                }catch(Exception e){event("callback_invalid",typeName+" "+e);}
                return null;
            }
        });
        owner.getClass().getMethod(setter,type).invoke(owner,proxy);callbacks.add(proxy);
    }
    private void optional(String setter,String type,Callback callback){
        try{listen(cameraEx,setter,"com.sony.scalar.hardware.CameraEx$"+type,callback);}
        catch(Exception e){event("listener_unavailable",setter+" "+cause(e));}
    }
    void prepare(){submit("prepare",new Operation(){public void run()throws Exception{
        if(preparing||closing)return;preparing=true;
        try{
            Class<?> props=Class.forName("com.sony.scalar.sysutil.ScalarProperties");
            for(String field:new String[]{"PROP_MODEL_NAME","PROP_VERSION_PLATFORM"})try{
                String value=(String)props.getMethod("getString",String.class).invoke(null,props.getField(field).get(null));
                event("device",field+"="+value);
                if("PROP_MODEL_NAME".equals(field))listener.model(value);
                if("PROP_VERSION_PLATFORM".equals(field))automaticPreview=CaptureStartup.automaticPreview(value);
            }catch(Exception e){event("device_unavailable",field+" "+cause(e));}
            event("startup_profile",automaticPreview?"sony_api=0/1 preview=automatic defaults=null graphics=plain_android order=camera_lut_raw":"sony_api=newer_or_unknown preview=explicit defaults=auto_release_lock graphics=sony order=display_lut_camera_raw");
            try{event("firmware",String.valueOf(props.getMethod("getFirmwareVersion").invoke(null)));}catch(Exception e){event("firmware_unavailable",cause(e).toString());}
            pipeline=new LutCapture(context,new LutCapture.Host(){
                public void event(String name,String detail){CameraSession.this.event(name,detail);}
                public void stage(String name,String detail){CameraSession.this.stage(name,detail);}
                public void raw(Object raw,int shot){receiveRaw(raw,shot);}
            });
            if(closing){attempt.close();return;}
            stage("Preparing display",automaticPreview?"Plain Android display / Capture Test path":"Initializing Sony graphics before camera open");
            listener.display(!automaticPreview,new Runnable(){public void run(){prepareAssets();}});
        }catch(Throwable e){attempt.close();if(e instanceof Exception)throw (Exception)e;throw new RuntimeException(e);}
    }});}
    private void prepareAssets(){submit("prepare",new Operation(){public void run()throws Exception{
        if(closing||prepared)return;
        try{
            // Keep the camera-before-native-LUT order on the legacy path.
            if(automaticPreview){prepared=true;listener.prepared();return;}
            pipeline.prepare();
            if(closing){attempt.close();return;}
            prepared=true;event("assets_ready","camera_open=false");listener.prepared();
        }catch(Throwable e){attempt.close();if(e instanceof Exception)throw (Exception)e;throw new RuntimeException(e);}
    }});}
    void open(final SurfaceHolder holder){submit("open",new Operation(){public void run()throws Exception{
        if(!prepared||opened||closing)return;opened=true;
        try{
            stage("Opening camera","Original-colour live view / "+pipeline.lutName());
            Class<?> type=Class.forName("com.sony.scalar.hardware.CameraEx"),optionsType=Class.forName("com.sony.scalar.hardware.CameraEx$OpenOptions");
            Object options=optionsType.newInstance();
            // API 0/1 follows Capture Test 0.4; newer APIs retain explicit preview.
            optionsType.getMethod("setPreview",boolean.class).invoke(options,automaticPreview);
            String openSettings="inherit=default media=default";
            if(automaticPreview){
                optionsType.getMethod("setInheritSetting",boolean.class).invoke(options,true);
                String[] media=(String[])Class.forName("com.sony.scalar.provider.AvindexStore").getMethod("getExternalMediaIds").invoke(null);
                if(media==null||media.length==0)throw new IllegalStateException("No memory card");
                optionsType.getMethod("setTargetMedia",String.class).invoke(options,media[0]);
                openSettings="inherit=true media="+media[0];
            }
            if(closing){attempt.close();return;}
            long start=SystemClock.elapsedRealtime();event("open_begin","preview="+automaticPreview+" "+openSettings);
            cameraEx=type.getMethod("open",int.class,optionsType).invoke(null,0,options);
            camera=(Camera)invoke("getNormalCamera");event("open_return","ms="+(SystemClock.elapsedRealtime()-start));
            if(closing){attempt.close();return;}
            installShutter(1);
            optional("setAutoISOSensitivityListener","AutoISOSensitivityListener",new Callback(){public void call(Object[] args){
                int value=((Number)args[0]).intValue();settingsReader.autoIso(value);
                if(overlaySettings!=null&&"0".equals(overlaySettings.raw("iso-sensitivity"))){
                    CameraSettings snapshot=overlaySettings.withAutoIso(value);String signature=snapshot.signature();
                    if(!signature.equals(settingsSignature)){overlaySettings=snapshot;settingsSignature=signature;listener.settings(snapshot);}
                }
            }});
            optional("setAutoFocusStartListener","AutoFocusStartListener",new Callback(){public void call(Object[] args){event("af_start","");feedback.start();publishViewfinder();}});
            optional("setAutoFocusDoneListener","AutoFocusDoneListener",new Callback(){public void call(Object[] args){
                nativeAfDone=true;event("af_done","status="+args[0]);feedback.done(((Number)args[0]).intValue(),args.length>1&&args[1] instanceof int[]?(int[])args[1]:null);publishViewfinder();
            }});
            optional("setFocusAreaListener","FocusAreaListener",new Callback(){@SuppressWarnings("unchecked") public void call(Object[] args){
                afMode=args[0]==null?null:args[0].toString();afFrames=(java.util.List<int[]>)args[1];feedback.areas(afMode,afFrames);
                event("af_areas","mode="+afMode+" count="+afFrames.size());publishViewfinder();
            }});
            installPreview(0);
            try{
                Class<?> reviewType=Class.forName("com.sony.scalar.hardware.CameraEx$AutoPictureReviewControl");review=reviewType.newInstance();
                listen(review,"setPictureReviewStartListener","com.sony.scalar.hardware.CameraEx$PictureReviewStartListener",new Callback(){public void call(Object[] args){event("review_start","");}});
                type.getMethod("setAutoPictureReviewControl",reviewType).invoke(cameraEx,review);
            }catch(Exception e){event("review_listener_unavailable",cause(e).toString());}
            camera.setErrorCallback(new Camera.ErrorCallback(){public void onError(int error,Camera owner){event("camera_error","code="+error);listener.status("Camera error",String.valueOf(error)+". Use Exit to leave.",false);}});
            camera.setPreviewDisplay(holder);
            Camera.Parameters params=camera.getParameters();StringBuilder values=new StringBuilder();
            for(String key:new String[]{"scene-mode","drive-mode","storage-fmt","picture-size","jpeg-quality","focus-mode","af-mode","focus-area-type","focus-area-type-values"})values.append(key).append('=').append(params.get(key)).append(' ');
            event("parameters",values.toString());
            if(closing){attempt.close();return;}
            pipeline.preflight();
            if(automaticPreview){
                pipeline.prepare();event("assets_ready","camera_open=true");
                if(closing){attempt.close();return;}
            }
            pipeline.configure(cameraEx,camera,automaticPreview);
            if(closing){attempt.close();return;}
            if(automaticPreview){
                // Its initial callback can precede listener installation. The
                // working Capture Test path does not wait for a second event.
                finishOpen();return;
            }
            stage("Starting live view","Waiting for preview-start callback");waitingPreview=true;
            event("preview_request_begin","");camera.startPreview();event("preview_request_done","");
            work.postDelayed(new Runnable(){public void run(){submit("preview_timeout",new Operation(){public void run()throws Exception{
                if(!waitingPreview||released||closing)return;
                waitingPreview=false;event("preview_start_timeout","after_ms=10000");attempt.close();
                listener.status("Error","No preview-start callback after 10 seconds. Use Exit to leave.",false);
            }});}},10000);
        }catch(Throwable e){attempt.close();if(e instanceof Exception)throw (Exception)e;throw new RuntimeException(e);}
    }});}
    private void finishOpen()throws Exception{
        if(closing){attempt.close();return;}
        try{
            pipeline.register(automaticPreview);
            if(closing){attempt.close();return;}
            controls=new ShootingControls(cameraEx,camera,work,automaticPreview,new ShootingControls.Host(){
                public boolean allowed(){return !closing&&!released&&readyForInput&&attempt.available();}
                public void panel(ControlPanel value){listener.panel(value);}
                public void hint(String text){listener.controlHint(text);}
                public void settings(){listener.controlsMenu();}
                public void display(){listener.displayToggle();}
                public void adjustment(String key){listener.adjustment(key);}
                public void focusHold(boolean active){listener.focusHold(active);}
                public void event(String name,String value){CameraSession.this.event(name,value);if("magnifier".equals(name))publishViewfinder();}
            });
            controls.open();
            ready();
        }catch(Throwable e){attempt.close();if(e instanceof Exception)throw (Exception)e;throw new RuntimeException(e);}
    }
    private void installShutter(final int shot)throws Exception{
        if(shutterCallback!=null)callbacks.remove(shutterCallback);
        listen(cameraEx,"setShutterListener","com.sony.scalar.hardware.CameraEx$ShutterListener",new Callback(){public void call(Object[] args){
            if(shot!=attempt.shot()){event("stale_shutter","shot="+shot);return;}
            int result=(Integer)args[0];boolean wasPending=attempt.pending();attempt.shutter(result);
            if(!released&&wasPending&&!attempt.pending()){
                stage("Capture ended","Shutter status="+result+"; no RAW accepted");
                if(!closing)beginRearm();
            }
        }});
        shutterCallback=callbacks.get(callbacks.size()-1);
    }
    private void installPreview(final int shot)throws Exception{
        if(previewCallback!=null)callbacks.remove(previewCallback);
        listen(cameraEx,"setPreviewStartListener","com.sony.scalar.hardware.CameraEx$PreviewStartListener",new Callback(){public void call(Object[] args){
            event("preview_start","shot="+shot);
            if(shot!=0){if(waitingRearm&&rearmShot==shot)finishRearm();return;}
            if(!waitingPreview)return;waitingPreview=false;
            submit("register",new Operation(){public void run()throws Exception{finishOpen();}});
        }});
        previewCallback=callbacks.get(callbacks.size()-1);
    }
    private void ready(){
        attempt.ready();readyGeneration++;inputInitialized=true;readyForInput=true;
        if(controls!=null)try{controls.flush();}catch(Exception e){event("control_flush_error",cause(e).toString());listener.controlHint("Control readback: "+cause(e).getMessage());}
        stage("Ready",pipeline.lutName()+" / "+(previousResult.length()>0?previousResult+" / next "+(attempt.shot()+1):"shot "+(attempt.shot()+1)+" / original-colour preview"));event("ready","next_shot="+(attempt.shot()+1));
        if(!settingsPolling){settingsPolling=true;work.post(settingsPoll);}
    }
    private final Runnable settingsPoll=new Runnable(){public void run(){
        if(closing||released)return;
        readSettings();work.postDelayed(this,1000);
    }};
    void inspectControl(int key){
        synchronized(deliveries){
            if(closing||released)return;
            if(key<0)refreshBindings=true;else settingsKey=key;
            if(settingsQueued)return;settingsQueued=true;
            work.postDelayed(new Runnable(){public void run(){
                synchronized(deliveries){settingsQueued=false;}
                readSettings();
            }},150);
        }
    }
    private void readSettings(){readSettings(true);}
    private void readSettings(boolean sync){
        if(closing||released||!readyForInput||camera==null)return;
        int key;boolean refresh;
        synchronized(deliveries){key=settingsKey;settingsKey=-1;refresh=refreshBindings;refreshBindings=false;}
        long begin=SystemClock.elapsedRealtime();
        if(sync&&controls!=null)try{controls.flush();}catch(Exception e){event("control_sync_error",cause(e).toString());}
        try{
            CameraSettings snapshot=settingsReader.read(camera,refresh,key);String signature=snapshot.signature();
            overlaySettings=snapshot;grid=ViewfinderState.grid(snapshot.raw("grid-line"));publishViewfinder();
            if(!signature.equals(settingsSignature)){settingsSignature=signature;listener.settings(snapshot);event("settings_readback","ms="+(SystemClock.elapsedRealtime()-begin)+" "+signature);}
        }catch(Exception error){
            String signature="unavailable "+cause(error);
            if(!signature.equals(settingsSignature)){settingsSignature=signature;listener.settings(null);event("settings_readback_error",signature);}
        }
    }
    private void publishViewfinder(){
        if(closing||released||overlaySettings==null)return;
        String area=overlaySettings.raw("focus-area-type"),focus=overlaySettings.raw("focus-mode");
        String signature=area+":"+focus+":"+overlaySettings.raw("focus-point-x")+":"+overlaySettings.raw("focus-point-y");
        if(!signature.equals(focusSignature)){
            if(focusSignature!=null)feedback.clear();
            if(!area.equals(afMode)){
                afFrames=new ArrayList<int[]>();
                try{
                    int aspect=frameAspect()>1.7f?1:0;
                    Object infos=cameraEx.getClass().getMethod("getFocusAreaInfos",int.class).invoke(cameraEx,aspect);
                    for(int i=0;infos!=null&&i<Array.getLength(infos);i++){
                        Object info=Array.get(infos,i);
                        if(info!=null&&area.equals(info.getClass().getField("focusAreaMode").get(info))){
                            afMode=area;afFrames=ViewfinderState.frames(info);feedback.areas(area,afFrames);break;
                        }
                    }
                }catch(Exception e){event("af_area_read_unavailable",cause(e).toString());}
            }
        }
        focusSignature=signature;
        java.util.List<int[]> guides=new ArrayList<int[]>();
        boolean point=area.indexOf("flex-spot")>=0;
        if(!"manual".equals(focus)){
            for(int[] a:afFrames){
                int[] rect={a[1],a[2],a[3],a[4]};
                if(!point&&ViewfinderState.valid(rect)&&area.equals(afMode))guides.add(rect);
            }
            // Flexible spot coordinates can be reported in an undocumented rect space.
            // Use the camera's verified point parameters for a small navigation marker.
            if(guides.isEmpty()&&(point||"center".equals(area))){
                int x=0,y=0;
                try{x=Integer.parseInt(overlaySettings.raw("focus-point-x"));y=Integer.parseInt(overlaySettings.raw("focus-point-y"));}catch(NumberFormatException ignored){}
                if("center".equals(area))x=y=0;
                guides.add(new int[]{Math.max(-1000,x-80),Math.max(-1000,y-80),Math.min(1000,x+80),Math.min(1000,y+80)});
            }
        }
        if("multi".equals(area)||"wide".equals(area))guides=ViewfinderState.outer(guides);
        boolean manual="manual".equals(focus);
        listener.viewfinder(new ViewfinderState(grid,manual?0:feedback.state().ordinal(),frameAspect(),
            guides,manual?new ArrayList<int[]>():feedback.lockedFrames(),readyForInput&&(controls==null||!controls.magnified())));
    }
    private float frameAspect(){
        float aspect=ViewfinderState.aspect(overlaySettings.raw("picture-size"));
        return aspect>0?aspect:ViewfinderState.aspect(overlaySettings.raw("preview-size"));
    }
    private void receiveRaw(final Object raw,final int shot){
        // RAW callbacks transfer ownership even if late or after close; never drop them silently.
        boolean posted;
        synchronized(deliveries){posted=!released&&work.post(new Runnable(){public void run(){
            event("raw_received","shot="+shot);
            if(released||shot!=attempt.shot()||!attempt.raw()){event("unexpected_raw","shot="+shot);LutCapture.release(raw);return;}
            work.postDelayed(new Runnable(){public void run(){if(!released&&!closing&&shot==attempt.shot())listener.graphics();}},300);
            processing.post(new Runnable(){public void run(){
                Bitmap image=null;Throwable error=null;
                try{image=pipeline.process(raw);}catch(Throwable e){error=cause(e);event("processing_error",error.toString());}
                final Bitmap result=image;final Throwable failure=error;
                work.post(new Runnable(){public void run(){
                    if(!focusHeld&&camera!=null)try{camera.cancelAutoFocus();}catch(Exception e){event("af_cancel_error",e.toString());}
                    if(result!=null){if(closing)result.recycle();else listener.image(result);}
                    previousResult=(failure==null?"":"Processing failed; fallback output / ")+pipeline.saveResult();
                    if(!closing)stage(failure==null?"Complete":"Processing failed",failure==null?
                        pipeline.saveResult()+"; preparing next shot.":failure+". "+pipeline.saveResult());
                    attempt.processed();
                    if(!closing&&(failure==null||pipeline.recoverable()))beginRearm();
                }});
            }});
        }});}
        if(!posted)LutCapture.release(raw);
    }
    private void beginRearm(){
        if(!attempt.canRearm()){stage("Capture ended","Capture-stop acknowledgement failed. Exit and reopen.");return;}
        try{
            rearmShot=attempt.shot();waitingRearm=true;stage("Resuming preview","Attempt "+rearmShot+" ended; preparing next capture");
            installPreview(rearmShot);
            if(!automaticPreview)camera.stopPreview();
            camera.startPreview();
            // API 0/1 automatic preview may already be running and emit no new callback.
            if(automaticPreview){finishRearm();return;}
            final int shot=rearmShot;
            work.postDelayed(new Runnable(){public void run(){
                if(waitingRearm&&!closing&&!released&&rearmShot==shot){waitingRearm=false;stage("Error","Preview did not resume. Exit and reopen.");}
            }},10000);
        }catch(Exception e){waitingRearm=false;event("rearm_error",cause(e).toString());stage("Error","Could not prepare next shot. Exit and reopen.");}
    }
    private void finishRearm(){
        if(!waitingRearm||closing||released)return;waitingRearm=false;
        try{
            pipeline.rearm(rearmShot+1);installShutter(rearmShot+1);
            if(closing)return;
            attempt.rearm();ready();
        }catch(Exception e){event("rearm_error",cause(e).toString());stage("Error","Could not unlock next shot. Exit and reopen.");}
    }
    void take(){
        // Check when input arrives, not only after a blocking setup RPC returns.
        if(closing||!readyForInput){event("input_ignored","capture before_ready_or_closing");return;}
        final int generation=readyGeneration;
        submit("capture",new Operation(){public void run()throws Exception{
        if(closing||generation!=readyGeneration||!readyForInput||!attempt.available())return;
         if(controls!=null){if(controls.editing())return;controls.shutter(true);}
         readyForInput=false;pipeline.armOutputs();feedback.clear();publishViewfinder();stage("Capturing","Waiting for exposure / RAW");attempt.take();
        final int shot=attempt.shot();
        work.postDelayed(new Runnable(){public void run(){if(!released&&shot==attempt.shot()&&attempt.pending()){
            event("capture_pending","after_ms=10000");
            // Do not replace real processing stages with an artificial timeout.
            if(!attempt.processing())listener.status("Waiting for camera","Cancel requests cancellation; Exit leaves after completion.",false);
        }}},10000);
    }});}
    void focus(final boolean held){
        if(closing||(!readyForInput&&(held||!inputInitialized))){event("input_ignored","focus held="+held+" before_ready_or_closing");return;}
        submit("focus",new Operation(){public void run(){
        focusHeld=held;if(closing||camera==null||attempt.pending())return;
        if(held&&attempt.available()){
            if(controls!=null)try{controls.shutter(true);}catch(Exception e){event("magnifier_stop_error",cause(e).toString());return;}
            nativeAfDone=false;feedback.start();publishViewfinder();
            camera.autoFocus(new Camera.AutoFocusCallback(){public void onAutoFocus(final boolean ok,Camera owner){
                submit("af_result",new Operation(){public void run(){
                    event("af_callback","success="+ok);if(!nativeAfDone&&focusHeld){feedback.done(ok?FocusFeedback.LOCK:FocusFeedback.LOCK_WARN,null);publishViewfinder();}
                }});
            }});
        }
        else if(!held){
            if(controls!=null)try{controls.shutter(false);}catch(Exception e){event("magnifier_release_error",cause(e).toString());}
            if(controls!=null&&controls.magnified())try{controls.magnifierKey(514);}catch(Exception e){event("magnifier_stop_error",cause(e).toString());}
            camera.cancelAutoFocus();
            feedback.clear();publishViewfinder();
        }
    }});}
    void cancel(){submit("cancel",new Operation(){public void run()throws Exception{attempt.cancel();}});}
    void controlRelease(final int key){
        if(ControlLayout.input(key)!=null)return; // Rotary pulses never own a held function.
        submit("control_release",new Operation(){public void run(){if(controls!=null)controls.release(key);}});
    }
    void menuState(final boolean open){submit("menu_state",new Operation(){public void run(){if(controls!=null)controls.menu(open);}});}
    void modeControl(final int key){submit("mode_control",new Operation(){public void run(){if(controls!=null)controls.mode(key);readSettings();}});}
    void control(final int key,final int repeat,final int count,final int token){
        if(!readyForInput||closing)return;final int generation=readyGeneration;
        if(ControlLayout.input(key)!=null){queueInput(false,key,repeat,count,token,generation);return;}
        submit("control",new Operation(){public void run(){
            if(controls==null||!readyForInput||generation!=readyGeneration||closing)return;
            try{controls.key(key,repeat,token,Math.max(1,count));readSettings(false);}
            catch(Exception e){controls.editorFailed(e);readSettings();}
        }});
    }
    void editControl(final String key,final int token){submit("edit_control",new Operation(){public void run(){
        if(controls==null||!readyForInput||closing){listener.panel(ControlPanel.closed(token,"Camera is busy"));return;}
        try{controls.edit(key,token);}catch(Exception e){controls.editorFailed(e);listener.panel(ControlPanel.closed(token,cause(e).getMessage()));}
    }});}
    private final class InputBatch implements Runnable {
        final boolean editor;final int key,repeat,token,generation;int count;
        InputBatch(boolean editor,int key,int repeat,int count,int token,int generation){
            this.editor=editor;this.key=key;this.repeat=repeat;this.count=count;this.token=token;this.generation=generation;
        }
        public void run(){
            synchronized(deliveries){if(pendingInput==this)pendingInput=null;}
            if(controls==null||closing||released||!readyForInput||generation!=readyGeneration)return;
            try{
                if(editor)controls.action(token,key,count);else controls.key(key,repeat,token,count);
                readSettings(false);
                refreshAdjustment(editor?token:-1);
            }catch(Exception e){controls.editorFailed(e);readSettings(false);}
        }
    }
    private void queueInput(boolean editor,int key,int repeat,int count,int token,int generation){
        synchronized(deliveries){
            if(closing||released)return;
            adjustmentRevision++;
            count=Math.max(1,count);
            if(pendingInput!=null&&pendingInput.editor==editor&&pendingInput.key==key&&pendingInput.token==token&&pendingInput.generation==generation){
                pendingInput.count+=count;return;
            }
            pendingInput=new InputBatch(editor,key,repeat,count,token,generation);work.post(pendingInput);
        }
    }
    private void refreshAdjustment(final int token){
        final int revision; synchronized(deliveries){revision=adjustmentRevision;}
        // Observe lagging aperture/shutter without occupying the worker while they settle.
        for(int delay:new int[]{120,600})work.postDelayed(new Runnable(){public void run(){
            synchronized(deliveries){if(revision!=adjustmentRevision||pendingInput!=null)return;}
            if(closing||released||!readyForInput||controls==null)return;
            readSettings(false);try{controls.refreshEditor(token);}catch(Exception e){controls.editorFailed(e);}
        }},delay);
    }
    void editorAction(final int token,final int action,final int count,final int selection){
        if(selection<0&&(action==MenuKeys.UP||action==MenuKeys.DOWN||action==MenuKeys.LEFT||action==MenuKeys.RIGHT||action==ControlPanel.NEXT||action==ControlPanel.PREVIOUS)){
            queueInput(true,action,0,count,token,readyGeneration);return;
        }
        submit("edit_action",new Operation(){public void run(){
        if(controls==null||closing)return;
        try{if(selection>=0)controls.select(token,selection);else controls.action(token,action,count);readSettings();}
        catch(Exception e){controls.editorFailed(e);readSettings();}
    }});}
    void dismissEditor(final int token){submit("edit_cancel",new Operation(){public void run(){
        if(controls!=null)try{controls.dismiss(token);}catch(Exception e){controls.editorFailed(e);}
    }});}
    void outputs(final boolean original,final boolean raw,final OutputChange done){
        if(closing||released){done.done("Camera session is closed.");return;}
        submit("output_options",new Operation(){public void run(){
            if(closing||!readyForInput||!attempt.available()||lutBusy){done.done("Camera is busy; try again when ready.");return;}
            try{pipeline.setOutputs(original,raw);done.done(null);}
            catch(Exception e){done.done("Output setting unavailable: "+cause(e));}
        }});
    }
    void lutTask(final LutTask task){
        if(closing||released){task.done("Camera session is closed.");return;}
        submit("lut_task",new Operation(){public void run(){
        if(closing||!readyForInput||!attempt.available()||lutBusy){task.done("Camera is busy; try again when ready.");return;}
        lutBusy=true;readyForInput=false;readyGeneration++;publishViewfinder();stage("LUT operation","Preparing on processing worker");
        processing.post(new Runnable(){public void run(){
            String failure=null;
            try{task.run(pipeline);}catch(Throwable e){failure=cause(e).toString();event("lut_task_error",failure);}
            final String error=failure;
            submit("lut_complete",new Operation(){public void run()throws Exception{
                lutBusy=false;task.done(error);
                if(closing)attempt.close();else ready();
            }});
        }});
    }});}
    void gallery(final boolean open,final GalleryChange done){
        if(closing||released){done.done("Camera session is closed.");return;}
        submit("gallery",new Operation(){public void run(){
            if(closing){done.done("Camera session is closing.");return;}
            if(open){
                if(!readyForInput||!attempt.available()||lutBusy||browsing){done.done("Camera is busy; try again when ready.");return;}
                browsing=true;readyForInput=false;readyGeneration++;publishViewfinder();
                if(controls!=null)controls.menu(true);
                stage("Gallery","Capture paused while browsing");
            }else if(browsing){browsing=false;if(controls!=null)controls.menu(false);ready();}
            done.done(null);
        }});
    }
    void close(){closing=true;readyForInput=false;submit("close",new Operation(){public void run()throws Exception{
        event("close_request","pending="+attempt.pending()+" lut_busy="+lutBusy);if(!lutBusy)attempt.close();
    }});}
    boolean released(){return released;}
    private void releaseCamera(){
        event("release_begin","");
        if(controls!=null){controls.close();controls=null;}
        if(pipeline!=null){try{pipeline.close();}catch(Throwable e){event("pipeline_close_error",cause(e).toString());}pipeline=null;}
        if(camera!=null)try{camera.release();}catch(Exception e){event("camera_release_error",e.toString());}
        if(cameraEx!=null)try{invoke("release");}catch(Exception e){event("extended_release_error",cause(e).toString());}
        camera=null;cameraEx=null;review=null;
        callbacks.clear();
        synchronized(deliveries){
            released=true;
            // Drain already accepted RAW deliveries before quitting; future ones release directly.
            work.post(new Runnable(){public void run(){thread.quit();}});
        }
        event("release_end","");listener.closed();processor.quit();
    }
}
