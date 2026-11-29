package org.paulyang.pmcalutlite;

import android.content.Context;
import android.os.Environment;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

/** Real pipeline, disk and calibration model; native fitting is counted at the JNI boundary. */
public final class PreviewCacheTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static final List<String> events=new ArrayList<String>();
    static Context context;static LutFiles.Entry entry;static StylePreview model;static String calibration;
    static LutCapture open()throws Exception{
        LutCapture c=new LutCapture(context,new LutCapture.Host(){
            public void event(String n,String d){events.add(n+" "+d);}public void stage(String n,String d){}public void raw(Object r,int shot){}
        });
        LutCaptureTest.field(c,"stylePreview",model);LutCaptureTest.field(c,"calibrationDigest",calibration);c.selectLut(entry,false);return c;
    }
    static Map<String,Map<String,String>> capabilities(){
        Map<String,Map<String,String>> caps=new LinkedHashMap<String,Map<String,String>>();
        for(String name:new String[]{"standard","mono"}){
            Map<String,String> p=new TreeMap<String,String>(PreviewCache.baseline());p.put("color-mode-values",name);p.put("color-mode",name);
            for(String axis:StylePreview.AXES){p.put("min-"+axis,"-1");p.put("max-"+axis,"1");}
            if(name.equals("mono"))p.remove("saturation");caps.put(name,p);
        }return caps;
    }
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]);Environment.external=new File(root,"card");context=new Context();context.cache=new File(root,"private");
        File cube=new File(LutCapture.userDirectory(),"TEST.CUB");StartupTest.write(cube,"LUT_3D_SIZE 2\n".getBytes("US-ASCII"));entry=LutFiles.metadata(cube);
        byte[] binary=Files.readAllBytes(new File("android-assets/A7II.CAL").toPath());model=new StylePreview(new ByteArrayInputStream(binary));calibration=PreviewCache.hash(binary);
        Map<String,Map<String,String>> caps=capabilities();Map<String,String> baseline=PreviewCache.baseline();
        check(!PreviewCache.mismatch(baseline));baseline.put("whitebalance","auto");baseline.put("iso-sensitivity","1600");check(!PreviewCache.mismatch(baseline));
        for(String axis:StylePreview.AXES){baseline.put(axis,"1");check(PreviewCache.mismatch(baseline));baseline.put(axis,"0");}
        baseline.put("color-mode","neutral");check(PreviewCache.mismatch(baseline));
        String digest=LutFiles.digest(cube),key=PreviewCache.styleKey(digest,calibration,caps),matrixKey=PreviewCache.matrixKey(digest);
        LutCapture c=open();PreviewFit first=c.fitPreview(baseline,caps,true,1);
        check(Arrays.equals(LutNative.previewInput,model.baselineColours(PreviewCache.baseline())));
        check(first.styles.size()==2&&first.matrix==null&&LutNative.previewFits==0&&LutNative.colourApplications==1);c.close();
        // New session, different actual baseline and fluctuating camera readings: no fitting.
        baseline.put("color-mode","vivid");baseline.put("contrast","3");
        for(Map<String,String> p:caps.values()){p.put("iso-sensitivity","3200");p.put("whitebalance","auto");p.put("contrast","2");}
        check(key.equals(PreviewCache.styleKey(digest,calibration,caps)));
        c=open();PreviewFit reused=c.fitPreview(baseline,caps,true,1);
        check(reused.styles.size()==2&&reused.styles.get(0).mae==first.styles.get(0).mae&&LutNative.colourApplications==1);
        check(Arrays.equals(reused.styles.get(0).values,first.styles.get(0).values));
        PreviewFit matrix=c.fitPreview(baseline,caps,true,2);check(matrix.styles.isEmpty()&&matrix.matrix!=null&&LutNative.previewFits==1&&LutNative.colourApplications==1);c.close();
        c=open();matrix=c.fitPreview(baseline,caps,true,2);check(matrix.matrix.mae==1.25&&LutNative.previewFits==1);c.close();
        // Corrupt cache and interrupted temporary files must cause recomputation, never reuse.
        File matrixFile=PreviewCache.file(LutCacheFiles.directory(),"MATRIX",matrixKey);byte[] corrupt=Files.readAllBytes(matrixFile.toPath());corrupt[corrupt.length-3]^=1;StartupTest.write(matrixFile,corrupt);
        c=open();check(c.fitPreview(baseline,caps,true,2).matrix!=null&&LutNative.previewFits==2);c.close();
        File styleFile=PreviewCache.file(LutCacheFiles.directory(),"STYLES",key);
        File partial=new File(styleFile.getParentFile(),styleFile.getName().replace(".FIT",".TMP"));StartupTest.write(partial,new byte[]{1,2,3});StartupTest.write(styleFile,new byte[]{0,1,2});
        c=open();check(c.fitPreview(baseline,caps,true,1).styles.size()==2&&LutNative.colourApplications==2);c.close();
        check(!partial.exists());
        check(events.toString().contains("preview_cache_invalid"));
        // Relevant bounds, missing controls, source identity and algorithm version are key material.
        caps.get("standard").put("max-contrast","0");check(!key.equals(PreviewCache.styleKey(digest,calibration,caps)));
        c=open();check(c.fitPreview(baseline,caps,true,1).styles.size()==2&&LutNative.colourApplications==3);c.close();
        caps=capabilities();caps.get("standard").remove("min-contrast");String fixed=PreviewCache.styleKey(digest,calibration,caps);
        caps.get("standard").put("contrast","1");check(!fixed.equals(PreviewCache.styleKey(digest,calibration,caps)));
        caps=capabilities();caps.get("standard").remove("saturation");check(!key.equals(PreviewCache.styleKey(digest,calibration,caps)));
        caps=capabilities();check(!key.equals(PreviewCache.styleKey(digest,"other-calibration",caps)));
        check(!matrixKey.equals(PreviewCache.matrixKey("other-LUT")));
        String stale=PreviewCache.hash("old-fitter".getBytes("US-ASCII"));
        File staleFile=PreviewCache.file(LutCacheFiles.directory(),"MATRIX",stale);PreviewCache.write(LutCacheFiles.directory(),"MATRIX",stale,new byte[]{1});
        Files.copy(staleFile.toPath(),matrixFile.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        c=open();check(c.fitPreview(baseline,caps,true,2).matrix!=null&&LutNative.previewFits==3);c.close();
        // Batch retains the selected handle/preferences, isolates invalid LUTs, and stops between LUTs.
        File other=new File(cube.getParentFile(),"OTHER.CUB");StartupTest.write(other,"# other\nLUT_3D_SIZE 2\n".getBytes("US-ASCII"));
        List<LutFiles.Entry> entries=Arrays.asList(entry,new LutFiles.Entry("BAD.CUB",new File("BAD.CUB"),"","","bad metadata"),LutFiles.metadata(other));
        c=open();String result=c.cachePreviews(entries,caps,true,new LutCapture.CacheProgress(){public boolean next(int i,int total,String name){return true;}});
        check(result.startsWith("Preview cached 2 / failed 1")&&c.lutId().equals(entry.id)&&LutNative.handles.size()==1);
        int fits=LutNative.previewFits,applications=LutNative.colourApplications;
        result=c.cachePreviews(entries,caps,true,new LutCapture.CacheProgress(){public boolean next(int i,int total,String name){return i<2;}});
        check(result.startsWith("Stopped / Preview cached 1")&&fits==LutNative.previewFits&&applications==LutNative.colourApplications);c.close();
        // A changed calibration invalidates style fits but preserves matrix fits.
        calibration=PreviewCache.hash("new calibration".getBytes("US-ASCII"));c=open();c.fitPreview(baseline,caps,true,-1);
        check(LutNative.colourApplications==applications+1&&LutNative.previewFits==fits);c.close();
        // SD write failure keeps a usable computed preview and reports the failed save.
        LutCacheFiles.clear(context);File blocked=new File(LutCacheFiles.directory(),"MATRIX");StartupTest.write(blocked,new byte[]{1});
        c=open();PreviewFit unsaved=c.fitPreview(baseline,caps,true,2);check(unsaved.matrix!=null&&unsaved.cacheError.length()>0&&unsaved.styles.isEmpty());c.close();
        check(blocked.delete());LutCacheFiles.clear(context);check(cube.isFile()&&other.isFile()&&LutNative.handles.isEmpty());
        System.out.println("PASS preview SD cache: restart reuse, fixed baseline warning, matrix-only work, relevant invalidation, corruption/version rejection, batch isolation/cancel, clear and failed-save fallback");
    }
}
