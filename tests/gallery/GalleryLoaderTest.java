package org.paulyang.pmcalutlite;

import android.graphics.*;
import java.io.*;

public final class GalleryLoaderTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File file=new File(args[0],"DETAIL.JPG");file.getParentFile().mkdirs();
        final boolean[] logFailure={false};
        GalleryLoader loader=new GalleryLoader(null,false,new GalleryLoader.Events(){public void event(String name,String text){if(logFailure[0])throw new IllegalStateException("log fixture");}});
        float[] visible={.125f,.25f,.25f,.5f};
        for(int orientation=1;orientation<=8;orientation++){
            JpegPreviewTest.write(file,JpegPreviewTest.photo(true,orientation,new byte[0],0,false));
            GalleryLoader.Detail detail=loader.detail(file,visible,640,400);
            check(BitmapRegionDecoder.latest.recycled&&!detail.bitmap.recycled);
            check(detail.width==6000&&detail.height==4000&&detail.region.sample==1);
            check(detail.bitmap.getWidth()==(orientation>=5?500:750));
            check(detail.bitmap.getHeight()==(orientation>=5?1500:1000));
            if(orientation>1)check(Bitmap.decoded.recycled);
            detail.bitmap.recycle();
        }
        for(int failure=1;failure<=3;failure++){
            BitmapRegionDecoder.failure=failure;
            try{loader.detail(file,visible,640,400);throw new AssertionError("failure lost");}
            catch(IOException expected){}catch(OutOfMemoryError expected){}catch(IllegalArgumentException expected){}
            check(BitmapRegionDecoder.latest.recycled);
        }
        BitmapRegionDecoder.failure=0;Bitmap.failRotate=true;
        try{loader.detail(file,visible,640,400);throw new AssertionError("rotation failure lost");}catch(OutOfMemoryError expected){}
        check(BitmapRegionDecoder.latest.recycled&&Bitmap.decoded.recycled);
        Bitmap.failRotate=false;logFailure[0]=true;
        try{loader.detail(file,visible,640,400);throw new AssertionError("event failure lost");}catch(IllegalStateException expected){}
        check(BitmapRegionDecoder.latest.recycled&&Bitmap.decoded.recycled&&Bitmap.rotated.recycled);
        logFailure[0]=false;BitmapFactory.allowPreview=true;
        GalleryLoader.Image thumb=loader.thumbnail(file,null);
        check(thumb.bitmap.getWidth()<=256&&thumb.bitmap.getHeight()<=256&&(long)thumb.bitmap.getWidth()*thumb.bitmap.getHeight()<=49152);thumb.bitmap.recycle();
        System.out.println("PASS actual detail loader: region-only decode, EXIF rotations, decoder/bitmap ownership on success, decode failure, OOM and rotation failure");
    }
}
