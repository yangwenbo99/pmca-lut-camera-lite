package org.paulyang.pmcalutlite;

import android.graphics.*;
import android.media.ExifInterface;
import com.sony.scalar.graphics.AvindexGraphics;
import java.io.*;
import java.util.*;

public final class GalleryThumbnailTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File file=new File(args[0],"PHOTO.JPG");file.getParentFile().mkdirs();
        JpegPreviewTest.write(file,JpegPreviewTest.photo(true,1,new byte[0],0,false));
        BitmapFactory.allowPreview=true;final List<String> events=new ArrayList<String>();
        GalleryLoader.Events log=new GalleryLoader.Events(){public void event(String name,String detail){events.add(name);}};
        for(boolean sony:new boolean[]{false,true}){
            GalleryLoader loader=new GalleryLoader(null,sony,log);
            for(int orientation=1;orientation<=8;orientation++){
                ExifInterface.thumbnail=BitmapFactory.tinyJpeg=new byte[]{(byte)255,(byte)216,1,2};ExifInterface.orientation=orientation;
                AvindexGraphics.requested=null;int before=BitmapFactory.paths.size();
                GalleryLoader.Image image=loader.thumbnail(file,GalleryIndexTest.FIRST);
                check("EXIF thumbnail".equals(image.source)&&AvindexGraphics.requested==null);
                check(BitmapFactory.paths.size()==before+1&&"EXIF fixture".equals(BitmapFactory.paths.get(before)));
                check(image.bitmap.width==(orientation>=5?120:160)&&image.bitmap.height==(orientation>=5?160:120));
                image.bitmap.recycle();
            }
            for(int failure=0;failure<6;failure++){
                events.clear();ExifInterface.failure=failure==1?1:failure==2?2:0;
                ExifInterface.thumbnail=failure==0?null:failure==3?new byte[0]:BitmapFactory.tinyJpeg;
                BitmapFactory.badTinyBounds=failure==4;BitmapFactory.badTinyDecode=failure==5;AvindexGraphics.requested=null;
                GalleryLoader.Image image=loader.thumbnail(file,GalleryIndexTest.FIRST);
                check(image.source.equals(sony?"Sony screen nail":"Sampled full JPEG"));
                check(sony?GalleryIndexTest.FIRST.equals(AvindexGraphics.requested):AvindexGraphics.requested==null);
                if(failure==1||failure==2||failure==4||failure==5)check(events.contains("gallery_exif_fallback"));
                image.bitmap.recycle();
            }
            ExifInterface.failure=0;BitmapFactory.badTinyBounds=BitmapFactory.badTinyDecode=false;
            ExifInterface.thumbnail=BitmapFactory.tinyJpeg;int calls=ExifInterface.calls;
            GalleryLoader.Image fit=loader.load(file,GalleryIndexTest.FIRST);
            check(!"EXIF thumbnail".equals(fit.source)&&ExifInterface.calls==calls);fit.bitmap.recycle();
        }
        System.out.println("PASS grid EXIF fast path: both variants bypass larger sources, eight orientations, missing/empty/corrupt/unsupported fallback, and fit preview keeps its original source");
    }
}
