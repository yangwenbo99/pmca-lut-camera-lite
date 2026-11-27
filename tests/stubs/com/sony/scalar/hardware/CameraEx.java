package com.sony.scalar.hardware;
import android.hardware.Camera;
import java.util.concurrent.*;
public final class CameraEx {
    public static volatile CameraEx latest;
    public static OpenOptions lastOptions;
    public static int opens;
    public static CountDownLatch openEntered,openContinue;
    public final Camera camera=new Camera();public int releases,takes,cancels;
    public volatile ShutterListener shutter;
    public volatile PreviewStartListener preview;
    public CameraEx(){camera.previewEvent=new Runnable(){public void run(){sendPreview();}};}
    public static class OpenOptions {
        public boolean preview=true;
        public Boolean inherit;public String media;
        public void setPreview(boolean enabled){preview=enabled;}
        public void setInheritSetting(boolean enabled){inherit=enabled;}
        public void setTargetMedia(String id){media=id;}
    }
    public interface ShutterListener {void onShutter(int status);}
    public interface PreviewStartListener {void onPreviewStart();}
    public void setPreviewStartListener(PreviewStartListener listener){preview=listener;}
    public void sendPreview(){camera.previewStarted=true;if(preview!=null)preview.onPreviewStart();}
    public static CameraEx open(int number,OpenOptions options)throws Exception{
        if(openEntered!=null){openEntered.countDown();if(!openContinue.await(3,TimeUnit.SECONDS))throw new AssertionError("open blocked");}
        opens++;latest=new CameraEx();lastOptions=options;
        // Auto-preview can start during open, before callers can attach a listener.
        if(options.preview)latest.sendPreview();
        return latest;
    }
    public Camera getNormalCamera(){return camera;}
    public Camera.Parameters createEmptyParameters(){return new Camera.Parameters();}
    public void setShutterListener(ShutterListener listener){shutter=listener;}
    public void burstableTakePicture(){takes++;}
    public void cancelTakePicture(){cancels++;}
    public void release(){releases++;if(releases>1)throw new AssertionError("extended camera double release");}
}
