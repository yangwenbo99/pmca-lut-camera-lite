package org.paulyang.pmcalutlite;
import android.graphics.Bitmap;
final class LutNative {
    static boolean fail;static int[] lastColours;
    static long next;static final java.util.Map<Long,String> handles=new java.util.HashMap<Long,String>();
    static boolean failPrepare;
    static int previewFits,colourApplications;
    static int[] previewInput;
    static String devicePreflight(){return "fixture";}
    static String fitPreview(long handle,String digest){
        if(!handles.containsKey(handle))throw new AssertionError("closed LUT");previewFits++;
        StringBuilder s=new StringBuilder("SONY_PREVIEW_V2\n"+digest+"\nmatrix_gamma\n1 1.25 3.5 5 42\n1024 0 0 0 1024 0 0 0 1024\n");
        for(int i=0;i<1024;i++)s.append(i).append(' ');return s.toString();
    }
    static long prepareDeviceLutBudget(String a,String b,String c,int workers,int budget){
        if(failPrepare)throw new IllegalArgumentException("invalid cube");
        long handle=++next;handles.put(handle,c);return handle;
    }
    static String deviceLutLoadInfo(long handle){return "{\"cache\":\"rebuilt\"}";}
    static void applyLutArgb(long handle,int[] pixels){if(!handles.containsKey(handle))throw new AssertionError("closed LUT");colourApplications++;previewInput=pixels.clone();for(int i=0;i<pixels.length;i++)pixels[i]=0xff102030;}
    static String deviceInfo(Object image){return "synthetic buffer";}
    static String deviceLutCached(Object image,long handle){if(fail)throw new IllegalStateException("grade failed");((com.sony.scalar.graphics.OptimizedImage)image).graded=true;return "fixture";}
    static String deviceLutArgb(Object image,long handle,int[] colours,int width,int height){
        if(Bitmap.colourCreations!=0||colours.length!=width*height)throw new AssertionError("bitmap before grading or wrong geometry");
        lastColours=colours;deviceLutCached(image,handle);
        for(int i=0;i<colours.length;i++)colours[i]=0xff000000|((i%256)<<16)|(((i/width)%256)<<8)|0x5a;
        return "fixture";
    }
    static void releaseDeviceLut(long handle){handles.remove(handle);}
}
