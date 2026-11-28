package com.sony.scalar.hardware;
import com.sony.scalar.graphics.OptimizedImage;
public final class CameraSequence {
    public static CameraSequence latest;public static boolean failRegister;
    public CameraEx owner;public int registrations;public Options defaults,mapped;
    public ShutterSequenceCallback callback;public int unlocks;
    public static CameraSequence open(CameraEx camera){latest=new CameraSequence();latest.owner=camera;return latest;}
    public interface ShutterSequenceCallback {void onShutterSequence(RawData raw);}
    public static class Options {
        public final java.util.Map<String,Object> values=new java.util.LinkedHashMap<String,Object>();
        public void setOption(String key,String value){values.put(key,value);}
        public void setOption(String key,int value){values.put(key,value);}
        public void setOption(String key,boolean value){values.put(key,value);}
    }
    public void setShutterSequenceCallback(ShutterSequenceCallback callback,Options options){
        this.callback=callback;
        if(owner!=null&&!owner.camera.previewStarted)throw new IllegalStateException("setShutterSequenceCallbackMode failed: no preview");
        registrations++;
        if(registrations==1)defaults=options;else mapped=options;
        if(registrations==2&&failRegister)throw new IllegalStateException("simulated registration failure");
    }
    public int stores,rawStores,releases,failStoreAt;public boolean failStore;
    public final java.util.List<String> saved=new java.util.ArrayList<String>();
    public static class RawData {
        public int releases;
        public void release(){releases++;if(releases>1)throw new AssertionError("RAW double release");}
    }
    public static class DefaultDevelopFilter {
        public static boolean fail,refuseRaw;public static OptimizedImage output;
        private RawData raw;private boolean releaseRaw,rawFile;
        public boolean isSupported(){return true;}
        public void setSource(RawData raw,boolean release){this.raw=raw;releaseRaw=release;}
        public void setRawFileStoreEnabled(boolean enabled){rawFile=enabled&&!refuseRaw;}
        public boolean isRawFileStoreEnabled(){return rawFile;}
        public boolean execute(){output=fail?null:new OptimizedImage();if(output!=null)output.rawCompanion=rawFile;return !fail;}
        public OptimizedImage getOutput(){return output;}
        public void release(){if(releaseRaw){raw.release();releaseRaw=false;}}
    }
    public void storeImage(OptimizedImage image,boolean release){
        if(image.releases!=0)throw new AssertionError("use after release");
        stores++;if(failStore||stores==failStoreAt)throw new IllegalStateException("unknown native outcome");
        saved.add((image.graded?"graded":"original")+(image.rawCompanion?"+raw":"")+(release?":release":":retain"));
        if(release)image.release();
    }
    public void storeImage(RawData raw,boolean release){stores++;rawStores++;if(!release)throw new AssertionError();raw.release();}
    public void setReleaseLock(boolean locked){if(locked)throw new AssertionError();unlocks++;}
    public void release(){releases++;}
}
