package org.paulyang.pmcalutlite;
import android.graphics.Bitmap;
final class LutNative {
    static boolean fail;static int[] lastColours;
    static String devicePreflight(){return "fixture";}
    static long prepareDeviceLutBudget(String a,String b,String c,int workers,int budget){return 1;}
    static String deviceLutLoadInfo(long handle){return "fixture";}
    static String deviceInfo(Object image){return "synthetic buffer";}
    static String deviceLutCached(Object image,long handle){if(fail)throw new IllegalStateException("grade failed");return "fixture";}
    static String deviceLutArgb(Object image,long handle,int[] colours,int width,int height){
        if(Bitmap.colourCreations!=0||colours.length!=width*height)throw new AssertionError("bitmap before grading or wrong geometry");
        lastColours=colours;deviceLutCached(image,handle);
        for(int i=0;i<colours.length;i++)colours[i]=0xff000000|((i%256)<<16)|(((i/width)%256)<<8)|0x5a;
        return "fixture";
    }
    static void releaseDeviceLut(long handle){}
}
