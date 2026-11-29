package org.paulyang.pmcalutlite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.File;

/** M1: plain widgets; no camera/file work, preview animation or idle redraws. */
public final class CaptureActivity extends Activity implements SurfaceHolder.Callback {
    private final Handler ui=new Handler();
    private final java.util.concurrent.ExecutorService configWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private File configFile;
    private int textPercent=AppConfig.DEFAULT;
    private int menuPercent=AppConfig.DEFAULT,iconPercent=AppConfig.DEFAULT;
    private boolean finder;
    private boolean configLoaded,savingConfig,configSaveFailed;
    private boolean saveOriginal,saveRaw,outputSaveFailed;
    private int liveMode,liveKey,liveHeld,livePreference;
    private boolean liveSaveFailed,liveReported;
    private String liveText="Preview off";
    private CameraSession session;
    private DisplaySession display;
    private LogWriter logs;
    private Journal journal;
    private SurfaceView surface;
    private FrameLayout root;
    private SettingsView settings;
    private ControlEditorView editor;
    private LutView luts;
    private GalleryView gallery;
    private GalleryDelete galleryDelete;
    private CalibrationView calibrationView;
    private int galleryTiles=4;private boolean galleryOverview=true,gallerySaveFailed;
    private boolean galleryOpening,galleryLaunchPending,galleryPlayHeld,galleryDraining;
    private int galleryGeneration;
    private volatile int lutGeneration;
    private int lutShortcutHeld;
    private int controlGeneration;
    private int unhandledKeyLogs;
    private boolean controlActive,controlReturnMenu,overlaysVisible=true;
    private CameraReadoutView readout;
    private CameraIconRail iconRail;
    private ViewfinderOverlay viewfinder;
    private CameraSettings cameraSettings;
    private final MenuKeys menuKeys=new MenuKeys();
    private TextView title;
    private ReviewView review;
    private boolean captureReady;
    private boolean legacyLayout;
    private float physicalAspect;
    private float iconPixelAspect=1;
    private float previewAspect;
    private String cameraModel,geometryInfo="Waiting for display";
    private Bitmap image;
    private String stage="Starting",sessionId;
    private String stageDetail="";
    private String displayError;
    private long stageAt=SystemClock.elapsedRealtime();
    private boolean active,surfaceReady,opening,closing,destroyed,exitRequested,exiting,stageWaitLogged;
    private boolean preparing,cameraSetupReady,displayReady,finishWhenClosed,clearingCaches;
    private final ResumeRecovery resumeRecovery=new ResumeRecovery();

