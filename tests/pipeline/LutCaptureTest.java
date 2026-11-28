package org.paulyang.pmcalutlite;
import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.Camera;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.hardware.CameraSequence;
import com.sony.scalar.graphics.OptimizedImage;
import java.lang.reflect.*;
import java.util.*;

public final class LutCaptureTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void field(Object target,String name,Object value)throws Exception{Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
    static LutCapture pipeline(CameraSequence sequence,Camera camera)throws Exception{
        LutCapture capture=new LutCapture(new Context(),new LutCapture.Host(){
            public void event(String name,String detail){}public void stage(String name,String detail){}public void raw(Object raw,int shot){}
        });
        field(capture,"cameraEx",new CameraEx());field(capture,"camera",camera);
        field(capture,"partialParameters",true);
        field(capture,"sequence",sequence);field(capture,"sequenceType",CameraSequence.class);
        field(capture,"rawType",CameraSequence.RawData.class);field(capture,"imageType",OptimizedImage.class);field(capture,"lut",Long.valueOf(1));return capture;
    }
    @SuppressWarnings("unchecked") public static void main(String[] args)throws Exception{
        for(int scenario=0;scenario<6;scenario++){
            final CameraSequence sequence=new CameraSequence();CameraSequence.RawData raw=new CameraSequence.RawData();
            CameraSequence.DefaultDevelopFilter.fail=scenario==2;LutNative.fail=scenario==1;LutNative.lastColours=null;sequence.failStore=scenario==3;
            Bitmap.colourCreations=0;Bitmap.failFromColours=scenario==4?1:scenario==5?2:0;
            Bitmap.beforeCreateFromColours=new Runnable(){public void run(){
                check(sequence.stores==1&&CameraSequence.DefaultDevelopFilter.output.releases==1);
            }};
            LutCapture capture=pipeline(sequence,new Camera());boolean failed=false;Bitmap result=null;
            try{result=capture.process(raw);}catch(Exception expected){failed=true;}
            check(failed==(scenario>=1&&scenario<=3)&&sequence.stores==1&&raw.releases==1);
            check(sequence.rawStores==(scenario==2?1:0));
            if(scenario!=2)check(CameraSequence.DefaultDevelopFilter.output.releases==(scenario==3?0:1));
            if(scenario==0){
                check(!result.recycled&&result.width<=300&&result.height<=200&&Bitmap.colourCreations==1);
                for(int y=0;y<result.height;y++)for(int x=0;x<result.width;x++)
                    check(result.getPixel(x,y)==LutNative.lastColours[y*result.width+x]);
                int first=result.getPixel(0,0);LutNative.lastColours[0]=0;check(result.getPixel(0,0)==first);result.recycle();
            }else{check(result==null&&Bitmap.colourCreations==(scenario>=4?1:0));}
            capture.close();capture.close();check(sequence.releases==1);
        }
        Bitmap.beforeCreateFromColours=null;Bitmap.failFromColours=0;
        Camera camera=new Camera();camera.actual.set("untouched","keep");LutCapture capture=pipeline(new CameraSequence(),camera);
        Method write=LutCapture.class.getDeclaredMethod("write",Map.class);write.setAccessible(true);
        Map<String,String> patch=new LinkedHashMap<String,String>();patch.put("drive-mode","single");write.invoke(capture,patch);
        check("1".equals(camera.last.get("isEmptyParameters"))&&camera.last.get("untouched")==null&&"keep".equals(camera.actual.get("untouched")));
        Field original=LutCapture.class.getDeclaredField("original");original.setAccessible(true);((Map<String,String>)original.get(capture)).put("drive-mode","burst");
        capture.close();check("burst".equals(camera.actual.get("drive-mode")));
        // Modern preparation and restore submit a full snapshot like the original
        // CameraExposureDriver; unmodified keys are present in the submitted object.
        camera=new Camera();camera.actual.set("untouched","keep");camera.actual.set("drive-mode","burst");camera.actual.set("storage-fmt","rawjpeg");
        capture=new LutCapture(new Context(),new LutCapture.Host(){public void event(String n,String d){}public void stage(String n,String d){}public void raw(Object r,int shot){}});
        capture.configure(new CameraEx(),camera,false);
        check(camera.last.get("isEmptyParameters")==null&&"keep".equals(camera.last.get("untouched"))&&"jpeg".equals(camera.actual.get("storage-fmt")));
        capture.close();check("burst".equals(camera.actual.get("drive-mode"))&&"rawjpeg".equals(camera.last.get("storage-fmt"))&&"keep".equals(camera.last.get("untouched")));
        System.out.println("PASS actual pipeline: numeric ARGB bitmap after store return, preview allocation failures do not repeat save, thumbnail ownership, grade/develop fallback, uncertain-store no retry, legacy partial and modern full settings/restore");
    }
}
