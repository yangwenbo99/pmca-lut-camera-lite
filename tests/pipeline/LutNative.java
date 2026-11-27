package org.paulyang.pmcalutlite;
import android.graphics.Bitmap;
final class LutNative {
    static boolean fail;static Bitmap last;
    static String devicePreflight(){return "fixture";}
    static long prepareDeviceLutBudget(String a,String b,String c,int workers,int budget){return 1;}
    static String deviceLutLoadInfo(long handle){return "fixture";}
    static String deviceInfo(Object image){return "synthetic buffer";}
    static String deviceLutCached(Object image,long handle){if(fail)throw new IllegalStateException("grade failed");return "fixture";}
    static String deviceLutReview(Object image,long handle,Bitmap bitmap){last=bitmap;deviceLutCached(image,handle);bitmap.graded=true;return "fixture";}
    static void releaseDeviceLut(long handle){}
}
