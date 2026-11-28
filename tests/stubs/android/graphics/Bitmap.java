package android.graphics;
public final class Bitmap {
    public enum Config {ARGB_8888}
    public boolean recycled;public final int width,height;
    public static int colourCreations,failFromColours;public static Runnable beforeCreateFromColours;
    private final int[] pixels;
    private Bitmap(int w,int h){width=w;height=h;pixels=new int[w*h];}
    public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap(w,h);}
    public static Bitmap createBitmap(int[] colours,int w,int h,Config c){
        colourCreations++;if(beforeCreateFromColours!=null)beforeCreateFromColours.run();
        if(failFromColours==1)throw new IllegalArgumentException("fixture bitmap failure");
        if(failFromColours==2)throw new OutOfMemoryError("fixture bitmap allocation");
        if(colours.length!=w*h)throw new AssertionError("ARGB dimensions");
        Bitmap b=new Bitmap(w,h);System.arraycopy(colours,0,b.pixels,0,colours.length);return b;
    }
    public int getPixel(int x,int y){if(recycled)throw new AssertionError("read after recycle");return pixels[y*width+x];}
    public int getWidth(){return width;}
    public int getHeight(){return height;}
    public Config getConfig(){return Config.ARGB_8888;}
    public void getPixels(int[] out,int offset,int stride,int x,int y,int w,int h){for(int row=0;row<h;row++)System.arraycopy(pixels,(y+row)*width+x,out,offset+row*stride,w);}
    public void recycle(){if(recycled)throw new AssertionError("bitmap double release");recycled=true;}
}
