package android.graphics;
import java.util.*;
import java.util.concurrent.*;
public final class BitmapFactory {
    public static final class Options {
        public boolean inJustDecodeBounds;public int inSampleSize,outWidth,outHeight;public Bitmap.Config inPreferredConfig;
    }
    public static boolean allowPreview;
    public static final List<Bitmap> decoded=new ArrayList<Bitmap>();
    public static final List<String> paths=new ArrayList<String>();
    public static String failFile;
    public static CountDownLatch entered,release;
    public static Bitmap decodeFile(String path,Options options){
        if(!allowPreview)throw new AssertionError("Full JPEG decode is forbidden for detail");
        if(options.inJustDecodeBounds){options.outWidth=6000;options.outHeight=4000;return null;}
        paths.add(path);
        if(entered!=null){entered.countDown();try{if(!release.await(3,TimeUnit.SECONDS))throw new AssertionError("thumbnail fixture timeout");}catch(InterruptedException e){throw new AssertionError(e);}}
        if(failFile!=null&&path.endsWith(failFile))return null;
        Bitmap bitmap=new Bitmap(6000/options.inSampleSize,4000/options.inSampleSize);decoded.add(bitmap);return bitmap;
    }
    public static Bitmap decodeByteArray(byte[] bytes,int offset,int length,Options options){
        if(!allowPreview)throw new AssertionError("Preview decode is forbidden for detail");
        return decodeFile("preview fixture",options);
    }
}
