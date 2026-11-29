package org.paulyang.pmcalutlite;

/** Original GPL full-grid engine, using this app's JNI namespace. */
final class LutNative {
    static {System.loadLibrary("pmcalutlite");}
    static native String devicePreflight();
    static native long prepareDeviceLutBudget(String cube,String cache,String digest,int workers,int cacheMiB);
    static native String deviceLutLoadInfo(long cache);
    static native String deviceInfo(Object image);
    static native String deviceLutCached(Object image,long cache);
    static native String deviceLutArgb(Object image,long cache,int[] colours,int width,int height);
    static native void applyLutArgb(long cache,int[] colours);
    static native String fitPreview(long cache,String digest);
    static native void releaseDeviceLut(long cache);
}
