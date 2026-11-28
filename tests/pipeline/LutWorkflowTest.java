package org.paulyang.pmcalutlite;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.Environment;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
public final class LutWorkflowTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]);Environment.external=new File(root,"card");
        Context context=new Context();context.cache=new File(root,"private");context.assets.directory=new File(root,"assets");context.assets.directory.mkdirs();
        Files.copy(new File("android-assets/SLNEON.CUB").toPath(),new File(context.assets.directory,"SLNEON.CUB").toPath());
        StartupTest.write(new File(context.assets.directory,"SAMPLE.JPG"),new byte[]{1});
        final List<String> events=new ArrayList<String>();
        LutCapture capture=new LutCapture(context,new LutCapture.Host(){
            public void event(String n,String v){events.add(n+" "+v);}public void stage(String n,String v){}public void raw(Object r,int shot){}
        });
        capture.selectLut(LutFiles.bundled(),true);check(capture.lutName().equals("slay Neon")&&LutNative.handles.size()==1);
        File cfg=new File(Environment.external,AppConfig.PATH);AppConfig.save(cfg,140);
        File user=new File(LutCapture.userDirectory(),"USER.CUB");StartupTest.write(user,"# Custom\nTITLE \"User look\"\nLUT_3D_SIZE 2\n".getBytes("UTF-8"));
        LutFiles.Entry entry=LutFiles.metadata(user);capture.selectLut(entry,true);
        check(capture.lutName().equals("User look")&&AppConfig.lut(cfg).equals("USER.CUB")&&AppConfig.load(cfg)==140&&LutNative.handles.size()==1);
        capture.generateLut(LutFiles.bundled());check(capture.lutId().equals("USER.CUB")&&LutNative.handles.size()==1);
        List<LutFiles.Entry> batch=Arrays.asList(LutFiles.bundled(),new LutFiles.Entry("BAD.CUB",new File("BAD.CUB"),"","","bad metadata"),entry);
        final List<String> visited=new ArrayList<String>();
        String batchResult=capture.cacheAll(batch,new LutCapture.CacheProgress(){public boolean next(int i,int n,String name){visited.add(name);return true;}});
        check(batchResult.startsWith("Cached 2 / failed 1")&&visited.size()==3&&LutNative.handles.size()==1&&capture.lutId().equals("USER.CUB"));
        check(capture.cacheAll(batch,new LutCapture.CacheProgress(){public boolean next(int i,int n,String name){return i<2;}}).startsWith("Stopped / Cached 1"));
        LutNative.failPrepare=true;
        try{capture.selectLut(LutFiles.bundled(),true);throw new AssertionError();}catch(IllegalArgumentException expected){}
        LutNative.failPrepare=false;check(capture.lutId().equals("USER.CUB")&&AppConfig.lut(cfg).equals("USER.CUB")&&LutNative.handles.size()==1);
        Bitmap[] preview=capture.previewLut(LutFiles.bundled());check(preview.length==2&&!preview[0].recycled&&preview[1].getPixel(0,0)==0xff102030);
        check(LutNative.handles.size()==1&&capture.lutId().equals("USER.CUB"));for(Bitmap image:preview)image.recycle();
        Bitmap.failFromColours=2;try{capture.previewLut(entry);throw new AssertionError();}catch(OutOfMemoryError expected){}finally{Bitmap.failFromColours=0;}
        check(LutNative.handles.size()==1);
        LutCacheFiles.clear(context);check(user.isFile()&&cfg.isFile()&&LutNative.handles.size()==1);
        capture.generateLut(LutFiles.bundled());check(LutNative.handles.size()==1);
        capture.close();check(LutNative.handles.isEmpty());
        System.out.println("PASS LUT pipeline: handle replacement/failure retention, preference preservation, generate/preview isolation, preview allocation failure, cache-clear source preservation");
    }
}
