package android.graphics;
import java.util.concurrent.*;
public final class BitmapRegionDecoder {
    public static BitmapRegionDecoder latest;public static int failure;
    public static int calls;public static CountDownLatch entered,release;
    public boolean recycled;
    public static BitmapRegionDecoder newInstance(String path,boolean shareable){latest=new BitmapRegionDecoder();return latest;}
    public int getWidth(){return 6000;}
    public int getHeight(){return 4000;}
    public Bitmap decodeRegion(Rect r,BitmapFactory.Options options){
        calls++;
        if(entered!=null){entered.countDown();try{if(!release.await(3,TimeUnit.SECONDS))throw new AssertionError("decoder fixture timeout");}catch(InterruptedException e){throw new AssertionError(e);}}
        if(failure==1)return null;
        if(failure==2)throw new OutOfMemoryError("decode fixture");
        if(failure==3)throw new IllegalArgumentException("decode fixture");
        if(r.left<0||r.top<0||r.right>6000||r.bottom>4000)throw new AssertionError("region outside JPEG");
        int s=options.inSampleSize;Bitmap.decoded=new Bitmap((r.right-r.left+s-1)/s,(r.bottom-r.top+s-1)/s);return Bitmap.decoded;
    }
    public void recycle(){if(recycled)throw new AssertionError("decoder double recycle");recycled=true;}
}
