package org.paulyang.capturetest;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.hardware.Camera;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;

/** Ordinary capture baseline with an optional full-LUT RAW/develop path. */
public final class CaptureTestActivity extends Activity implements SurfaceHolder.Callback {
    private final Handler ui=new Handler();
    private HandlerThread thread;
    private Handler work;
    private SurfaceView surface;
    private TextView status;
    private Journal journal;
    private LogWriter logWriter;
    private String session;
    private boolean active,opening,surfaceAvailable;
    private boolean exiting;
    private boolean lutEnabled;
    private volatile boolean changingMode,restarting,restartWithLut;
    private LutCapture lutCapture;
    private volatile String stage="starting";
    private volatile long stageStarted;
    private volatile boolean closing,destroyed,exitRequested,released;
    private Object cameraEx,review;
    private Class<?> cameraType;
    private Camera camera;
    private Attempt attempt;
    private boolean focusHeld;
    private final ArrayList<Object> listeners=new ArrayList<Object>();
    private interface Operation {void run()throws Exception;}
    private interface Callback {void call(Object[] args)throws Exception;}

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        lutEnabled=getIntent().getBooleanExtra("lut_enabled",false);
        journal=new Journal(new File(Environment.getExternalStorageDirectory(),"CAPTEST"));
        logWriter=new LogWriter(journal);
        session=java.util.UUID.randomUUID().toString();
        thread=new HandlerThread("capture-test-camera");thread.start();work=new Handler(thread.getLooper());
        attempt=new Attempt(new Attempt.Driver(){
            public void take()throws Exception{invoke("burstableTakePicture");}
            public void cancel()throws Exception{invoke("cancelTakePicture");}
            public void release(){releaseCamera();}
            public void event(String name,String detail){record(name,detail);}
        },lutEnabled);
        FrameLayout root=new FrameLayout(this);surface=new SurfaceView(this);
        surface.getHolder().setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);
        surface.getHolder().addCallback(this);root.addView(surface);
        status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(16);
        status.setBackgroundColor(0xb0000000);status.setPadding(8,4,8,4);
        root.addView(status,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        LinearLayout buttons=new LinearLayout(this);
        button(buttons,"Capture",new Runnable(){public void run(){take();}});
        button(buttons,"AF",new Runnable(){public void run(){focus(true);}});
        button(buttons,"Cancel",new Runnable(){public void run(){cancel();}});
        button(buttons,lutEnabled?"LUT: ON":"LUT: OFF",new Runnable(){public void run(){toggleLut();}});
        button(buttons,"Exit",new Runnable(){public void run(){requestExit();}});
        root.addView(buttons,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));setContentView(root);
        show("Capture Test 0.4\nOpening camera...");
        submit("session",new Operation(){public void run(){
            stage("device information");
            record("session","version=0.4 lut="+lutEnabled+" android="+android.os.Build.VERSION.RELEASE+" sdk="+android.os.Build.VERSION.SDK_INT);
            try{
                Class<?> props=Class.forName("com.sony.scalar.sysutil.ScalarProperties");
                for(String field:new String[]{"PROP_MODEL_NAME","PROP_VERSION_PLATFORM"})try{
                    record("device",field+"="+props.getMethod("getString",String.class).invoke(null,props.getField(field).get(null)));
                }catch(Exception e){record("device_unavailable",field+" "+cause(e));}
                try{record("firmware",String.valueOf(props.getMethod("getFirmwareVersion").invoke(null)));}
                catch(Exception e){record("firmware_unavailable",cause(e).toString());}
            }catch(Exception e){record("device_unavailable",cause(e).toString());}
            if(!closing)stage("waiting for preview surface");
        }});
    }
    private void button(LinearLayout row,String text,final Runnable action){
        Button button=new Button(this);button.setText(text);button.setTextSize(16);
        button.setOnClickListener(new View.OnClickListener(){public void onClick(View v){action.run();}});
        row.addView(button,new LinearLayout.LayoutParams(0,-2,1));
    }
    private void show(final String text){ui.post(new Runnable(){public void run(){
        if(!destroyed)status.setText(text+"\n"+(lutEnabled?"LUT ON: "+LutCapture.NAME:"LUT OFF: ordinary capture")+"\n"+(journal.error().length()==0?"Logs: SD / CAPTEST / TEST0.TXT":"SD log error: "+journal.error()));
    }});}
    private void record(String event,String detail){
        String line=SystemClock.elapsedRealtime()+" session="+session+" thread="+Thread.currentThread().getName()+" "+event+" "+detail;
        android.util.Log.i("CaptureTest",line);logWriter.write(line);
    }
    private void stage(String name){
        long now=SystemClock.elapsedRealtime();
        record("stage_end",stage+" elapsed_ms="+(stageStarted==0?0:now-stageStarted));
        stage=name;stageStarted=now;record("stage_begin",name);
        show((closing?"Closing: ":"Stage: ")+name);
    }
    private final Runnable progress=new Runnable(){public void run(){
        if(destroyed||released)return;
        if(stageStarted!=0&&(closing||(!"ready".equals(stage)&&!"complete".equals(stage))))
            show((closing?"Exit requested; waiting for ":"Stage: ")+stage+" ("+((SystemClock.elapsedRealtime()-stageStarted)/1000)+" s)");
        ui.postDelayed(this,1000);
    }};
    private static Throwable cause(Throwable e){
        while(e instanceof java.lang.reflect.InvocationTargetException&&e.getCause()!=null)e=e.getCause();return e;
    }
    private void submit(final String label,final Operation operation){work.post(new Runnable(){public void run(){
        try{operation.run();}catch(Exception e){record(label+"_error",cause(e).toString());show(label+": "+cause(e)+"\nCancel / MENU to exit");}
    }});}
    private Object invoke(String name)throws Exception{return cameraType.getMethod(name).invoke(cameraEx);}
    private void listen(Object target,String setter,String typeName,final Callback callback)throws Exception{
        Class<?> type=Class.forName("com.sony.scalar.hardware.CameraEx$"+typeName);
        Object listener=Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},new InvocationHandler(){
            public Object invoke(Object proxy,Method method,final Object[] args){
                if(method.getDeclaringClass()==Object.class){
                    if("hashCode".equals(method.getName()))return System.identityHashCode(proxy);
                    if("equals".equals(method.getName()))return proxy==args[0];
                    return "CaptureTestListener";
                }
                Operation delivery=new Operation(){public void run()throws Exception{if(!released)callback.call(args);}};
                if(Looper.myLooper()==thread.getLooper()){
                    try{delivery.run();}catch(Exception e){record("callback_error",cause(e).toString());show("Callback error: "+cause(e));}
                }else submit("callback",delivery);
                return null;
            }
        });
        target.getClass().getMethod(setter,type).invoke(target,listener);listeners.add(listener);
    }
    private void optional(String setter,String type,Callback callback){
        try{listen(cameraEx,setter,type,callback);}catch(Exception e){record("listener_unavailable",setter+" "+cause(e));}
    }
    private void openIfReady(){
        // Sony push-buffer surfaces may stay isValid=false after creation.
        // Lifecycle callbacks authorize opening, as in CaptureSurfaceGate.
        if(!active||opening||closing||!surfaceAvailable)return;
        opening=true;
        record("open_queued","surface lifecycle received");
        submit("open",new Operation(){public void run()throws Exception{
            if(closing){attempt.close();return;}
            try{
                stage("camera API lookup");
                cameraType=Class.forName("com.sony.scalar.hardware.CameraEx");
                Class<?> optionsType=Class.forName("com.sony.scalar.hardware.CameraEx$OpenOptions");
                Object options=optionsType.newInstance();
                optionsType.getMethod("setPreview",boolean.class).invoke(options,true);
                optionsType.getMethod("setInheritSetting",boolean.class).invoke(options,true);
                stage("media lookup");
                String[] media=(String[])Class.forName("com.sony.scalar.provider.AvindexStore").getMethod("getExternalMediaIds").invoke(null);
                if(media==null||media.length==0)throw new IllegalStateException("No external media");
                optionsType.getMethod("setTargetMedia",String.class).invoke(options,media[0]);
                record("open_begin","preview=true inherit=true media="+media[0]+" path=ordinary");
                if(closing){attempt.close();return;}
                stage("CameraEx.open");
                cameraEx=cameraType.getMethod("open",int.class,optionsType).invoke(null,0,options);
                stage("getNormalCamera");
                camera=(Camera)invoke("getNormalCamera");record("open_return","");
                if(closing){attempt.close();return;}
                stage("shutter listener");
                listen(cameraEx,"setShutterListener","ShutterListener",new Callback(){public void call(Object[] args)throws Exception{
                    int result=((Integer)args[0]).intValue();attempt.shutter(result);
                    if(!released){
                        if(!focusHeld&&!attempt.pending())camera.cancelAutoFocus();
                        if(lutEnabled&&result==0){if(attempt.pending())show("Shutter OK; waiting for RAW processing...");return;}
                        show(result==0?"Shutter OK. Check photo in native playback.\nOne test per launch. MENU / Exit to finish.":
                            "Shutter status="+result+" (1=canceled, 2=error)\nMENU / Exit to finish.");
                    }
                }});
                stage("AF and preview listeners");
                optional("setAutoFocusStartListener","AutoFocusStartListener",new Callback(){public void call(Object[] args){record("af_start","");}});
                optional("setAutoFocusDoneListener","AutoFocusDoneListener",new Callback(){public void call(Object[] args){record("af_done","status="+args[0]);}});
                optional("setPreviewStartListener","PreviewStartListener",new Callback(){public void call(Object[] args){record("preview_start","");}});
                if(closing){attempt.close();return;}
                stage("review listener");
                try{
                    Class<?> reviewType=Class.forName("com.sony.scalar.hardware.CameraEx$AutoPictureReviewControl");
                    review=reviewType.newInstance();
                    listen(review,"setPictureReviewStartListener","PictureReviewStartListener",new Callback(){public void call(Object[] args){record("review_start","");}});
                    cameraType.getMethod("setAutoPictureReviewControl",reviewType).invoke(cameraEx,review);
                }catch(Exception e){record("review_listener_unavailable",cause(e).toString());}
                if(closing){attempt.close();return;}
                camera.setErrorCallback(new Camera.ErrorCallback(){public void onError(int error,Camera owner){record("camera_error","code="+error);show("Camera error="+error);}});
                stage("preview surface");
                camera.setPreviewDisplay(surface.getHolder());
                if(closing){attempt.close();return;}
                stage("parameter read");
                Camera.Parameters p=camera.getParameters();StringBuilder values=new StringBuilder();
                for(String key:new String[]{"scene-mode","drive-mode","storage-fmt","picture-size","jpeg-quality","focus-mode","af-mode","flash-mode","hdr-mode","shutter-speed-nume","shutter-speed-deno"})
                    values.append(key).append('=').append(p.get(key)).append(' ');
                record("parameters",values.toString());
                if(closing){attempt.close();return;}
                if(lutEnabled){
                    lutCapture=new LutCapture(CaptureTestActivity.this,cameraEx,camera,new LutCapture.Host(){
                        public void event(String name,String detail){record(name,detail);}
                        public void stage(String name){CaptureTestActivity.this.stage(name);}
                        public void raw(Object raw){receiveRaw(raw);}
                    });
                    lutCapture.prepare();
                }
                if(closing){attempt.close();return;}
                attempt.ready();stage("ready");record("ready","lut="+lutEnabled+" preview started by OpenOptions");
                show("Ready — Capture / full shutter\nCentre activates selected button. MENU exits.");
            }catch(Throwable e){attempt.close();if(e instanceof Exception)throw (Exception)e;throw new RuntimeException(e);}
        }});
    }
    private void receiveRaw(final Object raw){
        Runnable process=new Runnable(){public void run(){
            record("raw_received","");
            if(!attempt.raw()){
                record("unexpected_raw","not accepted");
                try{raw.getClass().getMethod("release").invoke(raw);}catch(Exception e){record("raw_release_error",cause(e).toString());}
                return;
            }
            try{
                String result=lutCapture.process(raw);stage("complete");show(result+"\nMENU exits; toggle LUT to start another test.");
            }catch(Throwable e){record("lut_capture_error",cause(e).toString());stage("complete");show("LUT processing failed: "+cause(e)+"\nCheck log / native playback. MENU exits.");}
            finally{
                if(!focusHeld&&camera!=null)try{camera.cancelAutoFocus();}catch(Exception e){record("af_cancel_error",e.toString());}
                attempt.processed();
            }
        }};
        if(!work.post(process))try{raw.getClass().getMethod("release").invoke(raw);}catch(Exception e){record("late_raw_release_error",cause(e).toString());}
    }
    private void toggleLut(){
        if(closing||changingMode)return;changingMode=true;
        show("Switching LUT "+(lutEnabled?"OFF":"ON")+"...");
        submit("toggle_lut",new Operation(){public void run(){
            if(attempt.pending()){changingMode=false;show("Finish or cancel this capture before changing LUT.");return;}
            if(closing){changingMode=false;return;}
            record("toggle_lut","from="+lutEnabled+" to="+!lutEnabled);
            restartWithLut=!lutEnabled;restarting=true;requestClose();
        }});
    }
    private void restart(){
        show("Reopening camera with LUT "+(restartWithLut?"ON":"OFF")+"...");
        logWriter.flush(new Runnable(){public void run(){ui.post(new Runnable(){public void run(){
            if(destroyed)return;
            if(exitRequested){nativeExit();return;}
            Intent intent=new Intent(CaptureTestActivity.this,CaptureTestActivity.class);
            intent.putExtra("lut_enabled",restartWithLut);startActivity(intent);finish();
        }});}});
    }
    private void take(){if(closing||changingMode)return;submit("capture",new Operation(){public void run()throws Exception{
        if(closing||changingMode||!attempt.available())return;
        show("Capture requested...\nRelease does not cancel. Select Cancel to cancel.");
        attempt.take();
        work.postDelayed(new Runnable(){public void run(){if(attempt.pending()){
            record("still_pending","10 s since request; stage="+stage+" lut="+lutEnabled);
            show("Capture still pending: "+stage+"\nCancel requests cancellation; MENU exits after completion.");
        }}},10000);
    }});}
    private void focus(final boolean held){if(closing)return;submit("focus",new Operation(){public void run(){
        if(camera==null||released)return;focusHeld=held;
        if(attempt.pending())return;
        if(held&&attempt.available()){
            record("af_request","");camera.autoFocus(new Camera.AutoFocusCallback(){public void onAutoFocus(boolean success,Camera owner){record("af_callback","success="+success);}});
        }else if(!held){record("af_cancel","");camera.cancelAutoFocus();}
    }});}
    private void cancel(){submit("cancel",new Operation(){public void run()throws Exception{
        if(attempt.pending()){show("Cancel requested; waiting for shutter callback...");attempt.cancel();}
    }});}
    private void requestExit(){
        record("exit_button","stage="+stage+" released="+released);
        exitRequested=true;restarting=false;if(released){nativeExit();return;}requestClose();
    }
    private void requestClose(){
        closing=true;show("Exit requested; waiting for "+stage+"...");
        submit("close",new Operation(){public void run()throws Exception{
            record("close_request","pending="+attempt.pending());stage("capture cancellation / release");attempt.close();
            if(attempt.pending())show("Cancel requested; waiting for Sony acknowledgement...");
        }});
    }
    private void releaseCamera(){
        record("release_begin","");
        if(lutCapture!=null){stage("release RAW sequence / restore settings");lutCapture.close();lutCapture=null;}
        // Same ordinary-camera release order as Sony ExecutorCreator.
        stage("Camera.release");
        if(camera!=null)try{camera.release();}catch(Exception e){record("normal_release_error",e.toString());}
        stage("CameraEx.release");
        if(cameraEx!=null)try{invoke("release");}catch(Exception e){record("extended_release_error",cause(e).toString());}
        camera=null;cameraEx=null;review=null;listeners.clear();released=true;
        record("release_end","");thread.quit();
        if(destroyed)logWriter.shutdown();
        ui.post(new Runnable(){public void run(){if(!destroyed){if(exitRequested)nativeExit();else if(restarting)restart();else show("Camera closed. MENU / Exit to finish.");}}});
    }
    private void nativeExit(){
        if(exiting||destroyed)return;exiting=true;
        show("Camera released. Finishing log write...");record("native_exit_requested","");
        // Drain outstanding SD writes before Sony suspends Android. UI stays live.
        logWriter.flush(new Runnable(){public void run(){ui.post(new Runnable(){public void run(){
            if(destroyed)return;
            show("Returning to camera...");
            Exit.run(CaptureTestActivity.this,ui,new Exit.Report(){
                public void event(String name,String detail){android.util.Log.i("CaptureTest",name+" "+detail);}
                public void failed(Exception error){exiting=false;record("exit_failed",cause(error).toString());show("Exit failed: "+cause(error)+"\nPress MENU to retry.");}
            });
        }});}});
    }
    @Override protected void onResume(){
        super.onResume();active=true;
        record("activity_resume","surface_available="+surfaceAvailable);
        ui.removeCallbacks(progress);ui.post(progress);
        Intent info=new Intent("com.android.server.DAConnectionManagerService.AppInfoReceive");
        info.putExtra("package_name",getPackageName());info.putExtra("class_name",getClass().getName());
        info.putExtra("large_category","CATEGORY_REC");info.putExtra("small_category","STILL");
        info.putExtra("pullingback_key",new String[]{"KEY_USB_CONNECT"});info.putExtra("resume_key",new String[0]);sendBroadcast(info);
        openIfReady();
    }
    @Override protected void onPause(){active=false;if(!released)requestClose();super.onPause();}
    @Override protected void onDestroy(){destroyed=true;ui.removeCallbacks(progress);if(!released)requestClose();else logWriter.shutdown();super.onDestroy();}
    public void surfaceCreated(SurfaceHolder holder){
        if(holder!=surface.getHolder())return;
        surfaceAvailable=true;record("surface_created","android_valid="+holder.getSurface().isValid());openIfReady();
    }
    public void surfaceChanged(SurfaceHolder holder,int format,int width,int height){
        if(holder!=surface.getHolder())return;
        surfaceAvailable=true;record("surface_changed","width="+width+" height="+height+" android_valid="+holder.getSurface().isValid());openIfReady();
    }
    public void surfaceDestroyed(SurfaceHolder holder){
        if(holder!=surface.getHolder())return;
        surfaceAvailable=false;record("surface_destroyed","");if(opening&&!released)requestClose();
    }
    private static boolean code(KeyEvent e,int value){return e.getKeyCode()==value||e.getScanCode()==value;}
    @Override public boolean dispatchKeyEvent(final KeyEvent e){
        boolean half=code(e,516)||code(e,KeyEvent.KEYCODE_FOCUS),halfOff=code(e,772);
        boolean full=code(e,518)||code(e,KeyEvent.KEYCODE_CAMERA),fullOff=code(e,774);
        boolean centre=e.getKeyCode()==KeyEvent.KEYCODE_DPAD_CENTER||e.getKeyCode()==KeyEvent.KEYCODE_ENTER||e.getScanCode()==232;
        boolean menu=e.getKeyCode()==KeyEvent.KEYCODE_MENU||e.getKeyCode()==KeyEvent.KEYCODE_BACK||e.getScanCode()==514;
        // Let Android activate the focused Capture/AF/Cancel/Exit button.
        // Intercepting centre here used to turn a selected Exit into Capture.
        if(centre&&getCurrentFocus() instanceof Button)return super.dispatchKeyEvent(e);
        if(!half&&!halfOff&&!full&&!fullOff&&!centre&&!menu&&!code(e,517))return super.dispatchKeyEvent(e);
        if(e.getRepeatCount()!=0)return true;
        submit("key",new Operation(){public void run(){record("key","key="+e.getKeyCode()+" scan="+e.getScanCode()+" action="+e.getAction()+" event_ms="+e.getEventTime());}});
        if(halfOff||(half&&e.getAction()==KeyEvent.ACTION_UP))focus(false);
        else if(e.getAction()==KeyEvent.ACTION_DOWN){
            if(half)focus(true);else if(full||centre)take();else if(menu)requestExit();
        }
        return true;
    }
}
