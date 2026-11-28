package org.paulyang.pmcalutlite;
import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.Camera;
import java.util.concurrent.*;

/** Deliberately stalled native processing double for the real CameraSession. */
final class LutCapture {
    boolean saveOriginal,saveRaw,shotOriginal,shotRaw;int outputArms;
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
    interface Host {void event(String name,String detail);void stage(String name,String detail);void raw(Object raw,int shot);}
    static volatile LutCapture latest;static volatile int releases;static CountDownLatch entered,proceed,rawFreed;
    static boolean emitOnClose,failRegister,failPrepare,failProcess,failRearm,safeFallback;
    static CountDownLatch prepareEntered,prepareContinue;
    final Host host;Camera camera;int closes,registrations,rearms;
    LutCapture(Context c,Host host){this.host=host;latest=this;}
    void preflight(){host.event("test_preflight","");}
    String lutName(){return NAME;}
    void prepare()throws Exception{
        host.event("test_prepare","");
        if(prepareEntered!=null){prepareEntered.countDown();if(!prepareContinue.await(3,TimeUnit.SECONDS))throw new AssertionError("prepare blocked");}
        if(failPrepare)throw new IllegalStateException("simulated LUT preparation failure");
    }
    void configure(Object ex,Camera camera,boolean legacy){this.camera=camera;host.event("test_configure","");}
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
