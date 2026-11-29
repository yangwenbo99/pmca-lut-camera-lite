package org.paulyang.pmcalutlite;
import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.Camera;
import java.util.concurrent.*;

/** Deliberately stalled native processing double for the real CameraSession. */
final class LutCapture {
    boolean saveOriginal,saveRaw,shotOriginal,shotRaw;int outputArms;
    boolean calibration;
    void calibration(boolean value){calibration=value;}
    java.io.File calibrationFile;
    java.io.File savedFile(){return calibrationFile;}
    static boolean failOutputArm;
    void armOutputs()throws Exception{
        if(!Thread.currentThread().getName().equals("lite-camera"))throw new AssertionError();
        if(failOutputArm)throw new java.io.IOException("output registration failed");
        shotOriginal=saveOriginal;shotRaw=saveRaw;outputArms++;
    }
    void setOutputs(boolean original,boolean raw)throws Exception{
        if(!Thread.currentThread().getName().equals("lite-camera"))throw new AssertionError();
        if(original&&raw)throw new IllegalArgumentException();saveOriginal=original;saveRaw=raw;
    }
    static final String NAME="synthetic";
    String cameraIdentity;
    interface Host {void event(String name,String detail);void stage(String name,String detail);void raw(Object raw,int shot);}
    static volatile LutCapture latest;static volatile int releases;static CountDownLatch entered,proceed,rawFreed;
    static boolean emitOnClose,failRegister,failPrepare,failProcess,failRearm,safeFallback;
    static CountDownLatch prepareEntered,prepareContinue;
    final Host host;Camera camera;int closes,registrations,rearms;
    LutCapture(Context c,Host host){this.host=host;latest=this;}
    void preflight(){host.event("test_preflight","");}
    String lutName(){return NAME;}
    String lutId(){return NAME;}
    static StylePreview previewModel;
    static boolean infoMissing,failInfoSave;
    static CountDownLatch infoSaveEntered,infoSaveContinue;
    static java.util.Map<String,String> startupParameters;
    int capabilityScans,infoSaves;
    final java.util.List<Integer> fitModes=new java.util.ArrayList<Integer>();
    private String capabilityContext;
    private java.util.Map<String,java.util.Map<String,String>> capabilities;
    StylePreview stylePreview(){return previewModel;}
    java.util.Map<String,java.util.Map<String,String>> savedCapabilities(String context){return context.equals(capabilityContext)?capabilities:null;}
    void rememberCapabilities(String context,java.util.Map<String,java.util.Map<String,String>> values,boolean matrix){capabilityScans++;capabilityContext=context;capabilities=values;}
    boolean needsCameraInfo(){return infoMissing;}
    String saveCameraInfo()throws Exception{
        if(!Thread.currentThread().getName().equals("lite-process"))throw new AssertionError("camera info write on camera worker");
        infoSaves++;if(infoSaveEntered!=null){infoSaveEntered.countDown();if(!infoSaveContinue.await(3,TimeUnit.SECONDS))throw new AssertionError("info save blocked");}
        if(failInfoSave)return "Camera info not saved: fixture";infoMissing=false;return "";
    }
    static PreviewFit previewResult;
    PreviewFit fitPreview(java.util.Map<String,String> baseline,java.util.Map<String,java.util.Map<String,String>> capabilities,boolean matrix,int mode){
        if(!Thread.currentThread().getName().equals("lite-process"))throw new AssertionError("fit on camera worker");
        fitModes.add(mode);
        return previewResult==null?new PreviewFit():previewResult;
    }
    void prepare()throws Exception{
        host.event("test_prepare","");
        if(prepareEntered!=null){prepareEntered.countDown();if(!prepareContinue.await(3,TimeUnit.SECONDS))throw new AssertionError("prepare blocked");}
        if(failPrepare)throw new IllegalStateException("simulated LUT preparation failure");
    }
    void configure(Object ex,Camera camera,boolean legacy){this.camera=camera;
        if(startupParameters!=null)for(java.util.Map.Entry<String,String> e:startupParameters.entrySet())camera.actual.set(e.getKey(),e.getValue());
        host.event("test_configure","");}
    void register(boolean automaticPreview){
        if(!camera.previewStarted||camera.previewRequests!=(automaticPreview?0:1))throw new AssertionError("Selected preview contract changed");
        registrations++;host.stage("Registering RAW defaults","fixture");
        if(failRegister)throw new IllegalStateException("simulated callback registration failure");
        host.event("test_register","");
    }
    Bitmap process(Object raw)throws Exception{
        camera.previewStarted=false;
        host.stage("Developing","fixture");entered.countDown();
        if(!proceed.await(3,TimeUnit.SECONDS))throw new AssertionError("process blocked");
        release(raw);if(failProcess)throw new IllegalStateException("simulated uncertain store outcome");
        return Bitmap.createBitmap(30,20,Bitmap.Config.ARGB_8888);
    }
    boolean recoverable(){return safeFallback;}
    String saveResult(){return "Store returned / synthetic";}
    void rearm(int shot){if(failRearm)throw new IllegalStateException("simulated rearm failure");rearms++;}
    void close(){closes++;if(emitOnClose){emitOnClose=false;host.raw(new Object(),1);}}
    static void release(Object raw){releases++;if(rawFreed!=null)rawFreed.countDown();}
}
