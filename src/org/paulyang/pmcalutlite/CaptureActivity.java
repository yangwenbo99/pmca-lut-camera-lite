package org.paulyang.pmcalutlite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.File;

/** M1: plain widgets; no camera/file work, preview animation or idle redraws. */
public final class CaptureActivity extends Activity implements SurfaceHolder.Callback {
    private final Handler ui=new Handler();
    private CameraSession session;
    private DisplaySession display;
    private LogWriter logs;
    private Journal journal;
    private SurfaceView surface;
    private TextView title,detail,timer;
    private ReviewView review;
    private Button capture,clearCaches;
    private Bitmap image;
    private String stage="Starting",sessionId;
    private String displayError;
    private long stageAt=SystemClock.elapsedRealtime();
    private boolean active,surfaceReady,opening,closing,destroyed,exitRequested,exiting,stageWaitLogged;
    private boolean preparing,cameraSetupReady,displayReady,finishWhenClosed,clearingCaches;

    @Override public void onCreate(Bundle saved){super.onCreate(saved);
        sessionId=java.util.UUID.randomUUID().toString();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        journal=new Journal(new File(Environment.getExternalStorageDirectory(),"LUTLITE/DIAG"));logs=new LogWriter(journal);
        FrameLayout root=new FrameLayout(this);surface=new SurfaceView(this);
        surface.getHolder().setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);surface.getHolder().addCallback(this);
        root.addView(surface,new FrameLayout.LayoutParams(-1,-1));
        review=new ReviewView();review.setBackgroundColor(Color.BLACK);review.setVisibility(View.INVISIBLE);
        FrameLayout.LayoutParams picture=new FrameLayout.LayoutParams(-1,-1);picture.topMargin=76;picture.bottomMargin=52;root.addView(review,picture);
        LinearLayout header=new LinearLayout(this);header.setOrientation(LinearLayout.VERTICAL);header.setBackgroundColor(Color.BLACK);
        title=text(18);detail=text(14);timer=text(13);header.addView(title);header.addView(detail);header.addView(timer);
        root.addView(header,new FrameLayout.LayoutParams(-1,76,Gravity.TOP));
        LinearLayout buttons=new LinearLayout(this);buttons.setBackgroundColor(Color.BLACK);
        capture=button(buttons,"Capture",new Runnable(){public void run(){if(!closing)session.take();}});
        button(buttons,"AF",new Runnable(){public void run(){if(!closing)session.focus(true);}});
        button(buttons,"Cancel",new Runnable(){public void run(){session.cancel();}});
        clearCaches=button(buttons,"Clear caches",new Runnable(){public void run(){clearCaches();}});clearCaches.setTextSize(14);clearCaches.setEnabled(false);
        button(buttons,"Exit",new Runnable(){public void run(){exit();}});
        root.addView(buttons,new FrameLayout.LayoutParams(-1,52,Gravity.BOTTOM));setContentView(root);capture.setEnabled(false);
        session=new CameraSession(this,new CameraSession.Listener(){
            public void event(String name,String value){record(name,value);}
            public void display(final boolean sonyGraphics,final Runnable ready){ui.post(new Runnable(){public void run(){
                if(destroyed||!active||closing)return;
                try{display.open(sonyGraphics);displayReady=true;ready.run();}
                catch(Exception e){displayError="Display setup failed. MENU exits; see log.";record("display_setup_error",CameraSession.cause(e).toString());close();show("Error",displayError,false);}
            }});}
            public void status(final String name,final String value,final boolean ready){ui.post(new Runnable(){public void run(){
                if(!destroyed){show(name,value,ready);record("ui_status","stage="+name+" active="+active+" ready="+ready);}
            }});}
            public void image(final Bitmap bitmap){ui.post(new Runnable(){public void run(){
                if(destroyed||!active||closing){bitmap.recycle();return;}
                clearImage();image=bitmap;review.setImageBitmap(bitmap);review.setVisibility(View.VISIBLE);
            }});}
            public void prepared(){ui.post(new Runnable(){public void run(){if(destroyed||closing)return;cameraSetupReady=true;clearCaches.setEnabled(true);openIfReady();}});}
            public void graphics(){ui.post(new Runnable(){public void run(){if(active&&!destroyed&&displayReady)display.show();}});}
            public void closed(){ui.post(new Runnable(){public void run(){
                displayReady=false;display.close();
                if(destroyed){logs.shutdown();return;}
                clearCaches.setEnabled(!clearingCaches);
                if(active&&finishWhenClosed&&!exitRequested){finish();return;}
                if(displayError!=null)show("Error",displayError,false);
                else show("Camera closed","MENU exits. Reopen the app for another shot.",false);
                if(exitRequested)nativeExit();
            }});}
        });
        display=new DisplaySession(ui,new DisplaySession.Listener(){
            public void aspect(float value){review.aspect(value);}
            public void event(String name,String value){record(name,value);}
        });
        show("Starting",LutCapture.NAME,false);record("session","version=0.1.12-m1 android="+Build.VERSION.RELEASE+" sdk="+Build.VERSION.SDK_INT);
    }
    private TextView text(int size){TextView view=new TextView(this);view.setTextColor(Color.WHITE);view.setTextSize(size);view.setSingleLine(true);view.setPadding(8,0,8,0);return view;}
    private Button button(LinearLayout row,String label,final Runnable action){
        Button b=new Button(this);b.setText(label);b.setTextSize(16);b.setTextColor(Color.WHITE);b.setPadding(2,0,2,0);
        StateListDrawable background=new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_pressed},new ColorDrawable(0xff555555));
        background.addState(new int[]{android.R.attr.state_focused},new ColorDrawable(0xff444444));
        background.addState(new int[0],new ColorDrawable(0xff111111));b.setBackgroundDrawable(background);
        b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){action.run();}});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);p.setMargins(2,2,2,2);row.addView(b,p);return b;
    }
    private void show(String name,String value,boolean ready){
        if(!stage.equals(name)){stage=name;stageAt=SystemClock.elapsedRealtime();stageWaitLogged=false;}
        title.setText((closing?"Closing / ":"")+name);detail.setText(value);capture.setEnabled(ready&&!closing);
        ui.removeCallbacks(tick);tick.run();
    }
    private boolean timed(){return !stage.equals("Ready")&&!stage.equals("Complete")&&!stage.equals("Camera closed")&&!stage.equals("Error")&&!stage.equals("Processing failed")&&!stage.equals("Capture ended");}
    private final Runnable tick=new Runnable(){public void run(){
        if(destroyed)return;
        String error=journal.error();
        if(timed()&&!stageWaitLogged&&SystemClock.elapsedRealtime()-stageAt>=10000){
            stageWaitLogged=true;record("ui_stage_wait","stage="+stage+" elapsed_ms="+(SystemClock.elapsedRealtime()-stageAt)+" active="+active+" closing="+closing);
        }
        timer.setText(error.length()>0?"Log error: "+error:(timed()?((SystemClock.elapsedRealtime()-stageAt)/1000)+" s / ":"")+"LUTLITE/DIAG/TEST0.TXT");
        if(active&&timed())ui.postDelayed(this,1000);
    }};
    private void record(String name,String value){String line=SystemClock.elapsedRealtime()+" session="+sessionId+" "+name+" "+value;android.util.Log.i("LutLite",line);logs.write(line);}
    private void openIfReady(){if(active&&cameraSetupReady&&surfaceReady&&!opening&&!closing){opening=true;session.open(surface.getHolder());}}
    private void close(){if(closing)return;closing=true;capture.setEnabled(false);title.setText("Closing / waiting for camera");session.close();}
    private void exit(){exitRequested=true;record("exit_request",stage);close();if(session.released())nativeExit();}
    private void nativeExit(){
        if(exiting||destroyed||!active)return;exiting=true;title.setText("Returning to native camera");record("native_exit_requested","");
        logs.flush(new Runnable(){public void run(){ui.post(new Runnable(){public void run(){
            if(destroyed||!active){exiting=false;return;}
            Exit.run(CaptureActivity.this,ui,new Exit.Report(){
                public void event(String name,String value){android.util.Log.i("LutLite",name+" "+value);}
                public void failed(Exception error){exiting=false;record("exit_error",error.toString());show("Error","Exit failed; MENU retries. "+error,false);}
            });
        }});}});
    }
    private void clearImage(){review.setImageBitmap(null);if(image!=null){image.recycle();image=null;}}
    private void clearCaches(){
        if(clearingCaches)return;clearingCaches=true;
        clearCaches.setEnabled(false);record("cache_clear_requested","");
        new Thread(new Runnable(){public void run(){
            String result;
            try{int count=LutCacheFiles.clear(CaptureActivity.this);result="Caches cleared ("+count+"). Rebuilt on next launch.";record("cache_clear_done","entries="+count);}
            catch(Exception e){result="Could not clear all caches: "+e.getMessage();record("cache_clear_error",e.toString());}
            final String message=result;
            ui.post(new Runnable(){public void run(){clearingCaches=false;if(destroyed)return;clearCaches.setEnabled(true);Toast.makeText(CaptureActivity.this,message,Toast.LENGTH_LONG).show();}});
        }},"lite-cache-clear").start();
    }
    @Override protected void onResume(){super.onResume();active=true;record("resume","");
        if(closing){
            finishWhenClosed=true;
            if(session.released()){if(exitRequested)nativeExit();else finish();}
            else show("Closing","Waiting for the previous camera call to return",false);
            return;
        }
        Intent info=new Intent("com.android.server.DAConnectionManagerService.AppInfoReceive");
        info.putExtra("package_name",getPackageName());info.putExtra("class_name",getClass().getName());
        info.putExtra("large_category","CATEGORY_REC");info.putExtra("small_category","STILL");
        info.putExtra("pullingback_key",new String[]{"KEY_USB_CONNECT"});info.putExtra("resume_key",new String[0]);sendBroadcast(info);
        if(!preparing){preparing=true;session.prepare();}
        openIfReady();ui.removeCallbacks(tick);tick.run();if(exitRequested&&session.released())nativeExit();
    }
    @Override protected void onPause(){active=false;record("pause",stage);ui.removeCallbacks(tick);close();displayReady=false;display.close();super.onPause();}
    @Override protected void onStop(){record("stop",stage);super.onStop();}
    @Override protected void onDestroy(){record("destroy",stage);destroyed=true;ui.removeCallbacks(tick);clearImage();close();if(session.released())logs.shutdown();super.onDestroy();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(logs!=null)record("window_focus","focused="+focused+" stage="+stage);}
    public void surfaceCreated(SurfaceHolder h){if(h==surface.getHolder()){surfaceReady=true;record("surface_created","android_valid="+h.getSurface().isValid());openIfReady();}}
    public void surfaceChanged(SurfaceHolder h,int format,int w,int height){if(h==surface.getHolder()){surfaceReady=true;record("surface_changed",w+"x"+height+" android_valid="+h.getSurface().isValid());openIfReady();}}
    public void surfaceDestroyed(SurfaceHolder h){if(h==surface.getHolder()){record("surface_destroyed",stage);surfaceReady=false;if(opening)close();}}
    private static boolean code(KeyEvent e,int n){return e.getKeyCode()==n||e.getScanCode()==n;}
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        boolean half=code(e,516)||code(e,KeyEvent.KEYCODE_FOCUS),halfOff=code(e,772),full=code(e,518)||code(e,KeyEvent.KEYCODE_CAMERA);
        boolean centre=code(e,232)||code(e,KeyEvent.KEYCODE_DPAD_CENTER)||code(e,KeyEvent.KEYCODE_ENTER);
        boolean menu=code(e,514)||code(e,KeyEvent.KEYCODE_MENU)||code(e,KeyEvent.KEYCODE_BACK);
        if(centre&&getCurrentFocus() instanceof Button){
            if(e.getKeyCode()==KeyEvent.KEYCODE_DPAD_CENTER||e.getKeyCode()==KeyEvent.KEYCODE_ENTER)return super.dispatchKeyEvent(e);
            // Some Sony events carry only scan 232; Android cannot translate it.
            if(e.getRepeatCount()==0&&e.getAction()==KeyEvent.ACTION_UP)getCurrentFocus().performClick();
            return true;
        }
        if(!half&&!halfOff&&!full&&!centre&&!menu&&!code(e,774)&&!code(e,517))return super.dispatchKeyEvent(e);
        if(e.getRepeatCount()!=0)return true;
        record("key","key="+e.getKeyCode()+" scan="+e.getScanCode()+" action="+e.getAction()+" queue_ms="+(SystemClock.uptimeMillis()-e.getEventTime()));
        if(halfOff||(half&&e.getAction()==KeyEvent.ACTION_UP))session.focus(false);
        else if(e.getAction()==KeyEvent.ACTION_DOWN){if(menu)exit();else if(!closing){if(half)session.focus(true);else if(full||centre)session.take();}}
        return true;
    }
    private final class ReviewView extends View {
        private final Paint paint=new Paint();private final RectF destination=new RectF();private final float[] bounds=new float[4];
        private Bitmap bitmap;private float physicalAspect;
        ReviewView(){super(CaptureActivity.this);paint.setFilterBitmap(true);}
        void aspect(float value){physicalAspect=value;fit();}
        void setImageBitmap(Bitmap value){bitmap=value;fit();}
        @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);fit();}
        private void fit(){
            invalidate();if(bitmap==null)return;
            Display display=getWindowManager().getDefaultDisplay();
            float pixelAspect=physicalAspect>0?physicalAspect*display.getHeight()/display.getWidth():1;
            ReviewFit.into(bitmap.getWidth(),bitmap.getHeight(),getWidth(),getHeight(),pixelAspect,bounds);
            destination.set(bounds[0],bounds[1],bounds[2],bounds[3]);
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);canvas.drawColor(Color.BLACK);
            if(bitmap==null||destination.isEmpty())return;
            canvas.drawBitmap(bitmap,null,destination,paint);
        }
    }
}
