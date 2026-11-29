package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.hardware.Camera;
import android.os.SystemClock;
import android.os.Environment;
import java.io.*;
import java.lang.reflect.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** One exposure, full LUT, and the selected original-JPEG or RAW companion. */
final class LutCapture {
    static final String NAME=LutFiles.DEFAULT_TITLE;
    private String lutName=NAME,lutId=LutFiles.DEFAULT_ID;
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
    private String loadedDigest,lutDigest;
    private StylePreview stylePreview;
    private String calibrationDigest;
    private byte[] calibrationBytes=new byte[0];
    String cameraIdentity="Unknown camera";
    private CameraCacheInfo cameraInfo;
    private boolean cameraInfoPending;
    private boolean cameraInfoMissing;
    private String capabilityContext="";
    private String calibrationError="Calibration not loaded",calibrationSource="A7 II default";
    private NativePreviewProfile matrixPreview;
    private String styleSignature;
    private PreviewFit cachedPreview;
    StylePreview stylePreview(){return stylePreview;}
    private CaptureMemoryMap.Selection map;
    private CaptureStoreEvents storeEvents;
    private final StoreReceipt receipt=new StoreReceipt(Environment.getExternalStorageDirectory());
    private volatile String saveResult="No store attempted";
    private boolean saveOriginal,saveRaw;
    private boolean shotOriginal,shotRaw;
    private boolean calibration,shotCalibration;
    private Object uncertainImage;
    LutCapture(Context context,Host host){this.context=context;this.host=host;}
    private static Object call(Object owner,String method)throws Exception{return owner.getClass().getMethod(method).invoke(owner);}
    private void event(String name,String detail){host.event(name,detail);}
    void prepare()throws Exception{
        File custom=new File(Environment.getExternalStorageDirectory(),StylePreview.PATH);
        try{
            InputStream input=custom.exists()?new FileInputStream(custom):context.getAssets().open("A7II.CAL");
            byte[] bytes;try{bytes=CameraCacheInfo.bytes(input,512*1024);}finally{input.close();}
            stylePreview=new StylePreview(new ByteArrayInputStream(bytes));calibrationBytes=bytes;calibrationDigest=PreviewCache.hash(bytes);
            calibrationSource=custom.exists()?"Custom calibration":"A7 II default";
            if(stylePreview.review.startsWith("candidate"))calibrationSource+=" / "+stylePreview.styles.size()+"-style test";
            event("preview_calibration",calibrationSource+" camera="+stylePreview.camera+" review="+stylePreview.review+" sha256="+stylePreview.digest);
        }catch(Exception e){calibrationError="Calibration unavailable: "+e.getMessage();event("preview_calibration_error",calibrationError);}
        loadCameraInfo();
        boolean[] outputs={false,false};
        try{outputs=AppConfig.outputs(new File(Environment.getExternalStorageDirectory(),AppConfig.PATH));}
        catch(IOException e){event("output_config_error",e.toString());}
        setOutputs(outputs[0],outputs[1]);
        host.stage("Selecting memory map","Reading camera platform and pixel count");
        map=selectMap();
        host.stage("Preparing LUT",NAME);
        LutFiles.Entry selected=LutFiles.bundled();
        try{
            String id=AppConfig.lut(new File(Environment.getExternalStorageDirectory(),AppConfig.PATH));
            if(!LutFiles.DEFAULT_ID.equals(id))selected=LutFiles.metadata(LutFiles.source(userDirectory(),id));
            selectLut(selected,false);
        }catch(Exception e){
            event("lut_selection_fallback",e.toString());host.stage("Preparing LUT","Saved LUT unavailable; using "+NAME);
            selectLut(LutFiles.bundled(),false);
        }
    }
    static File userDirectory(){return new File(Environment.getExternalStorageDirectory(),LutFiles.DIRECTORY);}
    String lutName(){return lutName;}
    String lutId(){return lutId;}
    /** Camera worker; a preference change cannot alter an in-flight shot. */
    void setOutputs(boolean original,boolean raw)throws Exception{
        if(original&&raw)throw new IllegalArgumentException("Choose one extra output format");
        if(raw){
            Class<?> type=Class.forName("com.sony.scalar.hardware.CameraSequence$DefaultDevelopFilter");
            type.getMethod("setRawFileStoreEnabled",boolean.class);type.getMethod("isRawFileStoreEnabled");
        }
        saveOriginal=original;saveRaw=raw;
    }
    void calibration(boolean enabled){calibration=enabled;}
    File savedFile(){return receipt.confirmed();}
    void armOutputs()throws Exception{
        boolean original=!calibration&&saveOriginal,raw=!calibration&&saveRaw;
        if(shotOriginal!=original){
            mappedOptions.getClass().getMethod("setOption",String.class,int.class).invoke(mappedOptions,"RECORD_COUNT",original?2:1);
            sequenceType.getMethod("setShutterSequenceCallback",Class.forName("com.sony.scalar.hardware.CameraSequence$ShutterSequenceCallback"),
                Class.forName("com.sony.scalar.hardware.CameraSequence$Options")).invoke(sequence,rawListener,mappedOptions);
            sequenceType.getMethod("setReleaseLock",boolean.class).invoke(sequence,false);
        }
        shotOriginal=original;shotRaw=raw;shotCalibration=calibration;
        event("shot_outputs","original_jpeg="+shotOriginal+" raw="+shotRaw+" records="+(shotOriginal?2:1));
    }
    private long loadLut(LutFiles.Entry entry)throws Exception{
        if(entry.error.length()>0)throw new IOException(entry.error);
        synchronized(LutCacheFiles.LOCK){
            File cube=LutFiles.DEFAULT_ID.equals(entry.id)?extract(LutFiles.DEFAULT_FILE):LutFiles.source(userDirectory(),entry.id);
            String digest=LutFiles.digest(cube);File directory=LutCacheFiles.directory();
            if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create "+directory);
            File binary=LutFiles.binary(directory,digest);
            event("lut_binary_cache","path="+binary+" source_sha256="+digest);
            long handle=LutNative.prepareDeviceLutBudget(cube.getPath(),binary.getPath(),digest,1,8);
            if(handle==0)throw new IOException("No LUT handle");
            try{
                if(!digest.equals(LutFiles.digest(cube)))throw new IOException("LUT changed while loading; rescan and retry");
                loadedDigest=digest;event("lut_prepared",entry.name+" "+LutNative.deviceLutLoadInfo(handle));return handle;
            }catch(Exception e){LutNative.releaseDeviceLut(handle);throw e;}
        }
    }
    String selectLut(LutFiles.Entry entry,boolean persist)throws Exception{
        long next=loadLut(entry),old=lut;lut=next;lutName=entry.label();lutId=entry.id;
        lutDigest=loadedDigest;matrixPreview=null;cachedPreview=null;styleSignature=null;
        if(old!=0)LutNative.releaseDeviceLut(old);
        if(persist)try{AppConfig.saveLut(new File(Environment.getExternalStorageDirectory(),AppConfig.PATH),entry.id);}
        catch(IOException e){event("lut_config_error",e.toString());return "Active: "+lutName+"; SD preference save failed. Select again to retry.";}
        return "Active: "+lutName;
    }
    String generateLut(LutFiles.Entry entry)throws Exception{
        long handle=loadLut(entry);
        try{
            String info=LutNative.deviceLutLoadInfo(handle);
            if(info.indexOf("write_failed")>=0)throw new IOException("Loaded, but binary cache could not be saved");
            return entry.name+": "+(info.indexOf("\"hit\"")>=0?"cache reused":"cache generated");
        }finally{LutNative.releaseDeviceLut(handle);}
    }
    interface CacheProgress {boolean next(int index,int total,String filename);}
    void loadCameraInfo(){
        File file=new File(Environment.getExternalStorageDirectory(),CameraCacheInfo.PATH);
        cameraInfoMissing=!file.exists();
        try{if(!cameraInfoMissing)cameraInfo=CameraCacheInfo.read(file);}
        catch(IOException e){cameraInfo=null;event("camera_info_invalid",e.toString());}
    }
    boolean needsCameraInfo(){return cameraInfoMissing;}
    Map<String,Map<String,String>> savedCapabilities(String context){
        if(cameraInfo==null||!cameraInfo.reusable(cameraIdentity,calibrationDigest,context,stylePreview))return null;
        Map<String,Map<String,String>> copy=new LinkedHashMap<String,Map<String,String>>();
        for(Map.Entry<String,Map<String,String>> entry:cameraInfo.capabilities.entrySet())copy.put(entry.getKey(),new LinkedHashMap<String,String>(entry.getValue()));
        return copy;
    }
    /** Camera-worker snapshot only; publication belongs on the processing worker. */
    void rememberCapabilities(String context,Map<String,Map<String,String>> capabilities,boolean matrixSupported){
        capabilityContext=context;cameraInfo=new CameraCacheInfo(cameraIdentity,context,calibrationBytes,capabilities,matrixSupported);cameraInfoPending=true;
    }
    String saveCameraInfo(){
        if(!cameraInfoPending)return "";
        try{cameraInfo.write(new File(Environment.getExternalStorageDirectory(),CameraCacheInfo.PATH));cameraInfoPending=false;cameraInfoMissing=false;event("camera_info_saved",CameraCacheInfo.PATH);return "";}
        catch(IOException e){event("camera_info_write_error",e.toString());return "Camera info not saved: "+e.getMessage();}
    }
    String exportCameraInfo(Map<String,Map<String,String>> capabilities,boolean matrixSupported)throws IOException{
        File file=new File(Environment.getExternalStorageDirectory(),CameraCacheInfo.PATH);
        rememberCapabilities(capabilityContext,capabilities,matrixSupported);
        String error=saveCameraInfo();if(error.length()>0)throw new IOException(error);
        event("camera_info_export","path="+file+" calibration="+calibrationDigest+" styles="+capabilities.size()+" matrix="+matrixSupported);
        return "Exported "+CameraCacheInfo.PATH+" / "+capabilities.size()+" styles / matrix "+(matrixSupported?"yes":"no");
    }
    /** No camera calls here. LUT handle cannot be swapped while this worker owns it. */
    PreviewFit fitPreview(Map<String,String> baseline,Map<String,Map<String,String>> capabilities,boolean matrixSupported,int mode){
        String infoError=saveCameraInfo();
        String signature=PreviewCache.capabilities(capabilities)+matrixSupported+":"+mode;
        if(signature.equals(styleSignature)&&cachedPreview!=null){if(infoError.length()>0)cachedPreview.cacheError=infoError;return cachedPreview;}
        PreviewFit result=fitPreview(lut,lutDigest,capabilities,mode!=2,matrixSupported&&mode!=1);
        if(infoError.length()>0)result.cacheError=infoError;
        styleSignature=signature;cachedPreview=result;return result;
    }
    private byte[] readPreview(String kind,String key){
        try{
            byte[] data=PreviewCache.read(LutCacheFiles.directory(),kind,key);
            event("preview_cache",kind+" "+(data==null?"miss":"hit")+" key="+key);return data;
        }catch(IOException e){event("preview_cache_invalid",kind+" "+e);return null;}
    }
    private void savePreview(String kind,String key,byte[] data,PreviewFit result){
        try{PreviewCache.write(LutCacheFiles.directory(),kind,key,data);event("preview_cache_saved",kind+" key="+key);}
        catch(IOException e){result.cacheError="SD preview cache not saved: "+e.getMessage();event("preview_cache_write_error",result.cacheError);}
    }
    private PreviewFit fitPreview(long handle,String digest,Map<String,Map<String,String>> capabilities,boolean styles,boolean matrix){
        synchronized(LutCacheFiles.LOCK){
        PreviewFit result=new PreviewFit();result.source=calibrationSource;
        if(styles&&stylePreview==null)result.styleError=calibrationError;
        else if(styles)try{
            String key=PreviewCache.styleKey(digest,calibrationDigest,capabilities);byte[] saved=readPreview("STYLES",key);
            if(saved!=null)try{result.styles.addAll(PreviewCache.styles(saved,stylePreview));}
            catch(IOException e){event("preview_cache_invalid","STYLES "+e);}
            if(result.styles.isEmpty()){
                int[] target=stylePreview.baselineColours(PreviewCache.baseline());LutNative.applyLutArgb(handle,target);
                for(Map<String,String> p:capabilities.values())result.styles.addAll(stylePreview.fit(target,p));
                java.util.Collections.sort(result.styles,new java.util.Comparator<StylePreview.Fit>(){
                    public int compare(StylePreview.Fit a,StylePreview.Fit b){return Double.compare(a.mae,b.mae);}
                });
                if(!result.styles.isEmpty())savePreview("STYLES",key,PreviewCache.styles(result.styles),result);
            }
            for(StylePreview.Fit fit:result.styles)event("preview_style_fit",fit.style+" "+java.util.Arrays.toString(fit.values)+" "+PreviewFit.error(fit.mae,fit.p95));
        }catch(Exception e){result.styleError=e.getMessage();}
        if(matrix)try{
            if(handle==lut)result.matrix=matrixPreview;
            if(result.matrix==null){
                String key=PreviewCache.matrixKey(digest);byte[] saved=readPreview("MATRIX",key);
                if(saved!=null)try{
                    result.matrix=NativePreviewProfile.read(new ByteArrayInputStream(saved),digest);
                    if(result.matrix.fitVersion!=1)throw new IOException("Unsupported cached matrix fitter");
                }catch(IOException e){result.matrix=null;event("preview_cache_invalid","MATRIX "+e);}
                if(result.matrix==null){
                    byte[] data=LutNative.fitPreview(handle,digest).getBytes("US-ASCII");
                    result.matrix=NativePreviewProfile.read(new ByteArrayInputStream(data),digest);savePreview("MATRIX",key,data,result);
                }
                if(handle==lut)matrixPreview=result.matrix;
            }
        }catch(Exception e){result.matrixError=e.getMessage();}
        return result;
        }
    }
    String cachePreviews(java.util.List<LutFiles.Entry> entries,Map<String,Map<String,String>> capabilities,boolean matrixSupported,CacheProgress progress){
        String infoError=saveCameraInfo();
        int ok=0,failed=0;String lastError="";boolean stopped=false;
        for(LutFiles.Entry entry:entries){
            if(!progress.next(ok+failed+1,entries.size(),entry.name)){stopped=true;break;}
            long handle=0;
            try{
                handle=loadLut(entry);String digest=loadedDigest;
                PreviewFit fit=fitPreview(handle,digest,capabilities,true,matrixSupported);
                if(fit.styles.isEmpty())throw new IOException(fit.styleError);
                if(matrixSupported&&fit.matrix==null)throw new IOException(fit.matrixError);
                if(fit.cacheError.length()>0)throw new IOException(fit.cacheError);ok++;
            }catch(Exception e){failed++;lastError=entry.name+": "+e.getMessage();event("preview_cache_failed",lastError);}
            finally{if(handle!=0)LutNative.releaseDeviceLut(handle);}
        }
        return (stopped?"Stopped / ":"")+"Preview cached "+ok+" / failed "+failed+(matrixSupported?"":" / matrix unavailable")+(failed>0?" / "+lastError:"")+(infoError.length()>0?" / "+infoError:"");
    }
    String cacheAll(java.util.List<LutFiles.Entry> entries,CacheProgress progress){
        int ok=0,failed=0;String lastError="";boolean stopped=false;
        for(LutFiles.Entry entry:entries){
            if(!progress.next(ok+failed+1,entries.size(),entry.name)){stopped=true;break;}
            try{generateLut(entry);ok++;}
            catch(Exception e){failed++;lastError=entry.name+": "+e.getMessage();event("lut_cache_failed",lastError);}
        }
        return (stopped?"Stopped / ":"")+"Cached "+ok+" / failed "+failed+(failed>0?" / "+lastError:"");
    }
    Bitmap[] previewLut(LutFiles.Entry entry)throws Exception{
        long handle=loadLut(entry);Bitmap original=null,graded=null;
        try{
            InputStream input=context.getAssets().open("SAMPLE.JPG");
            try{original=BitmapFactory.decodeStream(input);}finally{input.close();}
            if(original==null)throw new IOException("Cannot decode preview sample");
            int w=original.getWidth(),h=original.getHeight();
            if(w>640||h>480)throw new IOException("Preview sample exceeds display budget");
            int[] pixels=new int[w*h];original.getPixels(pixels,0,w,0,0,w,h);
            LutNative.applyLutArgb(handle,pixels);
            graded=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
            Bitmap[] result={original,graded};original=graded=null;return result;
        }finally{
            if(original!=null)original.recycle();if(graded!=null)graded.recycle();LutNative.releaseDeviceLut(handle);
        }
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
        optionsType.getMethod("setOption",String.class,int.class).invoke(options,"RECORD_COUNT",saveOriginal?2:1);
        optionsType.getMethod("setOption",String.class,boolean.class).invoke(options,"AUTO_RELEASE_LOCK_ENABLED",false);
        optionsType.getMethod("setOption",String.class,boolean.class).invoke(options,"INTERIM_PRE_REVIEW_ENABLED",true);
        host.stage("Registering RAW map","Single exposure / "+(saveOriginal?"two JPEGs":saveRaw?"JPEG + RAW":"single JPEG"));
        event("map_register_begin","path="+map.avPath());
        sequenceType.getMethod("setShutterSequenceCallback",cb,optionsType).invoke(sequence,rawListener,options);
        event("map_register_done","");
        mappedOptions=options;
        shotOriginal=saveOriginal;shotRaw=saveRaw;
        host.stage("Unlocking RAW capture","Configured release lock");
        event("configured_unlock_begin","");
        sequenceType.getMethod("setReleaseLock",boolean.class).invoke(sequence,false);
        event("configured_unlock_done","");
        event("raw_registered","map_sha256="+map.entry.sha256+" exposure=1 record="+(saveOriginal?2:1)+" auto_release_lock=false interim_preview=true");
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
        recoverable=false;saveResult="No store attempted";
        Object filter=null,image=null;Bitmap preview=null;
        boolean rawTransferred=false,imageTransferred=false,storeStarted=false,originalStored=false;
        String originalResult="";
        long begin=SystemClock.elapsedRealtime();
        try{
            host.stage("Developing","RAW to full-size image");
            filter=Class.forName("com.sony.scalar.hardware.CameraSequence$DefaultDevelopFilter").newInstance();
            if(!((Boolean)call(filter,"isSupported")))throw new IOException("Default develop unsupported");
            // RAW companion follows the original LUT Camera's develop-time path.
            // A separate storeImage(RawData) after development can hang firmware.
            if(shotRaw)rawTransferred=true;
            filter.getClass().getMethod("setSource",rawType,boolean.class).invoke(filter,raw,shotRaw);
            if(shotRaw){
                filter.getClass().getMethod("setRawFileStoreEnabled",boolean.class).invoke(filter,true);
                if(!((Boolean)call(filter,"isRawFileStoreEnabled")))throw new IOException("RAW file store was refused");
            }
            if(!((Boolean)call(filter,"execute")))throw new IOException("Develop returned false");
            image=call(filter,"getOutput");if(image==null)throw new IOException("No developed image");
            call(filter,"release");filter=null;
            if(((Integer)call(image,"getImageFormat")).intValue()!=0)throw new IOException("Expected UYVY output");
            int w=(Integer)call(image,"getWidth"),h=(Integer)call(image,"getHeight");
            if(w<=0||h<=0)throw new IOException("Invalid developed dimensions");
            event("developed","ms="+(SystemClock.elapsedRealtime()-begin)+" "+LutNative.deviceInfo(image));
            if(shotCalibration){
                host.stage("Saving calibration","Ungraded native-developed JPEG");storeStarted=true;imageTransferred=true;
                store(image,imageType,"calibration",true);return null;
            }
            if(shotOriginal){
                host.stage("Saving original","Ungraded JPEG / first of two records");storeStarted=true;
                try{store(image,imageType,"original",false);}
                catch(Exception e){uncertainImage=image;imageTransferred=true;throw e;}
                originalResult=saveResult;originalStored=true;storeStarted=false;
            }
            float scale=Math.min(1f,Math.min(640f/w,480f/h));
            int reviewWidth=Math.max(1,Math.round(w*scale)),reviewHeight=Math.max(1,Math.round(h*scale));
            int[] colours=null;
            try{colours=new int[reviewWidth*reviewHeight];}
            catch(OutOfMemoryError noPreview){event("review_unavailable","thumbnail allocation; capture continues");}
            host.stage("Applying LUT",lutName+" / full grid");long grade=SystemClock.elapsedRealtime();
            String stats=colours==null?LutNative.deviceLutCached(image,lut):LutNative.deviceLutArgb(image,lut,colours,reviewWidth,reviewHeight);
            event("lut_done","ms="+(SystemClock.elapsedRealtime()-grade)+" "+stats);
            host.stage("Saving",shotRaw?"Graded JPEG + RAW":shotOriginal?"Graded JPEG / second record":"One graded JPEG");storeStarted=true;imageTransferred=true;
            store(image,imageType,shotRaw?"graded_with_raw":"graded",true);
            if(originalStored)saveResult="Original: "+originalResult+" / Graded: "+saveResult;
            if(shotRaw)saveResult+=" / RAW companion requested (not independently verified)";
            if(colours!=null){
                try{
                    preview=Bitmap.createBitmap(colours,reviewWidth,reviewHeight,Bitmap.Config.ARGB_8888);
                    event("review_bitmap",reviewWidth+"x"+reviewHeight+" config="+preview.getConfig());
                }catch(RuntimeException|OutOfMemoryError unavailable){event("review_unavailable","bitmap creation after save: "+unavailable);}
            }
            Bitmap result=preview;preview=null;return result;
        }catch(Exception failure){
            event("processing_error",failure.toString());release(filter);filter=null;
            if(!storeStarted&&(!shotOriginal||originalStored)&&(!rawTransferred||image!=null)){
                host.stage("Saving fallback","Processing failed; see log");
                if(image!=null){imageTransferred=true;store(image,imageType,"processing_error_fallback",true);}
                else{rawTransferred=true;store(raw,rawType,"develop_error_fallback",true);}
                if(originalStored)saveResult="Original: "+originalResult+" / Second record fallback: "+saveResult;
                recoverable=true;
            }
            throw failure;
        }finally{
            if(preview!=null)preview.recycle();
            release(filter);if(!imageTransferred)release(image);if(!rawTransferred)release(raw);
        }
    }
    private void store(Object image,Class<?> type,String role,boolean releaseSource)throws Exception{
        long start=SystemClock.elapsedRealtime();event("store_begin","role="+role+" release_source="+releaseSource);
        receipt.begin();saveResult="Store outcome uncertain; inspect native playback";
        try{sequenceType.getMethod("storeImage",type,boolean.class).invoke(sequence,image,releaseSource);}
        catch(Exception e){receipt.uncertain();throw e;}
        event("store_return","role="+role+" ms="+(SystemClock.elapsedRealtime()-start)+" file_not_independently_verified=true");
        try{saveResult=receipt.confirm(shotCalibration?10000:2000);}catch(Exception e){saveResult="Store returned; file check unavailable: "+e.getMessage();}
        event("store_confirmation","role="+role+" "+saveResult);
    }
    static void release(Object object){if(object!=null)try{call(object,"release");}catch(Exception e){android.util.Log.e("LutLite","buffer_release",e);}}
    void close(){
        if(storeEvents!=null)try{storeEvents.close();}catch(Exception e){event("store_listener_close_error",e.toString());}
        if(sequence!=null){
            try{sequenceType.getMethod("setReleaseLock",boolean.class).invoke(sequence,false);}catch(Exception e){event("unlock_error",e.toString());}
            release(sequence);sequence=null;rawListener=null;mappedOptions=null;
        }
        release(uncertainImage);uncertainImage=null;
        try{write(original);if(!original.isEmpty())event("settings_restored",original.toString());}
        catch(Exception e){event("settings_restore_error",e.toString());}original.clear();
        if(lut!=0){LutNative.releaseDeviceLut(lut);lut=0;}
    }
    private File extract(String name)throws Exception{
        // Remove only M1's own obsolete private-cache copy, including a partial write.
        File old=new File(context.getCacheDir(),name);
        if(old.isFile())event("old_lut_cache_removed","path="+old+" deleted="+old.delete());
        File directory=LutCacheFiles.directory(),file=new File(directory,name);
        event("lut_cache","path="+file+" free_bytes="+Environment.getExternalStorageDirectory().getUsableSpace());
        try{
            if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create LUT cache directory");
            // Refresh from the installed APK so replacing a bundled LUT needs no pinned hash.
            try{
                InputStream in=context.getAssets().open(name);
                try{FileOutputStream out=new FileOutputStream(file);try{
                    byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
                }finally{out.close();}}finally{in.close();}
            }catch(Exception failure){if(file.isFile())file.delete();throw failure;}
            return file;
        }catch(Exception failure){throw new IOException("LUT cache "+file+": "+failure,failure);}
    }
}
