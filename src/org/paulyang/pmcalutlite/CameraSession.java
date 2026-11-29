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
        void preview(int mode,String text,boolean baselineWarning);
        void previewSelection(int mode);
    }
    private interface Operation {void run()throws Exception;}
    interface LutTask {void run(LutCapture capture,java.util.Map<String,java.util.Map<String,String>> capabilities,boolean matrixSupported)throws Exception;void done(String error);}
    interface OutputChange {void done(String error);}
    interface GalleryChange {void done(String error);}
    interface CalibrationChange {void update(String text,boolean running,boolean complete);}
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
    private CalibrationRun calibration;
    private volatile boolean calibrating;
    private String calibrationIdentity="";
    private CalibrationChange calibrationChange;
    private String calibrationFinishError;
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
    private PreviewCamera previewCamera;
    private PreviewOwner previewOwner;
    private PreviewFit previewFits;
    private int previewMode,previewAction,previewBarrierGeneration;
    private boolean previewMenu,previewHold,previewNeedsBarrier,previewBlocked;
    private volatile boolean previewBarrier;
    private final java.util.Set<Integer> previewHeldKeys=new java.util.HashSet<Integer>();
    private String previewBaseline;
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
        try{action.run();}catch(Throwable e){event(label+"_error","stage="+stage+" "+cause(e));
            if(calibration!=null)stopCalibration(label+": "+cause(e));
            listener.status("Error",label+" / "+stage+": "+cause(e)+". Use Exit to leave.",false);}
    }});}}
    private void stage(String name,String detail){
        long now=SystemClock.elapsedRealtime();event("stage_end",stage+" ms="+(now-stageAt));stage=name;stageAt=now;
        event("stage_begin",name);listener.status(name,calibration==null?detail:calibration.progress()+" / MENU: stop / "+detail,"Ready".equals(name)&&!closing&&!calibrating);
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
                calibrationIdentity+=field+"="+value+";";
                if("PROP_MODEL_NAME".equals(field))listener.model(value);
                if("PROP_VERSION_PLATFORM".equals(field))automaticPreview=CaptureStartup.automaticPreview(value);
            }catch(Exception e){event("device_unavailable",field+" "+cause(e));}
            event("startup_profile",automaticPreview?"sony_api=0/1 preview=automatic defaults=null graphics=plain_android order=camera_lut_raw":"sony_api=newer_or_unknown preview=explicit defaults=auto_release_lock graphics=sony order=display_lut_camera_raw");
            try{String firmware=String.valueOf(props.getMethod("getFirmwareVersion").invoke(null));event("firmware",firmware);calibrationIdentity+="firmware="+firmware+";";}catch(Exception e){event("firmware_unavailable",cause(e).toString());}
            pipeline=new LutCapture(context,new LutCapture.Host(){
                public void event(String name,String detail){CameraSession.this.event(name,detail);}
                public void stage(String name,String detail){CameraSession.this.stage(name,detail);}
                public void raw(Object raw,int shot){receiveRaw(raw,shot);}
            });
            pipeline.cameraIdentity=calibrationIdentity;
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
                public void focusHold(boolean active){previewHold=active;listener.focusHold(active);}
                public void event(String name,String value){CameraSession.this.event(name,value);if("magnifier".equals(name))publishViewfinder();}
            });
            controls.open();
            previewCamera=new PreviewCamera(camera,cameraEx,automaticPreview);previewOwner=new PreviewOwner(previewCamera);
            try{previewMode=AppConfig.preview(new java.io.File(android.os.Environment.getExternalStorageDirectory(),AppConfig.PATH))[0];}
            catch(Exception e){event("preview_config_error",e.toString());}
            if(pipeline.needsCameraInfo()){
                stage("Reading camera capabilities","First start / recording Creative Style ranges");
                previewCapabilities(previewCamera.read(),true);
                if(closing){attempt.close();return;}
                lutBusy=true;
                processing.post(new Runnable(){public void run(){
                    String failure;
                    try{failure=pipeline.saveCameraInfo();}catch(Throwable e){failure="Camera info not saved: "+cause(e);}
                    final String error=failure;
                    submit("startup_camera_info",new Operation(){public void run()throws Exception{
                        lutBusy=false;if(closing){attempt.close();return;}
                        if(error.length()>0)listener.controlHint(error);ready();
                    }});
                }});
                return;
            }
            ready();
        }catch(Throwable e){attempt.close();if(e instanceof Exception)throw (Exception)e;throw new RuntimeException(e);}
    }
    private void installShutter(final int shot)throws Exception{
        if(shutterCallback!=null)callbacks.remove(shutterCallback);
        listen(cameraEx,"setShutterListener","com.sony.scalar.hardware.CameraEx$ShutterListener",new Callback(){public void call(Object[] args){
            if(shot!=attempt.shot()){event("stale_shutter","shot="+shot);return;}
            int result=(Integer)args[0];boolean wasPending=attempt.pending();attempt.shutter(result);
            if(!released&&wasPending&&!attempt.pending()){
                if(calibration!=null)stopCalibration("Shutter ended without an image: "+result);
                stage("Capture ended","Shutter status="+result+"; no RAW accepted");
                if(!closing)beginRearm();
            }
        }});
        shutterCallback=callbacks.get(callbacks.size()-1);
    }
    private void installPreview(final int shot)throws Exception{
        final int barrierToken=previewBarrierGeneration;
        if(previewCallback!=null)callbacks.remove(previewCallback);
        listen(cameraEx,"setPreviewStartListener","com.sony.scalar.hardware.CameraEx$PreviewStartListener",new Callback(){public void call(Object[] args){
            event("preview_start","shot="+shot);
            if(shot==-1){if(barrierToken==previewBarrierGeneration)finishPreviewBarrier();return;}
            if(shot!=0){if(waitingRearm&&rearmShot==shot)finishRearm();return;}
            if(!waitingPreview)return;waitingPreview=false;
            submit("register",new Operation(){public void run()throws Exception{finishOpen();}});
        }});
        previewCallback=callbacks.get(callbacks.size()-1);
    }
    private void ready(){ready(false);}
    private void ready(boolean immediatePreview){
        if(calibration!=null){attempt.ready();readyForInput=false;nextCalibration();return;}
        attempt.ready();readyGeneration++;inputInitialized=true;readyForInput=true;
        if(controls!=null)try{controls.flush();}catch(Exception e){event("control_flush_error",cause(e).toString());listener.controlHint("Control readback: "+cause(e).getMessage());}
        stage("Ready",pipeline.lutName()+" / "+(previousResult.length()>0?previousResult+" / next "+(attempt.shot()+1):"shot "+(attempt.shot()+1)+" / original-colour preview"));event("ready","next_shot="+(attempt.shot()+1));
        if(!settingsPolling){settingsPolling=true;work.post(settingsPoll);}
        schedulePreview(immediatePreview?0:350);
    }
    private String previewSignature(java.util.Map<String,String> p){
        StringBuilder s=new StringBuilder(pipeline.lutId());
        for(String key:new String[]{"scene-mode","color-mode","contrast","saturation","whitebalance","color-temperture-white-balance",
            "light-balance-for-white-balance","color-compensation-for-white-balance","dro-mode","picture-effect","rgb-matrix-mode"})s.append('|').append(p.get(key));
        return s.toString();
    }
    private void schedulePreview(){schedulePreview(350);}
    private void schedulePreview(long delay){work.removeCallbacks(resumePreview);if(previewMode!=0)work.postDelayed(resumePreview,delay);}
    private final Runnable resumePreview=new Runnable(){public void run(){
        if(closing||released||!readyForInput||!attempt.available()||lutBusy||browsing||calibrating||previewMenu||focusHeld||previewHold||previewBarrier||previewBlocked||!previewHeldKeys.isEmpty())return;
        if(controls!=null&&(controls.editing()||controls.magnified()))return;
        if(previewOwner==null||previewOwner.active()||previewMode==0)return;
        try{
            String signature=previewSignature(previewCamera.read());
            if(previewFits==null||!signature.equals(previewBaseline)){preparePreview(false);return;}
            applyPreview();
        }catch(Exception e){previewFailure(e);}
    }};
    private void previewFailure(Exception error){
        event("preview_error",cause(error).toString());
        if(previewOwner!=null&&previewOwner.active()){
            previewBlocked=true;readyForInput=false;stage("Error","Preview restoration failed; Exit and reopen. "+cause(error));
        }else{previewMode=0;listener.preview(0,"Preview off / "+cause(error).getMessage(),false);}
    }
    private void restorePreview()throws Exception{
        work.removeCallbacks(resumePreview);
        if(previewOwner!=null&&previewOwner.active()){
            long begin=SystemClock.elapsedRealtime();
            previewNeedsBarrier=true;
            try{previewOwner.restore();}catch(Exception e){previewBlocked=true;readyForInput=false;throw e;}
            event("preview_restored","capture baseline verified ms="+(SystemClock.elapsedRealtime()-begin));listener.preview(previewMode,"Preview paused / original colour",false);
        }
    }
    void cyclePreview(){submit("preview_mode",new Operation(){public void run()throws Exception{
        if(closing||!readyForInput||!attempt.available()||lutBusy||focusHeld||previewHold||previewBlocked)return;
        preparePreview(true);
    }});}
    void selectPreview(final int mode){
        if(mode<0||mode>=AppConfig.LIVE_NAMES.length)throw new IllegalArgumentException("Unknown live view mode");
        submit("preview_mode",new Operation(){public void run()throws Exception{
            if(closing||!readyForInput||!attempt.available()||lutBusy||focusHeld||previewHold||previewBlocked){listener.controlHint("Camera is busy; try again when ready.");return;}
            if(mode==0){restorePreview();previewMode=0;listener.preview(0,"Preview off",false);listener.previewSelection(0);return;}
            preparePreview(false,mode);
        }});
    }
    private void preparePreview(final boolean cycle)throws Exception{
        preparePreview(cycle,-1);
    }
    private java.util.Map<String,java.util.Map<String,String>> previewCapabilities(java.util.Map<String,String> baseline,boolean refresh)throws Exception{
        String context=CameraCacheInfo.context(baseline);
        java.util.Map<String,java.util.Map<String,String>> capabilities=refresh?null:pipeline.savedCapabilities(context);
        if(capabilities!=null){event("preview_capabilities","saved record reused");return capabilities;}
        StylePreview model=pipeline.stylePreview();
        event("preview_capabilities",model==null?"no calibration":"probing styles / "+(refresh?"explicit refresh":"no compatible record"));
        capabilities=model==null?new java.util.LinkedHashMap<String,java.util.Map<String,String>>():previewOwner.capabilities(model.styles.keySet());
        previewNeedsBarrier|=model!=null;
        pipeline.rememberCapabilities(context,capabilities,previewCamera.matrixSupported());return capabilities;
    }
    private void preparePreview(final boolean cycle,final int requested)throws Exception{
        if(previewOwner==null)return;
        restorePreview();
        final int fitMode=requested>=0?requested:cycle?(previewMode+1)%3:previewMode;
        if(fitMode==0){previewMode=0;listener.preview(0,"Preview off",false);return;}
        final long begin=SystemClock.elapsedRealtime();
        final java.util.Map<String,String> baseline=previewCamera.read();
        final java.util.Map<String,java.util.Map<String,String>> capabilities=fitMode==2?new java.util.LinkedHashMap<String,java.util.Map<String,String>>():previewCapabilities(baseline,false);
        final boolean matrixSupported=previewCamera.matrixSupported();
        lutBusy=true;readyForInput=false;readyGeneration++;stage("Preparing preview","Reuse SD fits / compute missing fits");
        processing.post(new Runnable(){public void run(){
            PreviewFit fit=null;Throwable failure=null;
            try{fit=pipeline.fitPreview(baseline,capabilities,matrixSupported,fitMode);}catch(Throwable e){failure=e;}
            final PreviewFit result=fit;final Throwable error=failure;
            submit("preview_fit",new Operation(){public void run()throws Exception{
                lutBusy=false;if(closing){attempt.close();return;}
                event("preview_prepared","mode="+fitMode+" ms="+(SystemClock.elapsedRealtime()-begin));
                if(error!=null){previewMode=0;listener.preview(0,"Preview off / fit failed: "+cause(error),false);ready();return;}
                if(cycle&&!result.supports(fitMode)){
                    listener.controlHint(fitMode==1?result.styleError:result.matrixError);
                    if(fitMode==1){preparePreview(true,2);return;}
                    previewMode=0;listener.preview(0,"Preview off",false);ready();return;
                }
                if(!cycle&&requested>=0&&!result.supports(requested)){
                    listener.controlHint(requested==1?result.styleError:result.matrixError);ready(true);return;
                }
                previewFits=result;previewBaseline=previewSignature(baseline);
                if(cycle||requested>=0)previewMode=fitMode;
                else if(!result.supports(previewMode)){
                    String reason=previewMode==1?result.styleError:result.matrixError;previewMode=0;listener.controlHint(reason);
                }
                if(result.cacheError.length()>0)listener.controlHint(result.cacheError);
                listener.preview(previewMode,previewMode==0?"Preview off":AppConfig.LIVE_NAMES[previewMode]+" / ready",false);
                if(!cycle&&requested>=0)listener.previewSelection(previewMode);
                ready(true);
            }});
        }});
    }
    private void applyPreview()throws Exception{
        long begin=SystemClock.elapsedRealtime();
        previewNeedsBarrier=true;
        if(previewMode==1){
            boolean mismatch=PreviewCache.mismatch(previewCamera.read());
            java.util.Iterator<StylePreview.Fit> candidates=previewFits.styles.iterator();
            while(candidates.hasNext()){
                StylePreview.Fit fit=candidates.next();
                try{previewOwner.apply(fit);event("preview_applied","mode=1 ms="+(SystemClock.elapsedRealtime()-begin));listener.preview(1,"Style ~ "+PreviewFit.error(fit.mae,fit.p95)+" [chart24] / "+fit.style+" / "+previewFits.source+(mismatch?" / Expected Standard / C0 S0 WB0":""),mismatch);return;}
                catch(Exception e){event("preview_style_unavailable",fit.style+" "+cause(e));if(previewOwner.active())throw e;candidates.remove();}
            }
            previewFits.styleError="All style candidates refused";
            if(previewFits.matrix!=null){previewMode=2;applyPreview();}
            else{previewMode=0;listener.preview(0,"Preview off / all style candidates refused",false);}
        }else if(previewMode==2){
            try{previewOwner.apply(previewFits.matrix);event("preview_applied","mode=2 ms="+(SystemClock.elapsedRealtime()-begin));listener.preview(2,"Matrix ~ "+PreviewFit.error(previewFits.matrix.mae,previewFits.matrix.p95)+" [RGB4096]",false);}
            catch(Exception e){if(!previewOwner.active()){previewFits.matrix=null;previewFits.matrixError="Matrix/gamma refused: "+cause(e).getMessage();}throw e;}
        }
    }
    /** A subsequent native preview-start event is required before AF/exposure. */
    private boolean previewBarrier(int action)throws Exception{
        if(previewBlocked)throw new IllegalStateException("Preview rollback has not completed");
        if(previewBarrier){previewAction=Math.max(previewAction,action);return true;}
        restorePreview();if(!previewNeedsBarrier)return false;
        previewBarrier=true;previewAction=action;readyForInput=false;stage("Restoring preview","Waiting for original-colour preview before autofocus / capture");
        final int generation=++previewBarrierGeneration;
        installPreview(-1);camera.stopPreview();camera.startPreview();
        work.postDelayed(new Runnable(){public void run(){
            if(!closing&&!released&&previewBarrier&&generation==previewBarrierGeneration){previewBarrier=false;previewBlocked=true;stage("Error","Original-colour preview did not resume. Exit and reopen.");}
        }},10000);return true;
    }
    private void finishPreviewBarrier(){
        if(!previewBarrier||closing||released)return;
        previewBarrier=false;previewNeedsBarrier=false;readyForInput=true;
        int action=previewAction;previewAction=0;event("preview_capture_barrier","original preview ready");
        stage("Ready",pipeline.lutName());
        if(action==2)take();else if(focusHeld)focus(true);else schedulePreview();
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
        if(closing||released||!readyForInput||camera==null||(previewOwner!=null&&previewOwner.active()))return;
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
                    if(calibration!=null){
                        if(failure!=null)calibration.stop("Processing failed: "+failure);
                        else try{calibration.saved(pipeline.savedFile());}catch(Exception e){calibration.stop(e.getMessage()+" / "+pipeline.saveResult());}
                    }
                    if(!closing)stage(failure==null?"Complete":"Processing failed",failure==null?
                        pipeline.saveResult()+"; preparing next shot.":failure+". "+pipeline.saveResult());
                    attempt.processed();
                    if(!closing&&calibration!=null&&calibration.stopping())finishCalibration();
                    if(!closing&&(failure==null||pipeline.recoverable()))beginRearm();
                }});
            }});
        }});}
        if(!posted)LutCapture.release(raw);
    }
    private void beginRearm(){
        if(!attempt.canRearm()){stopCalibration("Capture-stop acknowledgement failed");stage("Capture ended","Capture-stop acknowledgement failed. Exit and reopen.");return;}
        try{
            rearmShot=attempt.shot();waitingRearm=true;stage("Resuming preview","Attempt "+rearmShot+" ended; preparing next capture");
            installPreview(rearmShot);
            if(!automaticPreview)camera.stopPreview();
            camera.startPreview();
            // API 0/1 automatic preview may already be running and emit no new callback.
            if(automaticPreview){finishRearm();return;}
            final int shot=rearmShot;
            work.postDelayed(new Runnable(){public void run(){
                if(waitingRearm&&!closing&&!released&&rearmShot==shot){waitingRearm=false;stopCalibration("Preview did not resume");stage("Error","Preview did not resume. Exit and reopen.");}
            }},10000);
        }catch(Exception e){waitingRearm=false;stopCalibration("Preview recovery failed: "+cause(e));event("rearm_error",cause(e).toString());stage("Error","Could not prepare next shot. Exit and reopen.");}
    }
    private void finishRearm(){
        if(!waitingRearm||closing||released)return;waitingRearm=false;
        try{
            pipeline.rearm(rearmShot+1);installShutter(rearmShot+1);
            if(closing)return;
            attempt.rearm();ready();
        }catch(Exception e){stopCalibration("Capture rearm failed: "+cause(e));event("rearm_error",cause(e).toString());stage("Error","Could not unlock next shot. Exit and reopen.");}
    }
    void take(){
        // Check when input arrives, not only after a blocking setup RPC returns.
        if(closing||(!readyForInput&&!previewBarrier)){event("input_ignored","capture before_ready_or_closing");return;}
        final int generation=readyGeneration;
        submit("capture",new Operation(){public void run()throws Exception{
        if(closing||generation!=readyGeneration||(!readyForInput&&!previewBarrier)||!attempt.available())return;
         if(previewBarrier(2))return;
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
        if(calibrating)return;
        if(closing||(!readyForInput&&(held||!inputInitialized))){event("input_ignored","focus held="+held+" before_ready_or_closing");return;}
        submit("focus",new Operation(){public void run()throws Exception{
        focusHeld=held;if(closing||camera==null||attempt.pending())return;
        if(held&&attempt.available()){
            if(previewBarrier(1))return;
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
            schedulePreview();
        }
    }});}
    void cancel(){submit("cancel",new Operation(){public void run()throws Exception{
        if(calibration!=null){stopCalibration("Stopped by user");if(calibration==null&&attempt.available())ready();}
        attempt.cancel();
    }});}
    void controlRelease(final int key){
        if(ControlLayout.input(key)!=null)return; // Rotary pulses never own a held function.
        submit("control_release",new Operation(){public void run(){previewHeldKeys.remove(key);if(controls!=null)controls.release(key);schedulePreview();}});
    }
    void menuState(final boolean open){submit("menu_state",new Operation(){public void run()throws Exception{previewMenu=open;if(open)restorePreview();if(controls!=null)controls.menu(open);if(!open)schedulePreview();}});}
    void modeControl(final int key){submit("mode_control",new Operation(){public void run()throws Exception{
        if(calibrating){stopCalibration("Mode dial changed");if(calibration==null&&attempt.available())ready();return;}
        restorePreview();if(controls!=null)controls.mode(key);readSettings();schedulePreview();
    }});}
    void control(final int key,final int repeat,final int count,final int token){
        if(!readyForInput||closing)return;final int generation=readyGeneration;
        if(ControlLayout.input(key)!=null){queueInput(false,key,repeat,count,token,generation);return;}
        submit("control",new Operation(){public void run(){
            if(controls==null||!readyForInput||generation!=readyGeneration||closing)return;
            try{restorePreview();if(key!=SonyControlAssignments.EV_DIAL)previewHeldKeys.add(key);controls.key(key,repeat,token,Math.max(1,count));readSettings(false);schedulePreview();}
            catch(Exception e){controls.editorFailed(e);readSettings();}
        }});
    }
    void editControl(final String key,final int token){submit("edit_control",new Operation(){public void run(){
        if(controls==null||!readyForInput||closing){listener.panel(ControlPanel.closed(token,"Camera is busy"));return;}
        try{restorePreview();controls.edit(key,token);}catch(Exception e){controls.editorFailed(e);listener.panel(ControlPanel.closed(token,cause(e).getMessage()));}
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
                restorePreview();
                if(editor)controls.action(token,key,count);else controls.key(key,repeat,token,count);
                readSettings(false);
                refreshAdjustment(editor?token:-1);
                schedulePreview();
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
        try{restorePreview();if(selection>=0)controls.select(token,selection);else controls.action(token,action,count);readSettings();schedulePreview();}
        catch(Exception e){controls.editorFailed(e);readSettings();}
    }});}
    void dismissEditor(final int token){submit("edit_cancel",new Operation(){public void run(){
        if(controls!=null)try{controls.dismiss(token);}catch(Exception e){controls.editorFailed(e);}
        schedulePreview();
    }});}
    void outputs(final boolean original,final boolean raw,final OutputChange done){
        if(closing||released){done.done("Camera session is closed.");return;}
        submit("output_options",new Operation(){public void run(){
            if(closing||!readyForInput||!attempt.available()||lutBusy){done.done("Camera is busy; try again when ready.");return;}
            try{pipeline.setOutputs(original,raw);done.done(null);}
            catch(Exception e){done.done("Output setting unavailable: "+cause(e));}
        }});
    }
    void lutTask(final LutTask task){lutTask(task,false,false);}
    void lutTask(final LutTask task,final boolean previewCache,final boolean refreshCapabilities){
        if(closing||released){task.done("Camera session is closed.");return;}
        submit("lut_task",new Operation(){public void run()throws Exception{
        if(closing||!readyForInput||!attempt.available()||lutBusy){task.done("Camera is busy; try again when ready.");return;}
        restorePreview();previewFits=null;
        final java.util.Map<String,java.util.Map<String,String>> capabilities;
        final boolean matrixSupported;
        try{
            capabilities=previewCache?previewCapabilities(previewCamera.read(),refreshCapabilities):new java.util.LinkedHashMap<String,java.util.Map<String,String>>();
            matrixSupported=previewCache&&previewCamera.matrixSupported();
        }catch(Exception e){task.done("Preview capabilities: "+cause(e));throw e;}
        lutBusy=true;readyForInput=false;readyGeneration++;publishViewfinder();stage("LUT operation","Preparing on processing worker");
        processing.post(new Runnable(){public void run(){
            String failure=null;
            try{task.run(pipeline,capabilities,matrixSupported);}catch(Throwable e){failure=cause(e).toString();event("lut_task_error",failure);}
            final String error=failure;
            submit("lut_complete",new Operation(){public void run()throws Exception{
                lutBusy=false;task.done(error);
                if(closing)attempt.close();else ready();
            }});
        }});
    }});}
    void gallery(final boolean open,final GalleryChange done){
        if(closing||released){done.done("Camera session is closed.");return;}
        submit("gallery",new Operation(){public void run()throws Exception{
            if(closing){done.done("Camera session is closing.");return;}
            if(open){
                if(!readyForInput||!attempt.available()||lutBusy||browsing){done.done("Camera is busy; try again when ready.");return;}
                restorePreview();browsing=true;readyForInput=false;readyGeneration++;publishViewfinder();
                if(controls!=null)controls.menu(true);
                stage("Gallery","Capture paused while browsing");
            }else if(browsing){browsing=false;if(controls!=null)controls.menu(false);ready();}
            done.done(null);
        }});
    }
    void calibrate(final CalibrationChange change){calibrate(false,change);}
    void calibrate(final boolean allStyles,final CalibrationChange change){submit("calibration_start",new Operation(){public void run()throws Exception{
        if(closing||!readyForInput||!attempt.available()||lutBusy||browsing||calibration!=null){change.update("Camera is busy; try again when ready.",false,false);return;}
        CalibrationRun run;
        try{
            restorePreview();
            if(controls!=null){controls.menu(true);controls.shutter(false);}
            camera.cancelAutoFocus();focusHeld=false;
            run=new CalibrationRun(new CalibrationRun.Driver(){
            public long now(){return SystemClock.elapsedRealtime();}
            public java.util.Map<String,String> read(){
                java.util.Map<String,String> result=new java.util.TreeMap<String,String>();
                for(String part:camera.getParameters().flatten().split(";")){int equals=part.indexOf('=');if(equals>0)result.put(part.substring(0,equals),part.substring(equals+1));}
                return result;
            }
            public void write(java.util.Map<String,String> values)throws Exception{
                Camera.Parameters patch=automaticPreview?(Camera.Parameters)invoke("createEmptyParameters"):camera.getParameters();
                if(automaticPreview)patch.set("isEmptyParameters","1");
                for(java.util.Map.Entry<String,String> e:values.entrySet())patch.set(e.getKey(),e.getValue());
                camera.setParameters(patch);
            }
        },android.os.Environment.getExternalStorageDirectory(),calibrationIdentity,allStyles);}
        catch(Exception e){if(controls!=null)controls.menu(false);change.update(cause(e).getMessage(),false,false);return;}
        calibration=run;calibrationChange=change;calibrationFinishError=null;calibrating=true;readyForInput=false;readyGeneration++;
        pipeline.calibration(true);publishViewfinder();event("calibration_start",run.directory.toString());
        work.post(calibrationWatch);nextCalibration();
    }});}
    private final Runnable calibrationWatch=new Runnable(){public void run(){
        if(calibration==null||released||closing)return;
        if(attempt.pending()&&calibration.timedOut()){
            stopCalibration("Shot exceeded 90 seconds; awaiting camera completion");
            try{attempt.cancel();}catch(Exception e){event("calibration_cancel_error",cause(e).toString());}
        }
        if(calibration!=null){
            calibrationChange.update(calibrationFinishError!=null?calibrationFinishError:
                calibration.progress()+"\n"+(calibration.stopping()?"Stopping; waiting for current save":stage)+"\nMENU: stop / wheel: select / OK: execute",true,false);
            work.postDelayed(this,1000);
        }
    }};
    private void nextCalibration(){
        final CalibrationRun run=calibration;if(run==null||closing)return;
        try{
            if(android.os.Environment.getExternalStorageDirectory().getUsableSpace()<128L*1024*1024)run.stop("Less than 128 MiB free on the SD card");
            if(!run.next()){if(finishCalibration())ready();return;}
            stage("Calibration settling","Next measurement / 1.5 second settle");
            work.postDelayed(new Runnable(){public void run(){
                if(closing||released||calibration!=run)return;
                try{
                    pipeline.armOutputs();
                    if(!run.expose()){if(finishCalibration())ready();return;}
                    stage("Capturing","Calibration measurement");attempt.take();
                }catch(Exception e){stopCalibration("Capture failed: "+cause(e));if(calibration==null&&attempt.available())ready();}
            }},CalibrationPlan.SETTLE_MS);
        }catch(Exception e){stopCalibration("Measurement stopped: "+cause(e));if(calibration==null&&attempt.available())ready();}
    }
    private void stopCalibration(String reason){
        if(calibration==null)return;calibration.stop(reason);
        if(!attempt.pending())finishCalibration();
    }
    private boolean finishCalibration(){
        if(calibration==null)return true;
        if(attempt.pending())return false;
        try{
            previousResult=calibration.finish();event("calibration_finished",previousResult);
            boolean complete=calibration.complete();
            calibration=null;calibrationFinishError=null;calibrating=false;pipeline.calibration(false);work.removeCallbacks(calibrationWatch);
            if(controls!=null)controls.menu(false);
            calibrationChange.update(previousResult,false,complete);calibrationChange=null;return true;
        }catch(Exception e){
            event("calibration_restore_error",cause(e).toString());readyForInput=false;
            calibrationFinishError="Calibration finish failed: "+cause(e)+"\nMENU: retry stop; Exit app to close.";
            calibrationChange.update(calibrationFinishError,true,false);return false;
        }
    }
    void close(){closing=true;readyForInput=false;submit("close",new Operation(){public void run()throws Exception{
        if(calibration!=null)calibration.stop("Session closed");
        event("close_request","pending="+attempt.pending()+" lut_busy="+lutBusy);if(!lutBusy)attempt.close();
    }});}
    boolean released(){return released;}
    private void releaseCamera(){
        event("release_begin","");
        if(previewOwner!=null)try{restorePreview();}catch(Exception e){event("preview_restore_error",cause(e).toString());}
        if(calibration!=null){finishCalibration();if(calibration!=null){calibration.closeLog();calibration=null;calibrating=false;}}
        if(controls!=null){controls.close();controls=null;}
        if(pipeline!=null){try{pipeline.close();}catch(Throwable e){event("pipeline_close_error",cause(e).toString());}pipeline=null;}
        if(camera!=null)try{camera.release();}catch(Exception e){event("camera_release_error",e.toString());}
        if(cameraEx!=null)try{invoke("release");if(previewCamera!=null)previewCamera.cameraReleased();}catch(Exception e){event("extended_release_error",cause(e).toString());}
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
