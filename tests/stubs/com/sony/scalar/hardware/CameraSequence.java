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
    public int stores,rawStores,releases;public boolean failStore;
    public static class RawData {
        public int releases;
        public void release(){releases++;if(releases>1)throw new AssertionError("RAW double release");}
    }
    public static class DefaultDevelopFilter {
        public static boolean fail;public static OptimizedImage output;
        public boolean isSupported(){return true;}
        public void setSource(RawData raw,boolean release){if(release)throw new AssertionError();}
        public boolean execute(){output=fail?null:new OptimizedImage();return !fail;}
        public OptimizedImage getOutput(){return output;}
        public void release(){}
    }
    public void storeImage(OptimizedImage image,boolean release){
        stores++;if(failStore)throw new IllegalStateException("unknown native outcome");
        if(!release)throw new AssertionError();image.release();
    }
    public void storeImage(RawData raw,boolean release){stores++;rawStores++;if(!release)throw new AssertionError();raw.release();}
    public void setReleaseLock(boolean locked){if(locked)throw new AssertionError();unlocks++;}
    public void release(){releases++;}
}
