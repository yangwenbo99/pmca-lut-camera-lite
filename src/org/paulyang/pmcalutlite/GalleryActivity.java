package org.paulyang.pmcalutlite;

import android.app.Activity;
import android.content.Intent;
import android.os.*;
import android.view.*;
import java.io.File;

/** Camera-free gallery for deletion or optional Sony previews, entered after release. */
public final class GalleryActivity extends Activity {
    private final Handler ui=new Handler();private final MenuKeys keys=new MenuKeys();
    private GalleryView gallery;private DisplaySession display;private LogWriter logs;
    private boolean leaving,active,returnShutterHeld;private boolean legacy;private String model;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);getWindow().setFormat(android.graphics.PixelFormat.RGBA_8888);
        logs=new LogWriter(new Journal(new File(Environment.getExternalStorageDirectory(),"LUTLITE/GALDIAG")));
        legacy=getIntent().getBooleanExtra("legacy",false);model=getIntent().getStringExtra("model");
        gallery=new GalleryView(this,GalleryBuild.SONY,getIntent().getIntExtra("menu_percent",100),new GalleryView.Host(){
            public void close(boolean shutter){leave(true,shutter);}
            public void image(){if(active&&!leaving)display.image(true);}
            public void event(String name,String detail){record(name,detail);}
        });gallery.preferences(getIntent().getIntExtra("gallery_tiles",4),getIntent().getBooleanExtra("gallery_overview",true),new GalleryView.Preferences(){public void overview(final boolean enabled){
            preferences.execute(new Runnable(){public void run(){try{AppConfig.saveGallery(new File(Environment.getExternalStorageDirectory(),AppConfig.PATH),getIntent().getIntExtra("gallery_tiles",4),enabled);}catch(Exception e){record("gallery_config_error",e.toString());ui.post(new Runnable(){public void run(){android.widget.Toast.makeText(GalleryActivity.this,"SD save failed for zoom overview.",android.widget.Toast.LENGTH_LONG).show();}});}}});
        }});setContentView(gallery);
        String deleteFile=getIntent().getStringExtra("delete_file");
        if(state==null&&deleteFile!=null){
            File file=new File(deleteFile);GalleryIndex.Entry entry=new GalleryIndex.Entry(getIntent().getStringExtra("delete_uri"),0,0);entry.file=file;
            gallery.deleteOnStart(new GalleryDelete(entry,file,getIntent().getLongExtra("delete_id",-1)));
        }
        getIntent().removeExtra("delete_file");
        display=new DisplaySession(ui,new DisplaySession.Listener(){
            public void output(float aspect,boolean finder){geometry(aspect);}
            public void event(String name,String detail){record(name,detail);}
        });geometry(0);record("gallery_activity","sony_preview="+GalleryBuild.SONY+" camera_released=true");
    }
    private void geometry(float aspect){Display screen=getWindowManager().getDefaultDisplay();gallery.geometry(ScreenGeometry.pixelAspect(ScreenGeometry.aspect(model,legacy,aspect),screen.getWidth(),screen.getHeight()));}
    private final java.util.concurrent.ExecutorService preferences=java.util.concurrent.Executors.newSingleThreadExecutor();
    private void record(String name,String detail){String line=SystemClock.elapsedRealtime()+" gallery=camera-free "+name+" "+detail;android.util.Log.i("LutLite",line);logs.write(line);}
    @Override protected void onResume(){
        super.onResume();active=true;if(leaving)return;
        try{display.open(!legacy);display.image(true);}catch(Exception e){record("gallery_display_error",e.toString());}
        gallery.start();
    }
    private void leave(final boolean capture,final boolean shutter){
        if(leaving)return;leaving=true;returnShutterHeld=shutter;record("gallery_leave","capture="+capture+" shutter="+shutter);
        gallery.dispose(new Runnable(){public void run(){
            preferences.execute(new Runnable(){public void run(){ui.post(new Runnable(){public void run(){
            display.close();record("gallery_drained","capture="+capture);
            logs.flush(new Runnable(){public void run(){ui.post(new Runnable(){public void run(){
                if(capture&&active)startActivity(new Intent(GalleryActivity.this,CaptureActivity.class).putExtra("gallery_shutter_held",returnShutterHeld));
                finish();logs.shutdown();
            }});}});
            }});}});preferences.shutdown();
        }});
    }
    @Override protected void onPause(){active=false;leave(false,false);super.onPause();}
    @Override protected void onDestroy(){leave(false,false);super.onDestroy();}
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        int physical=NativeBindings.physical(event.getKeyCode(),event.getScanCode());
        boolean half=physical==516||event.getKeyCode()==KeyEvent.KEYCODE_FOCUS;
        if(physical==772||(half&&event.getAction()==KeyEvent.ACTION_UP))returnShutterHeld=false;
        else if(leaving&&half&&event.getAction()==KeyEvent.ACTION_DOWN)returnShutterHeld=true;
        if(leaving)return true;
        if(physical==207){if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0)leave(true,false);return true;}
        if(gallery.key(physical,event.getAction(),event.getRepeatCount(),legacy))return true;
        int action=keys.route(event.getKeyCode(),event.getScanCode(),event.getAction(),event.getRepeatCount(),true);
        if(action!=MenuKeys.EAT&&action!=MenuKeys.PASS)gallery.action(action,event.getAction()==KeyEvent.ACTION_MULTIPLE?event.getRepeatCount():1,ControlLayout.input(physical)!=null);
        return true;
    }
}
