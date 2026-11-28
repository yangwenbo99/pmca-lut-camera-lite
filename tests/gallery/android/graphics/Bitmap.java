package android.graphics;

public final class Bitmap {
    public enum Config {ARGB_8888}
    public static boolean failRotate;
    public static Bitmap decoded,rotated;
    public final int width,height;public boolean recycled;
    public Bitmap(int width,int height){this.width=width;this.height=height;}
    public int getWidth(){return width;}
    public int getHeight(){return height;}
    public void recycle(){if(recycled)throw new AssertionError("double recycle");recycled=true;}
    public static Bitmap createBitmap(Bitmap b,int x,int y,int w,int h,Matrix m,boolean filter){
        if(failRotate)throw new OutOfMemoryError("rotation fixture");
        rotated=new Bitmap(m.swap?h:w,m.swap?w:h);return rotated;
    }
}