    @Override public void onCreate(Bundle saved){super.onCreate(saved);
        if(getIntent().getBooleanExtra("gallery_shutter_held",false))menuKeys.blockShutter();
        sessionId=java.util.UUID.randomUUID().toString();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFormat(android.graphics.PixelFormat.RGBA_8888);
        journal=new Journal(new File(Environment.getExternalStorageDirectory(),"LUTLITE/DIAG"));logs=new LogWriter(journal);
        configFile=new File(Environment.getExternalStorageDirectory(),AppConfig.PATH);
        root=new FrameLayout(this);surface=new SurfaceView(this);
        surface.getHolder().setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);surface.getHolder().addCallback(this);
        root.addView(surface,new FrameLayout.LayoutParams(-1,-1));
        viewfinder=new ViewfinderOverlay(this);root.addView(viewfinder,new FrameLayout.LayoutParams(-1,-1));
        title=text(18);int headerHeight=(int)Math.ceil(title.getPaint().descent()-title.getPaint().ascent())+4;
        review=new ReviewView();review.setBackgroundColor(Color.BLACK);review.setVisibility(View.INVISIBLE);
        FrameLayout.LayoutParams picture=new FrameLayout.LayoutParams(-1,-1);picture.topMargin=headerHeight;picture.bottomMargin=32;root.addView(review,picture);
        readout=new CameraReadoutView(this);root.addView(readout,new FrameLayout.LayoutParams(-1,32,Gravity.BOTTOM));
        iconRail=new CameraIconRail(this);FrameLayout.LayoutParams rail=new FrameLayout.LayoutParams(48,168,Gravity.LEFT|Gravity.TOP);
        rail.topMargin=headerHeight+8;root.addView(iconRail,rail);
        root.addView(title,new FrameLayout.LayoutParams(-1,headerHeight,Gravity.TOP));layoutRail();
        setContentView(root);
        session=new CameraSession(this,new CameraSession.Listener(){
            public void event(String name,String value){record(name,value);}
            public void adjustment(final String key){ui.post(new Runnable(){public void run(){if(!destroyed&&!closing)readout.adjustment(key);}});}
            public void viewfinder(final ViewfinderState value){ui.post(new Runnable(){public void run(){if(!destroyed&&!closing){viewfinder.snapshot(value);previewAspect=value.aspect;if(editor!=null)editor.geometry(previewAspect,iconPixelAspect,finder);}}});}
            public void focusHold(final boolean held){ui.post(new Runnable(){public void run(){if(!destroyed)iconRail.focusHold(held);}});}
            public void preview(final int mode,final String text,final boolean baselineWarning){ui.post(new Runnable(){public void run(){
                if(destroyed||closing)return;liveReported=true;liveMode=mode;liveText=text;
                iconRail.previewWarning(baselineWarning);
                configMenuState();updateStatus();
            }});}
            public void previewSelection(final int mode){ui.post(new Runnable(){public void run(){
                if(destroyed||closing)return;livePreference=mode;saveLivePreferences();
            }});}
            public void model(final String value){ui.post(new Runnable(){public void run(){
                if(destroyed||closing)return;cameraModel=value;layoutRail();
            }});}
            public void settings(final CameraSettings value){ui.post(new Runnable(){public void run(){
                if(destroyed||closing)return;
                cameraSettings=value;readout.snapshot(value);iconRail.snapshot(value);if(settings!=null)settings.snapshot(value);
            }});}
            public void panel(final ControlPanel value){ui.post(new Runnable(){public void run(){showControlPanel(value);}});}
            public void controlHint(final String text){ui.post(new Runnable(){public void run(){if(!destroyed&&!closing)Toast.makeText(CaptureActivity.this,text,Toast.LENGTH_LONG).show();}});}
            public void controlsMenu(){ui.post(new Runnable(){public void run(){if(!destroyed&&!closing)openMenu();}});}
            public void displayToggle(){ui.post(new Runnable(){public void run(){
                if(destroyed||closing)return;overlaysVisible=!overlaysVisible;int visibility=overlaysVisible?View.VISIBLE:View.INVISIBLE;
                title.setVisibility(visibility);readout.setVisibility(visibility);iconRail.setVisibility(visibility);overlayVisibility();
            }});}
            public void display(final boolean sonyGraphics,final Runnable ready){ui.post(new Runnable(){public void run(){
                if(destroyed||!active||closing)return;
                legacyLayout=!sonyGraphics;layoutRail();
                try{display.open(sonyGraphics);displayReady=true;ready.run();}
                catch(Exception e){displayError="Display setup failed. MENU exits; see log.";record("display_setup_error",CameraSession.cause(e).toString());close();show("Error",displayError,false);}
            }});}
            public void status(final String name,final String value,final boolean ready){ui.post(new Runnable(){public void run(){
                if(!destroyed){show(name,value,ready);record("ui_status","stage="+name+" active="+active+" ready="+ready);}
            }});}
            public void image(final Bitmap bitmap){ui.post(new Runnable(){public void run(){
                if(destroyed||!active||closing){bitmap.recycle();return;}
                clearImage();image=bitmap;review.setImageBitmap(bitmap);review.setVisibility(View.VISIBLE);imageDisplay();overlayVisibility();
            }});}
            public void prepared(){ui.post(new Runnable(){public void run(){if(destroyed||closing)return;cameraSetupReady=true;menuCacheState();openIfReady();}});}
            public void graphics(){ui.post(new Runnable(){public void run(){if(active&&!destroyed&&displayReady)display.show();}});}
            public void closed(){ui.post(new Runnable(){public void run(){
                displayReady=false;display.close();
                if(destroyed){logs.shutdown();return;}
                if(galleryLaunchPending){if(active)launchGallery();return;}
                menuCacheState();
                if(restartAfterPause())return;
                if(active&&finishWhenClosed&&!exitRequested){finish();return;}
                if(displayError!=null)show("Error",displayError,false);
                else show("Camera closed","MENU exits. Reopen the app for another shot.",false);
                if(exitRequested)nativeExit();
            }});}
        });
        display=new DisplaySession(ui,new DisplaySession.Listener(){
            public void output(float value,boolean evf){physicalAspect=value;finder=evf;viewfinder.finder(evf);review.aspect(value);layoutRail();}
            public void event(String name,String value){record(name,value);}
        });
        show("Starting",LutCapture.NAME,false);record("session","version="+GalleryBuild.VERSION+" android="+Build.VERSION.RELEASE+" sdk="+Build.VERSION.SDK_INT);
        loadConfig();
    }
    private TextView text(int size){
        TextView view=new TextView(this);view.setTextColor(Color.WHITE);UiText.style(view,size);
        view.setSingleLine(true);view.setEllipsize(android.text.TextUtils.TruncateAt.END);view.setIncludeFontPadding(false);
        view.setGravity(Gravity.CENTER_VERTICAL);view.setPadding(8,2,8,2);view.setShadowLayer(2,0,0,Color.BLACK);return view;
    }
    private void layoutRail(){
        int size=AppConfig.pixels(18,textPercent);
        if(title.getTextSize()!=size)title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size);
        int headerHeight=(int)Math.ceil(title.getPaint().descent()-title.getPaint().ascent())+4;
        FrameLayout.LayoutParams header=(FrameLayout.LayoutParams)title.getLayoutParams();
        if(header.height!=headerHeight){header.height=headerHeight;title.setLayoutParams(header);}
        FrameLayout.LayoutParams rail=(FrameLayout.LayoutParams)iconRail.getLayoutParams();
        boolean wide=ReadoutLayout.right(legacyLayout,physicalAspect,root.getWidth(),root.getHeight());
        int gravity=(wide?Gravity.RIGHT:Gravity.LEFT)|Gravity.TOP;
        rail.gravity=gravity;rail.topMargin=headerHeight+8;rail.width=AppConfig.pixels(48,iconPercent);rail.height=AppConfig.pixels(200,iconPercent);
        iconRail.setLayoutParams(rail);iconRail.scale(iconPercent);
        int height=readout.layoutHeight(wide,textPercent);
        FrameLayout.LayoutParams bottom=(FrameLayout.LayoutParams)readout.getLayoutParams();
        if(bottom.height!=height){bottom.height=height;readout.setLayoutParams(bottom);}
        FrameLayout.LayoutParams picture=(FrameLayout.LayoutParams)review.getLayoutParams();
        if(picture.bottomMargin!=height||picture.topMargin!=headerHeight){picture.bottomMargin=height;picture.topMargin=headerHeight;review.setLayoutParams(picture);}
        Display screen=getWindowManager().getDefaultDisplay();
        iconPixelAspect=ScreenGeometry.pixelAspect(ScreenGeometry.aspect(cameraModel,legacyLayout,physicalAspect),screen.getWidth(),screen.getHeight());
        iconRail.pixelAspect(iconPixelAspect);
        viewfinder.pixelAspect(iconPixelAspect);
        if(editor!=null){editor.geometry(previewAspect,iconPixelAspect,finder);editor.scale(menuPercent);}
        if(luts!=null)UiText.scale(luts,menuPercent);
        if(luts!=null)luts.geometry(iconPixelAspect);
        if(gallery!=null)gallery.geometry(iconPixelAspect);
        String info=ScreenGeometry.describe(cameraModel,legacyLayout,physicalAspect,screen.getWidth(),screen.getHeight());
        if(!info.equals(geometryInfo)){
            geometryInfo=info;record("screen_geometry",info);
            if(settings!=null)settings.geometry(iconPixelAspect,info);
        }
    }
    private void loadConfig(){configWorker.execute(new Runnable(){public void run(){
        final int[] loaded={100,100,100,4,0,0};final boolean[] outputs={false,false,true};String failure=null;
        try{for(int kind=0;kind<3;kind++)loaded[kind]=AppConfig.scale(configFile,kind);
            boolean[] saved=AppConfig.outputs(configFile);outputs[0]=saved[0];outputs[1]=saved[1];
            loaded[3]=AppConfig.galleryGrid(configFile);outputs[2]=AppConfig.galleryOverview(configFile);
            int[] preview=AppConfig.preview(configFile);loaded[4]=preview[0];loaded[5]=preview[1];
        }catch(Exception e){failure=e.toString();}
        final String error=failure;
        ui.post(new Runnable(){public void run(){
            if(destroyed||closing)return;configLoaded=true;textPercent=loaded[0];menuPercent=loaded[1];iconPercent=loaded[2];saveOriginal=outputs[0];saveRaw=outputs[1];galleryTiles=loaded[3];galleryOverview=outputs[2];layoutRail();configMenuState();
            liveKey=loaded[5];livePreference=loaded[4];if(!liveReported)liveMode=loaded[4];configMenuState();
            record("ui_config_load",error==null?"scales="+java.util.Arrays.toString(loaded):error);
            if(error!=null)Toast.makeText(CaptureActivity.this,"Could not read SD config; using default text size.",Toast.LENGTH_LONG).show();
        }});
    }});}
    private void configMenuState(){
        if(settings!=null){settings.scales(textPercent,menuPercent,iconPercent,configLoaded,savingConfig,configSaveFailed);settings.outputs(saveOriginal,saveRaw,outputSaveFailed);settings.gallery(galleryTiles,galleryOverview,gallerySaveFailed);settings.preview(liveMode,liveKey,liveSaveFailed);}
    }
    private void previewPreference(boolean key,int value){
        if(!configLoaded||savingConfig||closing)return;
        if(key){liveKey=value;saveLivePreferences();}
        else session.selectPreview(value);
    }
    private void saveLivePreferences(){
        // A temporary hot-key mode must not leak into a later key-binding save.
        final int mode=livePreference,key=liveKey;configMenuState();
        configWorker.execute(new Runnable(){public void run(){
            String failure=null;try{AppConfig.savePreview(configFile,mode,key);}catch(Exception e){failure=e.toString();}
            final String error=failure;ui.post(new Runnable(){public void run(){
                if(destroyed)return;liveSaveFailed=error!=null;configMenuState();record("preview_config_save",error==null?"mode="+mode+" key="+key:error);
                if(error!=null)Toast.makeText(CaptureActivity.this,"Live view preference applies now; SD save failed.",Toast.LENGTH_LONG).show();
            }});
        }});
    }
    private void saveGalleryPreferences(){
        final int tiles=galleryTiles;final boolean overview=galleryOverview;configMenuState();
        configWorker.execute(new Runnable(){public void run(){
            String failure=null;try{AppConfig.saveGallery(configFile,tiles,overview);}catch(Exception e){failure=e.toString();}
            final String error=failure;ui.post(new Runnable(){public void run(){if(destroyed)return;gallerySaveFailed=error!=null;configMenuState();
                record("gallery_config_save",error==null?"tiles="+tiles+" overview="+overview:error);
                if(error!=null)Toast.makeText(CaptureActivity.this,"Gallery preference applies now; SD save failed.",Toast.LENGTH_LONG).show();
            }});
        }});
    }
    private void toggleOutput(boolean raw){
        if(!configLoaded||savingConfig||closing)return;
        final boolean original=outputSaveFailed?saveOriginal:raw?false:!saveOriginal;
        final boolean rawOutput=outputSaveFailed?saveRaw:raw?!saveRaw:false;
        savingConfig=true;configMenuState();
        session.outputs(original,rawOutput,new CameraSession.OutputChange(){public void done(final String error){ui.post(new Runnable(){public void run(){
            if(destroyed)return;
            if(error!=null){savingConfig=false;configMenuState();Toast.makeText(CaptureActivity.this,error,Toast.LENGTH_LONG).show();return;}
            saveOriginal=original;saveRaw=rawOutput;configMenuState();
            configWorker.execute(new Runnable(){public void run(){
                String failure=null;try{AppConfig.saveOutputs(configFile,original,rawOutput);}catch(Exception e){failure=e.toString();}
                final String failureText=failure;
                ui.post(new Runnable(){public void run(){
                    if(destroyed)return;savingConfig=false;outputSaveFailed=failureText!=null;configMenuState();
                    record("output_config_save",failureText==null?"original_jpeg="+original+" raw="+rawOutput:failureText);
                    if(failureText!=null)Toast.makeText(CaptureActivity.this,"Output setting applies now; SD save failed. Press either output toggle to retry.",Toast.LENGTH_LONG).show();
                }});
            }});
        }});}});
    }
    private void changeTextSize(final int kind,int selectedPercent){
        if(!configLoaded||savingConfig||closing||!AppConfig.valid(selectedPercent))return;
        if(kind==0)textPercent=selectedPercent;else if(kind==1)menuPercent=selectedPercent;else iconPercent=selectedPercent;
        final int percent=selectedPercent;savingConfig=true;configSaveFailed=false;layoutRail();configMenuState();
        configWorker.execute(new Runnable(){public void run(){
            String failure=null;try{AppConfig.saveScale(configFile,kind,percent);}catch(Exception e){failure=e.toString();}
            final String error=failure;
            ui.post(new Runnable(){public void run(){
                if(destroyed)return;savingConfig=false;configSaveFailed=error!=null;configMenuState();
                record("ui_config_save",error==null?AppConfig.SCALES[kind]+"="+percent:error);
                if(error!=null)Toast.makeText(CaptureActivity.this,"SD save failed. Select the text size again to retry.",Toast.LENGTH_LONG).show();
            }});
        }});
    }
    private void show(String name,String value,boolean ready){
        if("Capturing".equals(name))showViewfinder();
        if(!stage.equals(name)){stage=name;stageAt=SystemClock.elapsedRealtime();stageWaitLogged=false;}
        stageDetail=value;captureReady=ready&&!closing;
        if(settings!=null)settings.stage(name);
        readout.idle(ready&&!closing);
        iconRail.idle(ready&&!closing);
        if(ready)imageDisplay(); // Camera preview restart may reset the graphics plane.
        ui.removeCallbacks(tick);tick.run();
    }
    private boolean timed(){return !stage.equals("Ready")&&!stage.equals("Complete")&&!stage.equals("Camera closed")&&!stage.equals("Error")&&!stage.equals("Processing failed")&&!stage.equals("Capture ended");}
    private void updateStatus(){
        String error=journal.error();
        String value=exiting?"Returning to native camera":(closing?"Closing / ":"")+stage+
            (timed()?" / "+((SystemClock.elapsedRealtime()-stageAt)/1000)+" s":"")+" / "+(error.length()>0?"Log error: "+error:stageDetail);
        if(!closing&&"Ready".equals(stage)&&error.length()==0)value=liveText+" / "+stageDetail;
        if(!value.contentEquals(title.getText()))title.setText(value);
    }
    private final Runnable tick=new Runnable(){public void run(){
        if(destroyed)return;
        if(timed()&&!stageWaitLogged&&SystemClock.elapsedRealtime()-stageAt>=10000){
            stageWaitLogged=true;record("ui_stage_wait","stage="+stage+" elapsed_ms="+(SystemClock.elapsedRealtime()-stageAt)+" active="+active+" closing="+closing);
        }
        updateStatus();
        if(active&&timed())ui.postDelayed(this,1000);
    }};
    private void record(String name,String value){String line=SystemClock.elapsedRealtime()+" session="+sessionId+" "+name+" "+value;android.util.Log.i("LutLite",line);logs.write(line);}
    private void openIfReady(){if(active&&cameraSetupReady&&surfaceReady&&!opening&&!closing){opening=true;session.open(surface.getHolder());}}
    private void close(){if(closing)return;if(calibrationView!=null)calibrationView.dispose();closeMenu();closing=true;captureReady=false;stageDetail="Waiting for camera";updateStatus();session.close();}
    private void exit(){exitRequested=true;record("exit_request",stage);close();if(session.released())nativeExit();}
    private void nativeExit(){
        if(exiting||destroyed||!active)return;exiting=true;updateStatus();record("native_exit_requested","");
        logs.flush(new Runnable(){public void run(){ui.post(new Runnable(){public void run(){
            if(destroyed||!active){exiting=false;return;}
            Exit.run(CaptureActivity.this,ui,new Exit.Report(){
                public void event(String name,String value){android.util.Log.i("LutLite",name+" "+value);}
                public void failed(Exception error){exiting=false;record("exit_error",error.toString());show("Error","Exit failed; MENU retries. "+error,false);}
            });
        }});}});
    }
    private void imageDisplay(){if(display!=null)display.image(image!=null||gallery!=null||(lutOpen()&&luts.hasPreview()));}
    private void clearImage(){review.setImageBitmap(null);if(image!=null){image.recycle();image=null;}imageDisplay();}
    private void showViewfinder(){clearImage();review.setVisibility(View.INVISIBLE);overlayVisibility();}
    private void overlayVisibility(){viewfinder.setVisibility(overlaysVisible&&image==null&&!menuOpen()&&!lutOpen()&&!galleryOpen()&&!controlActive&&calibrationView==null?View.VISIBLE:View.INVISIBLE);}
    private boolean galleryOpen(){return galleryOpening||gallery!=null;}
    private void openGallery(){
        if(closing||galleryOpen()||galleryDraining||!captureReady||!configLoaded){Toast.makeText(this,"Wait for the camera, SD config and previous gallery read to finish.",Toast.LENGTH_SHORT).show();return;}
        closeMenu();session.focus(false);showViewfinder();
        final int generation=++galleryGeneration;galleryOpening=true;overlayVisibility();
        session.gallery(true,new CameraSession.GalleryChange(){public void done(final String error){ui.post(new Runnable(){public void run(){
            if(destroyed||closing||generation!=galleryGeneration)return;galleryOpening=false;
            if(error!=null){Toast.makeText(CaptureActivity.this,error,Toast.LENGTH_LONG).show();overlayVisibility();return;}
            if(GalleryBuild.SONY){galleryLaunchPending=true;record("gallery_request","sony / release camera");close();show("Opening gallery","Releasing camera for Sony preview API",false);return;}
            gallery=new GalleryView(CaptureActivity.this,false,menuPercent,new GalleryView.Host(){
                public void close(boolean shutter){closeGallery();}
                public void image(){imageDisplay();}
                public void event(String name,String detail){record(name,detail);}
            });gallery.preferences(galleryTiles,galleryOverview,new GalleryView.Preferences(){public void overview(boolean enabled){galleryOverview=enabled;saveGalleryPreferences();}});
            gallery.deletion(new GalleryView.Deletion(){public void transfer(GalleryDelete target){
                galleryDelete=target;galleryLaunchPending=true;record("gallery_delete_handoff",target.jpeg.getName());close();show("Opening gallery","Releasing camera before deletion",false);
            }});
            gallery.geometry(iconPixelAspect);root.addView(gallery,new FrameLayout.LayoutParams(-1,-1));imageDisplay();gallery.start();overlayVisibility();
        }});}});
    }
    private void closeGallery(){
        if(!galleryOpen())return;galleryGeneration++;galleryOpening=false;
        if(gallery!=null){GalleryView old=gallery;gallery=null;root.removeView(old);galleryDraining=true;old.dispose(new Runnable(){public void run(){galleryDraining=false;if(galleryLaunchPending)launchGallery();else resumeAfterGallery();}});}
        else resumeAfterGallery();
        imageDisplay();overlayVisibility();record("gallery_return","embedded / camera retained");
    }
    private void resumeAfterGallery(){if(!closing&&!destroyed)session.gallery(false,new CameraSession.GalleryChange(){public void done(String error){if(error!=null)record("gallery_close",error);}});}
    private void launchGallery(){
        if(!galleryLaunchPending||galleryDraining||destroyed||!active||!session.released())return;galleryLaunchPending=false;
        record("gallery_launch","camera released / sony_preview="+GalleryBuild.SONY);
        Intent intent=new Intent(this,GalleryActivity.class).putExtra("legacy",legacyLayout).putExtra("model",cameraModel).putExtra("menu_percent",menuPercent).putExtra("gallery_tiles",galleryTiles).putExtra("gallery_overview",galleryOverview);
        if(galleryDelete!=null){intent.putExtra("delete_file",galleryDelete.jpeg.getPath()).putExtra("delete_uri",galleryDelete.entry.uri).putExtra("delete_id",galleryDelete.id);galleryDelete=null;}
        startActivity(intent);finish();
    }
    private boolean menuOpen(){return settings!=null&&settings.getVisibility()==View.VISIBLE;}
    private boolean lutOpen(){return luts!=null&&luts.getVisibility()==View.VISIBLE;}
    private void openLuts(int command){
        if(closing)return;
        if(luts==null){
            luts=new LutView(this,new LutView.Host(){
                public void action(int command,LutFiles.Entry entry){lutAction(command,entry);}
                public void cancelPreview(){lutGeneration++;imageDisplay();}
                public void close(){leaveLuts();}
            });root.addView(luts,new FrameLayout.LayoutParams(-1,-1));
        }
        UiText.scale(luts,menuPercent);
        lutGeneration++;settings.setVisibility(View.INVISIBLE);showViewfinder();luts.open(legacyLayout,iconPixelAspect);overlayVisibility();
        lutAction(command,null);
    }
    private void leaveLuts(){
        lutGeneration++;if(luts!=null)luts.hide();imageDisplay();if(settings!=null)settings.resumeMenu();overlayVisibility();
    }
    private void lutStatus(final int generation,final String text,final boolean busy){ui.post(new Runnable(){public void run(){
        if(!destroyed&&!closing&&generation==lutGeneration&&lutOpen())luts.status(text,busy);
    }});}
    private void lutAction(final int command,final LutFiles.Entry entry){
        if(!lutOpen()||closing)return;
        final int generation=lutGeneration;luts.status("Working...",true);
        session.lutTask(new CameraSession.LutTask(){
            java.util.List<LutFiles.Entry> entries;
            Bitmap[] pictures;
            String result="",selected;
            public void run(LutCapture capture,java.util.Map<String,java.util.Map<String,String>> capabilities,boolean matrixSupported)throws Exception{
                if(generation!=lutGeneration)return;
                selected=capture.lutId();
                if(command==LutMenu.SELECT){result=capture.selectLut(entry,true);selected=capture.lutId();}
                else if(command==LutMenu.GENERATE)result=capture.generateLut(entry);
                else if(command==LutMenu.EXPORT_INFO)result=capture.exportCameraInfo(capabilities,matrixSupported);
                else if(command==LutMenu.PREVIEW){pictures=capture.previewLut(entry);result="Preview: "+entry.label();}
                else if(command==LutMenu.CLEAR){int count=LutCacheFiles.clear(CaptureActivity.this);result="Cleared "+count+" cache entries; active look retained.";}
                else{
                    entries=LutFiles.scan(LutCapture.userDirectory());
                    if(command==LutMenu.ALL||command==LutMenu.FIT_ALL){
                        LutCapture.CacheProgress progress=new LutCapture.CacheProgress(){public boolean next(int index,int total,String name){
                            if(generation!=lutGeneration)return false;
                            lutStatus(generation,"Caching "+index+" / "+total+": "+name,true);return true;
                        }};
                        result=command==LutMenu.ALL?capture.cacheAll(entries,progress):capture.cachePreviews(entries,capabilities,matrixSupported,progress);
                    }else result=(entries.size()-1)+" SD LUTs / OK: select / MENU: back";
                }
            }
            public void done(final String error){ui.post(new Runnable(){public void run(){
                if(destroyed||closing||!active||generation!=lutGeneration||!lutOpen()){
                    if(pictures!=null)for(Bitmap bitmap:pictures)bitmap.recycle();return;
                }
                if(entries!=null)luts.scanned(entries,selected);else if(selected!=null)luts.active(selected);
                luts.status(error==null?result:error,false);
                if(pictures!=null){luts.preview(pictures,entry);imageDisplay();}
                record("lut_operation","command="+command+" "+(error==null?result:error));
            }});}
        },command==LutMenu.FIT_ALL||command==LutMenu.EXPORT_INFO,command==LutMenu.EXPORT_INFO);
    }
    private void openControl(String key){
        controlReturnMenu=menuOpen()&&!"magnifier".equals(key);controlActive=true;controlGeneration++;
        if(settings!=null)settings.setVisibility(View.INVISIBLE);ensureEditor();editor.pending();editor.setVisibility(View.VISIBLE);
        showViewfinder();session.editControl(key,controlGeneration);
    }
    private void ensureEditor(){if(editor==null){
        editor=new ControlEditorView(this,new ControlEditorView.Host(){public void action(int action,int count,int selection){
            session.editorAction(controlGeneration,action,count,selection);
        }});editor.geometry(previewAspect,iconPixelAspect,finder);editor.scale(menuPercent);root.addView(editor,new FrameLayout.LayoutParams(-1,-1));
    }}
    private void showControlPanel(ControlPanel value){
        // Every generation change already queues dismissal. Do not retry a failed
        // rollback from a stale result: that would create an unbounded UI/worker loop.
        if(destroyed||closing||!active||value.token!=controlGeneration)return;
        if(value.kind==ControlPanel.CLOSED){
            if(editor!=null)editor.setVisibility(View.GONE);controlActive=false;controlGeneration++;
            if(controlReturnMenu&&settings!=null)settings.resumeMenu();controlReturnMenu=false;
            session.menuState(menuOpen());
            overlayVisibility();
            if(value.message!=null&&value.message.length()>0)Toast.makeText(this,value.message,Toast.LENGTH_SHORT).show();return;
        }
        if(!controlActive){controlReturnMenu=menuOpen();controlActive=true;}
        if(settings!=null)settings.setVisibility(View.INVISIBLE);showViewfinder();ensureEditor();editor.show(value);editor.setVisibility(View.VISIBLE);
    }
    private int menuTraceRemaining;
    private void openCalibration(final boolean allStyles){
        if(closing||!captureReady||savingConfig){Toast.makeText(this,"Wait until the camera is ready.",Toast.LENGTH_SHORT).show();return;}
        closeMenu();showViewfinder();
        calibrationView=new CalibrationView(this,menuPercent,allStyles,new CalibrationView.Host(){
            public void start(){final CalibrationView view=calibrationView;session.calibrate(allStyles,new CameraSession.CalibrationChange(){public void update(final String text,final boolean running,final boolean complete){ui.post(new Runnable(){public void run(){
                if(!destroyed&&!closing&&active&&calibrationView==view)view.status(text,running,complete);
            }});}});}
            public void stop(){session.cancel();}
            public void close(){calibrationView.dispose();root.removeView(calibrationView);calibrationView=null;menuKeys.blockShutter();overlayVisibility();}
            public void exit(){CaptureActivity.this.exit();}
        });root.addView(calibrationView,new FrameLayout.LayoutParams(-1,-1));overlayVisibility();
    }
    private void openMenu(){
        if(closing||!active)return;
        if(galleryOpen()){closeGallery();return;}
        lutGeneration++;if(luts!=null)luts.hide();imageDisplay();
        session.menuState(true);
        session.dismissEditor(controlGeneration++);controlActive=false;controlReturnMenu=false;if(editor!=null)editor.setVisibility(View.GONE);
        menuTraceRemaining=48;
        if(settings==null){
            settings=new SettingsView(this,new SettingsView.Host(){
                public void closeMenu(){CaptureActivity.this.closeMenu();}
                public void clearCaches(){CaptureActivity.this.clearCaches();}
                public void exit(){CaptureActivity.this.exit();}
                public void refreshSettings(){session.inspectControl(-1);}
                public void changeTextSize(int kind,int percent){CaptureActivity.this.changeTextSize(kind,percent);}
                public void toggleOutput(boolean raw){CaptureActivity.this.toggleOutput(raw);}
                public void galleryPreference(boolean grid){if(!configLoaded||savingConfig||closing)return;
                    if(!gallerySaveFailed){if(grid)galleryTiles=galleryTiles==5?2:galleryTiles+1;else galleryOverview=!galleryOverview;}saveGalleryPreferences();}
                public void previewPreference(boolean key,int value){CaptureActivity.this.previewPreference(key,value);}
                public void editControl(String key){CaptureActivity.this.openControl(key);}
                public void cancelCapture(){session.cancel();}
                public void lutMenu(int command){openLuts(command);}
                public void gallery(){openGallery();}
                public void calibration(boolean allStyles){openCalibration(allStyles);}
                public void event(String name,String value){record(name,value);}
            });
            root.addView(settings,new FrameLayout.LayoutParams(-1,-1));
        }
        session.focus(false);session.inspectControl(-1);menuCacheState();settings.geometry(iconPixelAspect,geometryInfo);
        configMenuState();settings.snapshot(cameraSettings);settings.stage(stage);settings.showMenu();overlayVisibility();
    }
    private void closeMenu(){
        closeGallery();
        lutGeneration++;if(luts!=null)luts.hide();imageDisplay();
        session.menuState(false);
        session.dismissEditor(controlGeneration++);controlActive=false;controlReturnMenu=false;
        if(editor!=null)editor.setVisibility(View.GONE);if(settings!=null)settings.hideMenu();
        overlayVisibility();
    }
    private void menuCacheState(){if(settings!=null)settings.cacheState(cameraSetupReady||session.released(),clearingCaches);}
    private void clearCaches(){
        if(clearingCaches||(!cameraSetupReady&&!session.released()))return;clearingCaches=true;
        menuCacheState();record("cache_clear_requested","");
        new Thread(new Runnable(){public void run(){
            String result;
            try{int count=LutCacheFiles.clear(CaptureActivity.this);result="Caches cleared ("+count+"). Rebuilt when needed; active look retained.";record("cache_clear_done","entries="+count);}
            catch(Exception e){result="Could not clear all caches: "+e.getMessage();record("cache_clear_error",e.toString());}
            final String message=result;
            ui.post(new Runnable(){public void run(){clearingCaches=false;if(destroyed)return;menuCacheState();Toast.makeText(CaptureActivity.this,message,Toast.LENGTH_LONG).show();}});
        }},"lite-cache-clear").start();
    }
    @Override protected void onResume(){super.onResume();active=true;record("resume","");
        if(galleryLaunchPending){if(session.released())launchGallery();return;}
        if(closing){
            finishWhenClosed=true;
            if(restartAfterPause())return;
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
    private boolean restartAfterPause(){
        if(!resumeRecovery.take(active,session.released(),exitRequested,destroyed))return false;
        record("resume_relaunch","previous camera session released");
        startActivity(new Intent(this,CaptureActivity.class));finish();return true;
    }
    @Override protected void onPause(){resumeRecovery.paused(closing);active=false;record("pause",stage);ui.removeCallbacks(tick);close();displayReady=false;display.close();super.onPause();}
    @Override protected void onStop(){record("stop",stage);super.onStop();}
    @Override protected void onDestroy(){record("destroy",stage);destroyed=true;configWorker.shutdown();ui.removeCallbacks(tick);clearImage();close();if(session.released())logs.shutdown();super.onDestroy();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(logs!=null)record("window_focus","focused="+focused+" stage="+stage);}
    public void surfaceCreated(SurfaceHolder h){if(h==surface.getHolder()){surfaceReady=true;record("surface_created","android_valid="+h.getSurface().isValid());openIfReady();}}
    public void surfaceChanged(SurfaceHolder h,int format,int w,int height){if(h==surface.getHolder()){surfaceReady=true;layoutRail();record("surface_changed",w+"x"+height+" android_valid="+h.getSurface().isValid());openIfReady();}}
    public void surfaceDestroyed(SurfaceHolder h){if(h==surface.getHolder()){record("surface_destroyed",stage);surfaceReady=false;if(opening)close();}}
    private static boolean code(KeyEvent e,int n){return e.getKeyCode()==n||e.getScanCode()==n;}
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int physical=NativeBindings.physical(e.getKeyCode(),e.getScanCode());
        if(liveHeld!=0&&physical==liveHeld){if(e.getAction()==KeyEvent.ACTION_UP)liveHeld=0;return true;}
        if(liveKey!=0&&physical==liveKey&&calibrationView==null&&!menuOpen()&&!lutOpen()&&!controlActive&&!galleryOpen()){
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){
                liveHeld=physical;if(configLoaded&&!savingConfig&&!closing)session.cyclePreview();
            }return true;
        }
        if(calibrationView!=null){
            if(NativeBindings.modeKey(physical)&&e.getAction()==KeyEvent.ACTION_DOWN)session.modeControl(physical);
            return calibrationView.key(physical,e.getKeyCode(),e.getAction(),e.getRepeatCount());
        }
        if(physical==207&&!lutOpen()&&(galleryOpen()||(!menuOpen()&&!controlActive)||galleryPlayHeld)){
            if(e.getAction()==KeyEvent.ACTION_UP)galleryPlayHeld=false;
            else if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0&&!galleryPlayHeld){galleryPlayHeld=true;if(galleryOpen())closeGallery();else openGallery();}
            return true;
        }
        if(gallery!=null&&gallery.key(physical,e.getAction(),e.getRepeatCount(),legacyLayout))return true;
        if(e.getAction()==KeyEvent.ACTION_UP&&NativeBindings.candidate(physical))session.controlRelease(physical);
        int shortcut=LutMenu.shortcut(physical,legacyLayout);
        if(shortcut!=0&&(lutOpen()||(lutShortcutHeld&(1<<shortcut))!=0)){
            if(e.getAction()==KeyEvent.ACTION_UP)lutShortcutHeld&=~(1<<shortcut);
            else if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0&&(lutShortcutHeld&(1<<shortcut))==0){
                lutShortcutHeld|=1<<shortcut;if(lutOpen())luts.request(shortcut);
            }
            return true;
        }
        if(menuOpen()&&menuTraceRemaining>0){
            menuTraceRemaining--;record("menu_input","key="+e.getKeyCode()+" scan="+e.getScanCode()+" action="+e.getAction()+" repeat="+e.getRepeatCount());
        }
        if(NativeBindings.modeKey(physical)){
            if(e.getAction()==KeyEvent.ACTION_DOWN)session.modeControl(physical);
            return true;
        }
        int routed=menuKeys.route(e.getKeyCode(),e.getScanCode(),e.getAction(),e.getRepeatCount(),menuOpen()||lutOpen()||controlActive||galleryOpen());
        if(routed!=MenuKeys.PASS){
            if(galleryOpen()){
                if(gallery!=null&&routed!=MenuKeys.EAT)gallery.action(routed,e.getAction()==KeyEvent.ACTION_MULTIPLE?e.getRepeatCount():1,ControlLayout.input(physical)!=null);
                else if(routed==MenuKeys.CLOSE||routed==MenuKeys.BACK)closeGallery();
                return true;
            }
            if(routed==MenuKeys.OPEN){if(closing)exit();else openMenu();}
            else if(routed==MenuKeys.CLOSE)closeMenu();
            else if(routed==MenuKeys.BACK&&controlActive&&editor.grid()&&(code(e,514)||code(e,KeyEvent.KEYCODE_MENU)))openMenu();
            else if(routed!=MenuKeys.EAT){
                int count=e.getAction()==KeyEvent.ACTION_MULTIPLE?e.getRepeatCount():1;
                if(lutOpen())luts.action(routed,count);
                else if(controlActive)editor.navigate(routed,count,ControlLayout.input(physical)!=null);else settings.action(routed,e.getEventTime(),count);
            }
            return true;
        }
        boolean half=code(e,516)||code(e,KeyEvent.KEYCODE_FOCUS),halfOff=code(e,772),full=code(e,518)||code(e,KeyEvent.KEYCODE_CAMERA);
        boolean menu=code(e,514)||code(e,KeyEvent.KEYCODE_MENU)||code(e,KeyEvent.KEYCODE_BACK);
        if(NativeBindings.candidate(physical)){
            if(physical==520){if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0&&!closing)openControl("fn");return true;}
            if(e.getAction()==KeyEvent.ACTION_DOWN||e.getAction()==KeyEvent.ACTION_MULTIPLE)
                session.control(physical,e.getRepeatCount(),e.getAction()==KeyEvent.ACTION_MULTIPLE?e.getRepeatCount():1,controlGeneration);
            return true;
        }
        if(!half&&!halfOff&&!full&&!menu&&!code(e,774)&&!code(e,517)){
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0&&unhandledKeyLogs++<32)
                record("unhandled_key","key="+e.getKeyCode()+" scan="+e.getScanCode());
            return super.dispatchKeyEvent(e);
        }
        if(e.getRepeatCount()!=0)return true;
        record("key","key="+e.getKeyCode()+" scan="+e.getScanCode()+" action="+e.getAction()+" queue_ms="+(SystemClock.uptimeMillis()-e.getEventTime()));
        if(halfOff||(half&&e.getAction()==KeyEvent.ACTION_UP))session.focus(false);
        else if(e.getAction()==KeyEvent.ACTION_DOWN){if(menu)exit();else if(!closing){if(half){if(captureReady)showViewfinder();session.focus(true);}else if(full)session.take();}}
        return true;
    }
    private final class ReviewView extends View {
        private final Paint paint=new Paint();private final RectF destination=new RectF();private final float[] bounds=new float[4];
        private Bitmap bitmap;private float physicalAspect;
        ReviewView(){super(CaptureActivity.this);paint.setFilterBitmap(true);paint.setDither(true);}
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
