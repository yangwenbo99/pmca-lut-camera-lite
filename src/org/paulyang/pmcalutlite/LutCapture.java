package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.Camera;
import android.os.SystemClock;
import android.os.Environment;
import java.io.*;
import java.lang.reflect.*;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

/** Adapted from Capture Test 0.4: one exposure, full LUT, one Sony JPEG store. */
final class LutCapture {
    static final String NAME="Ilford Delta 400";
    private static final String LUT="9ccfbd2b30600dd2aaa8d8866c63c1ccfe29317de545b37dcbf32e14c4389bc0";
    interface Host {
        void event(String name,String detail);
        void stage(String name,String detail);
        void raw(Object raw,int shot);
    }
    private final Context context;
    private Object cameraEx;
    private Camera camera;
    private boolean partialParameters;
    private final Host host;
    private final Map<String,String> original=new LinkedHashMap<String,String>();
    private Object sequence,rawListener,mappedOptions;
    private Class<?> sequenceType,rawType,imageType;
    private long lut;
    private CaptureMemoryMap.Selection map;
    private CaptureStoreEvents storeEvents;
    private final StoreReceipt receipt=new StoreReceipt(Environment.getExternalStorageDirectory());
    private volatile String saveResult="No store attempted";
    LutCapture(Context context,Host host){this.context=context;this.host=host;}
    private static Object call(Object owner,String method)throws Exception{return owner.getClass().getMethod(method).invoke(owner);}
    private void event(String name,String detail){host.event(name,detail);}
    void prepare()throws Exception{
        host.stage("Selecting memory map","Reading camera platform and pixel count");
        map=selectMap();
        host.stage("Preparing LUT",NAME);
        synchronized(LutCacheFiles.LOCK){
            File cube=extract("ILDEL400.CUB",LUT);
            File binary=new File(LutCacheFiles.directory(),"ILDEL400.BIN");
            event("lut_binary_cache","path="+binary+" source_sha256="+LUT);
            lut=LutNative.prepareDeviceLutBudget(cube.getPath(),binary.getPath(),LUT,1,8);
        }
        if(lut==0)throw new IOException("No LUT handle");
        event("lut_prepared",LutNative.deviceLutLoadInfo(lut));
    }
    void preflight(){
        event("device_memory_api",LutNative.devicePreflight());
    }
    void configure(Object cameraEx,Camera camera,boolean legacy)throws Exception{
        this.cameraEx=cameraEx;this.camera=camera;partialParameters=legacy;
        prepareSettings();
        try{
            storeEvents=new CaptureStoreEvents(cameraEx,new CaptureStoreEvents.Sink(){
                public void named(int id,String directory,String name){event("store_receipt","id="+id+" dir="+directory+" file="+name);receipt.named(directory,name);}
                public void failed(Throwable error){receipt.uncertain();event("store_receipt_error",error.toString());}
            });
            receipt.supported(storeEvents.hasNamedReceipt());
        }catch(Exception e){event("store_receipt_unavailable",CameraSession.cause(e).toString());}
    }
    private CaptureMemoryMap.Selection selectMap()throws Exception{
        Class<?> props=Class.forName("com.sony.scalar.sysutil.ScalarProperties");
        Method get=props.getMethod("getString",String.class);
        String memory=(String)get.invoke(null,"device.memory"),pixels=(String)get.invoke(null,"mem.rawimage.size.in.mega.pixel");
        event("map_properties","memory="+memory+" pixels="+pixels);
        InputStream catalog=context.getAssets().open("CAPMAP.TXT");
        CaptureMemoryMap.Selection selected;
        try{selected=CaptureMemoryMap.select(CaptureMemoryMap.read(catalog),memory,pixels,new File("/system/etc/memmap"),new CaptureMemoryMap.Bundled(){
            public File extract(String asset)throws IOException{
                File installed=new File(context.getApplicationInfo().nativeLibraryDir,"lib"+asset.substring(0,asset.length()-4)+".so");
                // Resolve Android's library-directory aliases before adding the AV
                // service's /android prefix, as in Capture Test and Lite 0.1.0.
                File resolved=installed.getCanonicalFile();
                event("map_path_resolved","installed="+installed+" canonical="+resolved);
                return resolved;
            }
        });}finally{catalog.close();}
        event("map_selected","memory="+memory+" pixels="+pixels+" revision="+selected.entry.revision+" firmware="+selected.firmware+
            " path="+selected.avPath()+" sha256="+selected.entry.sha256);
        return selected;
    }
    private void prepareSettings()throws Exception{
        host.stage("Preparing capture","Single JPEG; inherited size and quality");
        event("settings_read_begin","");
        Camera.Parameters before=camera.getParameters();
        event("settings_read_done","");
        logParameters("parameters_before",before);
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
        event("settings_write_begin","changes="+changes);
        write(changes);event("lut_settings","changed="+changes+" restore="+original);
    }
    private void logParameters(String name,Camera.Parameters parameters){
        StringBuilder values=new StringBuilder();
        for(String key:new String[]{"scene-mode","drive-mode","storage-fmt","picture-size","jpeg-quality",
            "hdr-mode","auto-hdr-mode","picture-effect","smart-zoom","super-resolution-zoom","precision-zoom",
            "focus-mode","af-mode","focus-area-type","focus-area-type-values","flash-mode","shutter-speed-nume","shutter-speed-deno","silent-shutter","apsc-mode"})
            values.append(key).append('=').append(parameters.get(key)).append(' ');
        event(name,values.toString());
    }
    /** Legacy default options follow Capture Test; newer APIs retain explicit defaults. */
    void register(boolean automaticPreview)throws Exception{
        logParameters("raw_preconditions",camera.getParameters());
        host.stage("Opening RAW sequence","Live view started");
        sequenceType=Class.forName("com.sony.scalar.hardware.CameraSequence");
        rawType=Class.forName("com.sony.scalar.hardware.CameraSequence$RawData");
        imageType=Class.forName("com.sony.scalar.graphics.OptimizedImage");
        event("sequence_open_begin","");
        sequence=sequenceType.getMethod("open",cameraEx.getClass()).invoke(null,cameraEx);
        event("sequence_open_done","");
        Class<?> cb=Class.forName("com.sony.scalar.hardware.CameraSequence$ShutterSequenceCallback");
        rawListener=rawListener(1);
        Class<?> optionsType=Class.forName("com.sony.scalar.hardware.CameraSequence$Options");
        Object defaults=null;
        if(!automaticPreview){
            defaults=optionsType.newInstance();
            optionsType.getMethod("setOption",String.class,boolean.class).invoke(defaults,"AUTO_RELEASE_LOCK_ENABLED",true);
        }
        host.stage("Registering RAW defaults","First callback registration");
        event("default_register_begin",(automaticPreview?"options=null":"auto_release_lock=true")+" memory_map=none");
        sequenceType.getMethod("setShutterSequenceCallback",cb,optionsType).invoke(sequence,rawListener,defaults);
        event("default_register_done","");
        host.stage("Unlocking RAW defaults","Initial release lock");
        event("default_unlock_begin","");
        sequenceType.getMethod("setReleaseLock",boolean.class).invoke(sequence,false);
        event("default_unlock_done","");
        Object options=optionsType.newInstance();
        optionsType.getMethod("setOption",String.class,String.class).invoke(options,"MEMORY_MAP_FILE",map.avPath());
        optionsType.getMethod("setOption",String.class,int.class).invoke(options,"EXPOSURE_COUNT",1);
        optionsType.getMethod("setOption",String.class,int.class).invoke(options,"RECORD_COUNT",1);
        optionsType.getMethod("setOption",String.class,boolean.class).invoke(options,"AUTO_RELEASE_LOCK_ENABLED",false);
        optionsType.getMethod("setOption",String.class,boolean.class).invoke(options,"INTERIM_PRE_REVIEW_ENABLED",true);
        host.stage("Registering RAW map","Single exposure / single JPEG");
        event("map_register_begin","path="+map.avPath());
        sequenceType.getMethod("setShutterSequenceCallback",cb,optionsType).invoke(sequence,rawListener,options);
        event("map_register_done","");
        mappedOptions=options;
        host.stage("Unlocking RAW capture","Configured release lock");
        event("configured_unlock_begin","");
        sequenceType.getMethod("setReleaseLock",boolean.class).invoke(sequence,false);
        event("configured_unlock_done","");
        event("raw_registered","map_sha256="+map.entry.sha256+" exposure=1 record=1 auto_release_lock=false interim_preview=true");
    }
    private Object rawListener(final int shot)throws Exception{
        Class<?> cb=Class.forName("com.sony.scalar.hardware.CameraSequence$ShutterSequenceCallback");
        return Proxy.newProxyInstance(cb.getClassLoader(),new Class<?>[]{cb},new InvocationHandler(){
            public Object invoke(Object proxy,Method method,Object[] args){
                if(method.getDeclaringClass()==Object.class)return CameraSession.objectMethod(proxy,method,args);
                if("onShutterSequence".equals(method.getName()))host.raw(args[0],shot);return null;
            }
        });
    }
    /** Camera worker, only after a successful store/owned-buffer cleanup and preview recovery. */
    void rearm(int nextShot)throws Exception{
        Object next=rawListener(nextShot);
        sequenceType.getMethod("setShutterSequenceCallback",Class.forName("com.sony.scalar.hardware.CameraSequence$ShutterSequenceCallback"),
            Class.forName("com.sony.scalar.hardware.CameraSequence$Options")).invoke(sequence,next,mappedOptions);
        rawListener=next;
        sequenceType.getMethod("setReleaseLock",boolean.class).invoke(sequence,false);
        event("raw_rearmed","shot="+nextShot+" lut_cache_retained=true");
    }
    private void write(Map<String,String> values)throws Exception{
        if(values.isEmpty())return;
        Camera.Parameters patch;
        if(partialParameters){patch=(Camera.Parameters)call(cameraEx,"createEmptyParameters");patch.set("isEmptyParameters","1");}
        else patch=camera.getParameters(); // Original GPL CameraExposureDriver.write contract.
        for(Map.Entry<String,String> entry:values.entrySet())patch.set(entry.getKey(),entry.getValue());
        event("parameters_write","mode="+(partialParameters?"partial":"full")+" changed="+values);
        camera.setParameters(patch);Camera.Parameters actual=camera.getParameters();
        for(Map.Entry<String,String> entry:values.entrySet())if(!entry.getValue().equals(actual.get(entry.getKey())))
            throw new IOException("Readback mismatch "+entry.getKey()+"="+actual.get(entry.getKey()));
    }
    /** Processing worker only. Returned bitmap transfers to the caller; native image goes to Sony. */
    private volatile boolean recoverable;
    boolean recoverable(){return recoverable;}
    String saveResult(){return saveResult;}
    Bitmap process(Object raw)throws Exception{
        recoverable=false;
        Object filter=null,image=null;Bitmap preview=null;
        boolean rawTransferred=false,imageTransferred=false,storeStarted=false;
        long begin=SystemClock.elapsedRealtime();
        try{
            host.stage("Developing","RAW to full-size image");
            filter=Class.forName("com.sony.scalar.hardware.CameraSequence$DefaultDevelopFilter").newInstance();
            if(!((Boolean)call(filter,"isSupported")))throw new IOException("Default develop unsupported");
            filter.getClass().getMethod("setSource",rawType,boolean.class).invoke(filter,raw,false);
            if(!((Boolean)call(filter,"execute")))throw new IOException("Develop returned false");
            image=call(filter,"getOutput");if(image==null)throw new IOException("No developed image");
            call(filter,"release");filter=null;
            if(((Integer)call(image,"getImageFormat")).intValue()!=0)throw new IOException("Expected UYVY output");
            int w=(Integer)call(image,"getWidth"),h=(Integer)call(image,"getHeight");
            if(w<=0||h<=0)throw new IOException("Invalid developed dimensions");
            event("developed","ms="+(SystemClock.elapsedRealtime()-begin)+" "+LutNative.deviceInfo(image));
            float scale=Math.min(300f/w,200f/h);
            int reviewWidth=Math.max(1,Math.round(w*scale)),reviewHeight=Math.max(1,Math.round(h*scale));
            int[] colours=null;
            try{colours=new int[reviewWidth*reviewHeight];}
            catch(OutOfMemoryError noPreview){event("review_unavailable","thumbnail allocation; capture continues");}
            host.stage("Applying LUT",NAME+" / full grid");long grade=SystemClock.elapsedRealtime();
            String stats=colours==null?LutNative.deviceLutCached(image,lut):LutNative.deviceLutArgb(image,lut,colours,reviewWidth,reviewHeight);
            event("lut_done","ms="+(SystemClock.elapsedRealtime()-grade)+" "+stats);
            host.stage("Saving","One graded JPEG");storeStarted=true;imageTransferred=true;
            store(image,imageType,"graded");
            if(colours!=null){
                try{
                    preview=Bitmap.createBitmap(colours,reviewWidth,reviewHeight,Bitmap.Config.ARGB_8888);
                }catch(RuntimeException|OutOfMemoryError unavailable){event("review_unavailable","bitmap creation after save: "+unavailable);}
            }
            Bitmap result=preview;preview=null;return result;
        }catch(Exception failure){
            event("processing_error",failure.toString());release(filter);filter=null;
            if(!storeStarted){
                host.stage("Saving fallback","Processing failed; see log");
                if(image!=null){imageTransferred=true;store(image,imageType,"processing_error_fallback");}
                else{rawTransferred=true;store(raw,rawType,"develop_error_fallback");}
                recoverable=true;
            }
            throw failure;
        }finally{
            if(preview!=null)preview.recycle();
            release(filter);if(!imageTransferred)release(image);if(!rawTransferred)release(raw);
        }
    }
    private void store(Object image,Class<?> type,String role)throws Exception{
        long start=SystemClock.elapsedRealtime();event("store_begin","role="+role+" release_source=true");
        receipt.begin();saveResult="Store outcome uncertain; inspect native playback";
        try{sequenceType.getMethod("storeImage",type,boolean.class).invoke(sequence,image,true);}
        catch(Exception e){receipt.uncertain();throw e;}
        event("store_return","role="+role+" ms="+(SystemClock.elapsedRealtime()-start)+" file_not_independently_verified=true");
        try{saveResult=receipt.confirm(2000);}catch(Exception e){saveResult="Store returned; file check unavailable: "+e.getMessage();}
        event("store_confirmation","role="+role+" "+saveResult);
    }
    static void release(Object object){if(object!=null)try{call(object,"release");}catch(Exception e){android.util.Log.e("LutLite","buffer_release",e);}}
    void close(){
        if(storeEvents!=null)try{storeEvents.close();}catch(Exception e){event("store_listener_close_error",e.toString());}
        if(sequence!=null){
            try{sequenceType.getMethod("setReleaseLock",boolean.class).invoke(sequence,false);}catch(Exception e){event("unlock_error",e.toString());}
            release(sequence);sequence=null;rawListener=null;mappedOptions=null;
        }
        try{write(original);if(!original.isEmpty())event("settings_restored",original.toString());}
        catch(Exception e){event("settings_restore_error",e.toString());}original.clear();
        if(lut!=0){LutNative.releaseDeviceLut(lut);lut=0;}
    }
    private File extract(String name,String sha)throws Exception{
        // Remove only M1's own obsolete private-cache copy, including a partial write.
        File old=new File(context.getCacheDir(),name);
        if(old.isFile())event("old_lut_cache_removed","path="+old+" deleted="+old.delete());
        File directory=LutCacheFiles.directory(),file=new File(directory,name);
        event("lut_cache","path="+file+" free_bytes="+Environment.getExternalStorageDirectory().getUsableSpace());
        try{
            if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create LUT cache directory");
            if(file.isFile())try{verify(file,sha);return file;}catch(IOException changed){}
            try{
                InputStream in=context.getAssets().open(name);
                try{FileOutputStream out=new FileOutputStream(file);try{
                    byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
                }finally{out.close();}}finally{in.close();}
                verify(file,sha);
            }catch(Exception failure){if(file.isFile())file.delete();throw failure;}
            return file;
        }catch(Exception failure){throw new IOException("LUT cache "+file+": "+failure,failure);}
    }
    private static void verify(File file,String expected)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");FileInputStream in=new FileInputStream(file);
        try{byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)digest.update(buffer,0,n);}finally{in.close();}
        StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(java.util.Locale.US,"%02x",b&255));
        if(!expected.equals(hex.toString()))throw new IOException("Asset hash mismatch: "+file.getName());
    }
}
