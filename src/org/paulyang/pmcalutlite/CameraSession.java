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
        void display(boolean sonyGraphics,Runnable ready);
        void graphics();
        void closed();
        void event(String name,String detail);
    }
    private interface Operation {void run()throws Exception;}
    private interface Callback {void call(Object[] args)throws Exception;}
    private final Context context;
    private final Listener listener;
    private final HandlerThread thread=new HandlerThread("lite-camera"),processor=new HandlerThread("lite-process");
    private final Handler work,processing;
    private final CaptureAttempt attempt;
    private final ArrayList<Object> callbacks=new ArrayList<Object>();
    private final Object deliveries=new Object();
    private volatile boolean closing,released,readyForInput;
    private boolean preparing,prepared,opened,focusHeld,waitingPreview,automaticPreview;
    private Object cameraEx,review;
    private Camera camera;
    private LutCapture pipeline;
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
    private void submit(final String label,final Operation action){work.post(new Runnable(){public void run(){
        if(released)return;
        try{action.run();}catch(Throwable e){event(label+"_error","stage="+stage+" "+cause(e));listener.status("Error",label+" / "+stage+": "+cause(e)+". MENU exits.",false);}
    }});}
    private void stage(String name,String detail){
        long now=SystemClock.elapsedRealtime();event("stage_end",stage+" ms="+(now-stageAt));stage=name;stageAt=now;
        event("stage_begin",name);listener.status(name,detail,"Ready".equals(name)&&!closing);
    }
    private Object invoke(String name)throws Exception{return cameraEx.getClass().getMethod(name).invoke(cameraEx);}
    private void listen(Object owner,String setter,String typeName,final Callback callback)throws Exception{
        Class<?> type=Class.forName(typeName);
        Object proxy=Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},new InvocationHandler(){
            public Object invoke(Object p,Method method,final Object[] args){
                if(method.getDeclaringClass()==Object.class)return objectMethod(p,method,args);
                submit("callback",new Operation(){public void run()throws Exception{callback.call(args);}});return null;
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
                if("PROP_VERSION_PLATFORM".equals(field))automaticPreview=CaptureStartup.automaticPreview(value);
            }catch(Exception e){event("device_unavailable",field+" "+cause(e));}
            event("startup_profile",automaticPreview?"sony_api=0/1 preview=automatic defaults=null graphics=plain_android order=camera_lut_raw":"sony_api=newer_or_unknown preview=explicit defaults=auto_release_lock graphics=sony order=display_lut_camera_raw");
            try{event("firmware",String.valueOf(props.getMethod("getFirmwareVersion").invoke(null)));}catch(Exception e){event("firmware_unavailable",cause(e).toString());}
            pipeline=new LutCapture(context,new LutCapture.Host(){
                public void event(String name,String detail){CameraSession.this.event(name,detail);}
                public void stage(String name,String detail){CameraSession.this.stage(name,detail);}
                public void raw(Object raw){receiveRaw(raw);}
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
            stage("Opening camera","Original-colour live view / "+LutCapture.NAME);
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
            listen(cameraEx,"setShutterListener","com.sony.scalar.hardware.CameraEx$ShutterListener",new Callback(){public void call(Object[] args){
                int result=(Integer)args[0];boolean wasPending=attempt.pending();attempt.shutter(result);
                if(!released&&wasPending&&!attempt.pending())stage("Capture ended","Shutter status="+result+". MENU exits; reopen for another shot.");
            }});
            optional("setAutoFocusStartListener","AutoFocusStartListener",new Callback(){public void call(Object[] args){event("af_start","");}});
            optional("setAutoFocusDoneListener","AutoFocusDoneListener",new Callback(){public void call(Object[] args){event("af_done","status="+args[0]);}});
            listen(cameraEx,"setPreviewStartListener","com.sony.scalar.hardware.CameraEx$PreviewStartListener",new Callback(){public void call(Object[] args){
                event("preview_start","");
                if(!waitingPreview)return;waitingPreview=false;
                submit("register",new Operation(){public void run()throws Exception{finishOpen();}});
            }});
            try{
                Class<?> reviewType=Class.forName("com.sony.scalar.hardware.CameraEx$AutoPictureReviewControl");review=reviewType.newInstance();
                listen(review,"setPictureReviewStartListener","com.sony.scalar.hardware.CameraEx$PictureReviewStartListener",new Callback(){public void call(Object[] args){event("review_start","");}});
                type.getMethod("setAutoPictureReviewControl",reviewType).invoke(cameraEx,review);
            }catch(Exception e){event("review_listener_unavailable",cause(e).toString());}
            camera.setErrorCallback(new Camera.ErrorCallback(){public void onError(int error,Camera owner){event("camera_error","code="+error);listener.status("Camera error",String.valueOf(error)+". MENU exits.",false);}});
            camera.setPreviewDisplay(holder);
            Camera.Parameters params=camera.getParameters();StringBuilder values=new StringBuilder();
            for(String key:new String[]{"scene-mode","drive-mode","storage-fmt","picture-size","jpeg-quality","focus-mode","af-mode"})values.append(key).append('=').append(params.get(key)).append(' ');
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
                listener.status("Error","No preview-start callback after 10 seconds. MENU exits.",false);
            }});}},10000);
        }catch(Throwable e){attempt.close();if(e instanceof Exception)throw (Exception)e;throw new RuntimeException(e);}
    }});}
    private void finishOpen()throws Exception{
        if(closing){attempt.close();return;}
        try{
            pipeline.register(automaticPreview);
            if(closing){attempt.close();return;}
            ready();
        }catch(Throwable e){attempt.close();if(e instanceof Exception)throw (Exception)e;throw new RuntimeException(e);}
    }
    private void ready(){attempt.ready();readyForInput=true;stage("Ready",LutCapture.NAME+" / original-colour preview");event("ready","");}
    private void receiveRaw(final Object raw){
        // RAW callbacks transfer ownership even if late or after close; never drop them silently.
        boolean posted;
        synchronized(deliveries){posted=!released&&work.post(new Runnable(){public void run(){
            event("raw_received","");
            if(released||!attempt.raw()){event("unexpected_raw","");LutCapture.release(raw);return;}
            work.postDelayed(new Runnable(){public void run(){if(!released&&!closing)listener.graphics();}},300);
            processing.post(new Runnable(){public void run(){
                Bitmap image=null;Throwable error=null;
                try{image=pipeline.process(raw);}catch(Throwable e){error=cause(e);event("processing_error",error.toString());}
                final Bitmap result=image;final Throwable failure=error;
                work.post(new Runnable(){public void run(){
                    if(!focusHeld&&camera!=null)try{camera.cancelAutoFocus();}catch(Exception e){event("af_cancel_error",e.toString());}
                    if(result!=null){if(closing)result.recycle();else listener.image(result);}
                    if(!closing)stage(failure==null?"Complete":"Processing failed",failure==null?
                        "Save call returned; check native playback. MENU exits.":failure+". Check log and native playback.");
                    attempt.processed();
                }});
            }});
        }});}
        if(!posted)LutCapture.release(raw);
    }
    void take(){
        // Check when input arrives, not only after a blocking setup RPC returns.
        if(closing||!readyForInput){event("input_ignored","capture before_ready_or_closing");return;}
        submit("capture",new Operation(){public void run()throws Exception{
        if(closing||!attempt.available())return;
        stage("Capturing","Waiting for exposure / RAW");attempt.take();
        work.postDelayed(new Runnable(){public void run(){if(!released&&attempt.pending()){
            event("capture_pending","after_ms=10000");
            // Do not replace real processing stages with an artificial timeout.
            if(!attempt.processing())listener.status("Waiting for camera","Cancel requests cancellation; MENU exits after completion.",false);
        }}},10000);
    }});}
    void focus(final boolean held){
        if(closing||!readyForInput){event("input_ignored","focus held="+held+" before_ready_or_closing");return;}
        submit("focus",new Operation(){public void run(){
        focusHeld=held;if(closing||camera==null||attempt.pending())return;
        if(held&&attempt.available())camera.autoFocus(new Camera.AutoFocusCallback(){public void onAutoFocus(boolean ok,Camera owner){event("af_callback","success="+ok);}});
        else if(!held)camera.cancelAutoFocus();
    }});}
    void cancel(){submit("cancel",new Operation(){public void run()throws Exception{attempt.cancel();}});}
    void close(){closing=true;readyForInput=false;submit("close",new Operation(){public void run()throws Exception{
        event("close_request","pending="+attempt.pending());attempt.close();
    }});}
    boolean released(){return released;}
    private void releaseCamera(){
        event("release_begin","");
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
