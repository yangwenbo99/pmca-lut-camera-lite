package android.graphics;
public final class BitmapFactory {
    public static final class Options {
        public boolean inJustDecodeBounds;public int inSampleSize,outWidth,outHeight;public Bitmap.Config inPreferredConfig;
    }
    public static boolean allowPreview;
    public static Bitmap decodeFile(String path,Options options){
        if(!allowPreview)throw new AssertionError("Full JPEG decode is forbidden for detail");
        if(options.inJustDecodeBounds){options.outWidth=6000;options.outHeight=4000;return null;}
        return new Bitmap(6000/options.inSampleSize,4000/options.inSampleSize);
    }
    public static Bitmap decodeByteArray(byte[] bytes,int offset,int length,Options options){
        if(!allowPreview)throw new AssertionError("Preview decode is forbidden for detail");
        return decodeFile("preview fixture",options);
    }
}
