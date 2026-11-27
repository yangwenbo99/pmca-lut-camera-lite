package org.paulyang.capturetest;

import android.content.Context;
import android.hardware.Camera;
import android.os.SystemClock;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

/** NEX-5R single RAW -> Sony develop -> full LUT -> one Sony JPEG store. */
final class LutCapture {
    static final String NAME="Ilford Delta 400";
    private static final String LUT="9ccfbd2b30600dd2aaa8d8866c63c1ccfe29317de545b37dcbf32e14c4389bc0";
    private static final String MAP="eb71c58665c1441e9d1dac024711bc86ce56705cf300e367e222a4dc5b59ce6b";
    interface Host {
        void event(String name,String detail);
        void stage(String name);
        void raw(Object raw);
    }
    private final Context context;
    private final Object cameraEx;
    private final Camera camera;
    private final Host host;
    private final Map<String,String> original=new LinkedHashMap<String,String>();
    private Object sequence,rawListener;
    private Class<?> sequenceType,rawType,imageType;
    private long lut;
    LutCapture(Context context,Object cameraEx,Camera camera,Host host){this.context=context;this.cameraEx=cameraEx;this.camera=camera;this.host=host;}
    private static Object call(Object owner,String method)throws Exception{return owner.getClass().getMethod(method).invoke(owner);}
    private void event(String name,String detail){host.event(name,detail);}
    void prepare()throws Exception{
        host.stage("LUT assets / native engine");
        Class<?> props=Class.forName("com.sony.scalar.sysutil.ScalarProperties");
        Method get=props.getMethod("getString",String.class);
        String memory=(String)get.invoke(null,"device.memory"),pixels=(String)get.invoke(null,"mem.rawimage.size.in.mega.pixel");
        if(!"unknown".equals(memory)||!"16".equals(pixels))throw new IOException("LUT test map requires unknown/16MP; got "+memory+"/"+pixels);
        File map=new File(context.getApplicationInfo().nativeLibraryDir,"libCaptureMap.so");
        verify(map,MAP);
        File cube=extract("ILDEL400.CUB",LUT);
        event("device_memory_api",LutNative.devicePreflight());
        lut=LutNative.prepareDeviceLutBudget(cube.getPath(),"","",1,8);
        if(lut==0)throw new IOException("LUT preparation returned no handle");
        event("lut_prepared","name="+NAME+" sha256="+LUT+" "+LutNative.deviceLutLoadInfo(lut));
        host.stage("LUT capture settings");
        Camera.Parameters before=camera.getParameters();
        Map<String,String> target=new LinkedHashMap<String,String>();
        target.put("drive-mode","single");target.put("storage-fmt","jpeg");
        for(String key:new String[]{"hdr-mode","auto-hdr-mode"})
            if(before.get(key)!=null&&!"off".equals(before.get(key)))target.put(key,"off");
        for(String key:new String[]{"smart-zoom","super-resolution-zoom","precision-zoom"})
            if(before.get(key)!=null)target.put(key,"false");
        Map<String,String> changes=new LinkedHashMap<String,String>();
        for(Map.Entry<String,String> entry:target.entrySet()){
            String old=before.get(entry.getKey());
            if(old==null)throw new IOException("Missing setting "+entry.getKey());
            if(!old.equals(entry.getValue())){original.put(entry.getKey(),old);changes.put(entry.getKey(),entry.getValue());}
        }
        write(changes);
        event("lut_settings","changed="+changes+" restore="+original);
        host.stage("RAW sequence registration");
        sequenceType=Class.forName("com.sony.scalar.hardware.CameraSequence");
        rawType=Class.forName("com.sony.scalar.hardware.CameraSequence$RawData");
        imageType=Class.forName("com.sony.scalar.graphics.OptimizedImage");
        sequence=sequenceType.getMethod("open",cameraEx.getClass()).invoke(null,cameraEx);
        Class<?> cb=Class.forName("com.sony.scalar.hardware.CameraSequence$ShutterSequenceCallback");
        rawListener=Proxy.newProxyInstance(cb.getClassLoader(),new Class<?>[]{cb},new InvocationHandler(){
            public Object invoke(Object proxy,Method method,Object[] args){
                if(method.getDeclaringClass()==Object.class){
                    if("hashCode".equals(method.getName()))return System.identityHashCode(proxy);
                    if("equals".equals(method.getName()))return proxy==args[0];return "CaptureTestRaw";
                }
                if("onShutterSequence".equals(method.getName()))host.raw(args[0]);return null;
            }
        });
        Class<?> optionsType=Class.forName("com.sony.scalar.hardware.CameraSequence$Options");
        // Sony CaptureImagingAdapterImpl starts with default registration and unlock.
        sequenceType.getMethod("setShutterSequenceCallback",cb,optionsType).invoke(sequence,rawListener,null);
        sequenceType.getMethod("setReleaseLock",boolean.class).invoke(sequence,false);
        Object options=optionsType.newInstance();
        optionsType.getMethod("setOption",String.class,String.class).invoke(options,"MEMORY_MAP_FILE","/android"+map.getCanonicalPath());
        optionsType.getMethod("setOption",String.class,int.class).invoke(options,"EXPOSURE_COUNT",1);
        optionsType.getMethod("setOption",String.class,int.class).invoke(options,"RECORD_COUNT",1);
        optionsType.getMethod("setOption",String.class,boolean.class).invoke(options,"AUTO_RELEASE_LOCK_ENABLED",false);
        optionsType.getMethod("setOption",String.class,boolean.class).invoke(options,"INTERIM_PRE_REVIEW_ENABLED",true);
        event("raw_register","map="+map+" sha256="+MAP+" exposure=1 record=1 auto_release_lock=false interim_preview=true");
        sequenceType.getMethod("setShutterSequenceCallback",cb,optionsType).invoke(sequence,rawListener,options);
        sequenceType.getMethod("setReleaseLock",boolean.class).invoke(sequence,false);
        event("raw_registered","trigger=burstableTakePicture");
    }
    private void write(Map<String,String> values)throws Exception{
        if(values.isEmpty())return;
        Camera.Parameters patch=(Camera.Parameters)call(cameraEx,"createEmptyParameters");
        patch.set("isEmptyParameters","1");
        for(Map.Entry<String,String> entry:values.entrySet())patch.set(entry.getKey(),entry.getValue());
        camera.setParameters(patch);
        Camera.Parameters actual=camera.getParameters();
        for(Map.Entry<String,String> entry:values.entrySet())if(!entry.getValue().equals(actual.get(entry.getKey())))
            throw new IOException("Readback mismatch "+entry.getKey()+"="+actual.get(entry.getKey()));
    }
    /** Returns only after the unique store call (or its fallback) has returned. */
    String process(Object raw)throws Exception{
        Object filter=null,image=null;boolean rawTransferred=false,imageTransferred=false,storeStarted=false;
        long begin=SystemClock.elapsedRealtime();
        try{
            host.stage("develop RAW");filter=Class.forName("com.sony.scalar.hardware.CameraSequence$DefaultDevelopFilter").newInstance();
            if(!((Boolean)call(filter,"isSupported")))throw new IOException("Default develop unsupported");
            filter.getClass().getMethod("setSource",rawType,boolean.class).invoke(filter,raw,false);
            if(!((Boolean)call(filter,"execute")))throw new IOException("Develop returned false");
            image=call(filter,"getOutput");if(image==null)throw new IOException("No developed image");
            call(filter,"release");filter=null;
            if(((Integer)call(image,"getImageFormat")).intValue()!=0)throw new IOException("Expected UYVY output");
            event("developed","ms="+(SystemClock.elapsedRealtime()-begin)+" "+LutNative.deviceInfo(image));
            host.stage("apply "+NAME);long grade=SystemClock.elapsedRealtime();
            event("lut_begin","full_grid=true no_jpeg_decode=true");
            String stats=LutNative.deviceLutCached(image,lut);
            event("lut_done","ms="+(SystemClock.elapsedRealtime()-grade)+" "+stats);
            host.stage("save LUT JPEG");storeStarted=true;imageTransferred=true;
            store(image,imageType,"graded");
            return "LUT applied; Sony save returned. Check playback.";
        }catch(Exception failure){
            event("processing_error",failure.toString());
            release(filter);filter=null;
            // Fulfil the declared record if processing fails before the first store.
            // Never repeat a store whose native outcome is unknown.
            if(!storeStarted){
                host.stage("save processing-error fallback");
                if(image!=null){imageTransferred=true;store(image,imageType,"processing_error_fallback");}
                else{rawTransferred=true;store(raw,rawType,"develop_error_fallback");}
            }
            throw failure;
        }finally{
            release(filter);if(!imageTransferred)release(image);if(!rawTransferred)release(raw);
        }
    }
    private void store(Object image,Class<?> type,String role)throws Exception{
        long start=SystemClock.elapsedRealtime();event("store_begin","role="+role+" release_source=true");
        sequenceType.getMethod("storeImage",type,boolean.class).invoke(sequence,image,true);
        event("store_return","role="+role+" ms="+(SystemClock.elapsedRealtime()-start)+" file_not_independently_verified=true");
    }
    void release(Object object){if(object!=null)try{call(object,"release");}catch(Exception e){event("buffer_release_error",e.toString());}}
    void close(){
        if(sequence!=null){
            try{sequenceType.getMethod("setReleaseLock",boolean.class).invoke(sequence,false);}catch(Exception e){event("unlock_error",e.toString());}
            release(sequence);sequence=null;rawListener=null;
        }
        try{write(original);if(!original.isEmpty())event("settings_restored",original.toString());}
        catch(Exception e){event("settings_restore_error",e.toString());}original.clear();
        if(lut!=0){LutNative.releaseDeviceLut(lut);lut=0;}
    }
    private File extract(String name,String sha)throws Exception{
        File file=new File(context.getCacheDir(),name);
        if(file.isFile())try{verify(file,sha);return file;}catch(IOException changed){}
        InputStream in=context.getAssets().open(name);
        try{FileOutputStream out=new FileOutputStream(file);try{
            byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
        }finally{out.close();}}finally{in.close();}
        verify(file,sha);return file;
    }
    private static void verify(File file,String expected)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");FileInputStream in=new FileInputStream(file);
        try{byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)digest.update(buffer,0,n);}finally{in.close();}
        StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(java.util.Locale.US,"%02x",b&255));
        if(!expected.equals(hex.toString()))throw new IOException("Asset hash mismatch: "+file.getName());
    }
}
