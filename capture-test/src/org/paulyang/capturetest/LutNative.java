package org.paulyang.capturetest;

/** Loaded only for LUT ON; same C++ processing as the main camera app. */
final class LutNative {
    static {System.loadLibrary("capturelut");}
    static native String devicePreflight();
    static native long prepareDeviceLutBudget(String cube,String cache,String sha256,int workers,int cacheMiB);
    static native String deviceLutLoadInfo(long cache);
    static native String deviceLutCached(Object image,long cache);
    static native String deviceInfo(Object image);
    static native void releaseDeviceLut(long cache);
}
