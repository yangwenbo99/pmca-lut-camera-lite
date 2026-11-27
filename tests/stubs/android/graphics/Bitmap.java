package android.graphics;
public final class Bitmap {
    public enum Config {ARGB_8888}
    public boolean recycled,graded;public final int width,height;
    private Bitmap(int w,int h){width=w;height=h;}
    public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap(w,h);}
    public void recycle(){if(recycled)throw new AssertionError("bitmap double release");recycled=true;}
}
