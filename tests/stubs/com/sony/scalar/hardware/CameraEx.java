package com.sony.scalar.hardware;
import android.hardware.Camera;
import java.util.concurrent.*;
import java.util.*;
import android.util.Pair;
public final class CameraEx {
    public static volatile CameraEx latest;
    public static OpenOptions lastOptions;
    public static int opens;
    public static boolean controlsFixture;
    public static String focusAreaFixture,focusAreaValuesFixture;
    public static final Map<String,String> modifierAreaAliases=new HashMap<String,String>();
    public boolean toggled,focusHeld;public int program;
    public static CountDownLatch openEntered,openContinue;
    public final Camera camera=new Camera();public int releases,takes,cancels;
    public volatile ShutterListener shutter;
    public volatile PreviewStartListener preview;
    public interface AutoFocusStartListener {void onAutoFocusStart();}
    public interface AutoISOSensitivityListener {void onChanged(int iso,CameraEx camera);}
    public AutoISOSensitivityListener autoIso;
    public void setAutoISOSensitivityListener(AutoISOSensitivityListener value){autoIso=value;}
    public interface AutoFocusDoneListener {void onAutoFocusDone(int status,int[] indexes);}
    public interface FocusAreaListener {void onFocusArea(FocusAreaInfos infos);}
    public AutoFocusStartListener afStart;public AutoFocusDoneListener afDone;public FocusAreaListener afArea;
    public void setAutoFocusStartListener(AutoFocusStartListener l){afStart=l;}
    public void setAutoFocusDoneListener(AutoFocusDoneListener l){afDone=l;}
    public void setFocusAreaListener(FocusAreaListener l){afArea=l;}
    public static final class FrameRect {public int left,top,right,bottom;public FrameRect(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}}
    public static final class FocusAreaRectInfo {
        public boolean enable=true;public int index;public FrameRect rect;
        public FocusAreaRectInfo(int i,int l,int t,int r,int b){index=i;rect=new FrameRect(l,t,r,b);}
    }
    public static final class FocusAreaInfos {
        public String focusAreaMode;public FocusAreaRectInfo[] rectInfos;
        public FocusAreaInfos(String mode,FocusAreaRectInfo... rects){focusAreaMode=mode;rectInfos=rects;}
    }
    public FocusAreaInfos[] getFocusAreaInfos(int aspect){return new FocusAreaInfos[]{new FocusAreaInfos("multi",
        new FocusAreaRectInfo(0,-900,-900,900,900),new FocusAreaRectInfo(1,-300,-200,-100,0),new FocusAreaRectInfo(2,100,0,300,200))};}
    public CameraEx(){camera.previewEvent=new Runnable(){public void run(){sendPreview();}};
        if(controlsFixture)for(String pair:new String[]{"scene-mode=aperture-priority","scene-mode-values=program-auto,aperture-priority,shutter-speed,manual-exposure",
            "iso-sensitivity=0","iso-sensitivity-values=0,100,200,400,800","whitebalance=auto","whitebalance-values=auto,daylight,shade",
            "exposure-compensation=0","min-exposure-compensation=-9","max-exposure-compensation=9","exposure-compensation-step=0.333333",
            "aperture=560","shutter-speed-nume=1","shutter-speed-deno=125","auto-exposure-lock=false","preview-size=640x480",
            "focus-mode=auto","focus-mode-values=auto,manual,dmf","auto-focus-mode=af-s","focus-area-type=multi",
            "focus-area-type-values=multi,center,flex-spot","focus-point-x=0","focus-point-y=0","face-detection-mode=off","face-detection-mode-values=off,auto",
            "metering-mode=multi","metering-mode-values=multi,center","flash-mode=off","flash-mode-values=off,auto","flash-compensation=0"}){
            int at=pair.indexOf('=');camera.actual.set(pair.substring(0,at),pair.substring(at+1));
        }
        if(focusAreaFixture!=null)camera.actual.set("focus-area-type",focusAreaFixture);
        if(focusAreaValuesFixture!=null)camera.actual.set("focus-area-type-values",focusAreaValuesFixture);
    }
    public void incrementAperture(){camera.actual.set("aperture",Integer.toString(Integer.parseInt(camera.actual.get("aperture"))+10));}
    public void decrementAperture(){camera.actual.set("aperture",Integer.toString(Integer.parseInt(camera.actual.get("aperture"))-10));}
    public void incrementShutterSpeed(){camera.actual.set("shutter-speed-deno",Integer.toString(Integer.parseInt(camera.actual.get("shutter-speed-deno"))+1));}
    public void decrementShutterSpeed(){camera.actual.set("shutter-speed-deno",Integer.toString(Integer.parseInt(camera.actual.get("shutter-speed-deno"))-1));}
    public void setToggleFocusMode(boolean value){toggled=value;}
    public boolean failHold;
    public static boolean sizesAvailable=true,refuseSize;
    public void startFocusHold(){if(failHold)throw new IllegalStateException("hold refused");focusHeld=true;}
    public void stopFocusHold(){focusHeld=false;}
    public void adjustProgramLine(int delta){program+=delta;}
    public static final class ParametersModifier {
        final Camera.Parameters p;ParametersModifier(Camera.Parameters p){this.p=p;}
        public void setRGBMatrix(int[] values){StringBuilder s=new StringBuilder();for(int v:values){if(s.length()>0)s.append(',');s.append(v);}p.set("rgb-matrix",s.toString());p.set("rgb-matrix-mode","true");}
        public List<String> getSupportedAutoFocusModes(){return Arrays.asList("af-s","af-c","af-a");}
        public String getAutoFocusMode(){return p.get("auto-focus-mode");}
        public void setAutoFocusMode(String value){p.set("auto-focus-mode",value);}
        public int getMinFlashCompensation(){return -3;}public int getMaxFlashCompensation(){return 3;}
        public int getFlashCompensation(){return Integer.parseInt(p.get("flash-compensation"));}
        public float getFlashCompensationStep(){return 0.333333f;}
        public void setFlashCompensation(int value){p.set("flash-compensation",Integer.toString(value));}
        public void setISOSensitivity(int value){p.set("iso-sensitivity",Integer.toString(value));}
        public void setFaceDetectionMode(String value){p.set("face-detection-mode",value);}
        public void setFocusAreaMode(String value){String alias=modifierAreaAliases.get(value);p.set("focus-area-type",alias==null?value:alias);}
        public List<String> getSupportedFocusAreaFlexibleSpotSizes(){if(!sizesAvailable)throw new UnsupportedOperationException();return Arrays.asList("small","midium","large");}
        public String getFocusAreaFlexibleSpotSize(){if(!sizesAvailable)throw new UnsupportedOperationException();String s=p.get("spot-size");return s==null?"midium":s;}
        public void setFocusAreaFlexibleSpotSize(String value){if(!refuseSize)p.set("spot-size",value);}
        public List<Integer> getSupportedPreviewMagnification(){return controlsFixture?Arrays.asList(1,2):Collections.<Integer>emptyList();}
        public boolean getPreviewMagnificationOnManualFocus(){return true;}
        public int getPreviewMagnificationTimeOnManualFocus(){return 0;}
    }
    public ParametersModifier createParametersModifier(Camera.Parameters p){return new ParametersModifier(p);}
    public GammaTable gamma,createdGamma;public boolean failDetach,failAttach;
    public static final class GammaTable {
        public byte[] bytes=new byte[2048];public int releases;public boolean corrupt;
        public int getSize(){return bytes.length;}
        public void setPictureEffectGammaForceOff(boolean value){if(value)throw new AssertionError();}
        public int write(java.io.InputStream in)throws java.io.IOException{return in.read(bytes);}
        public int read(byte[] out){System.arraycopy(bytes,0,out,0,out.length);if(corrupt)out[0]++;return out.length;}
        public void release(){releases++;if(releases>1)throw new AssertionError("gamma double release");}
    }
    public GammaTable createGammaTable(){createdGamma=new GammaTable();return createdGamma;}
    public GammaTable getExtendedGammaTable(){return gamma;}
    public void setExtendedGammaTable(GammaTable table){
        if(failDetach&&table!=createdGamma)throw new IllegalStateException("detach failed");
        gamma=table;if(failAttach&&table==createdGamma)throw new IllegalStateException("partially attached");
    }
    public interface PreviewMagnificationListener {void onChanged(boolean on,int ratio,int level,Pair<Integer,Integer> position);void onInfoUpdated(boolean turning,Pair<Integer,Integer> position);}
    public PreviewMagnificationListener magnifier;public int magnified;
    public void setPreviewMagnificationListener(PreviewMagnificationListener value){magnifier=value;}
    public void setPreviewMagnification(int level,Pair<Integer,Integer> position){magnified=level;if(magnifier!=null)magnifier.onChanged(true,200,level,position);}
    public void stopPreviewMagnification(){magnified=0;}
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
    public String isoAtTake;
    public void burstableTakePicture(){isoAtTake=camera.actual.get("iso-sensitivity");takes++;}
    public void cancelTakePicture(){cancels++;}
    public void release(){releases++;if(releases>1)throw new AssertionError("extended camera double release");}
}
