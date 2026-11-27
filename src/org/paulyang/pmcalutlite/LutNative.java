package org.paulyang.pmcalutlite;

import android.graphics.Bitmap;

/** Original GPL full-grid engine, using this app's JNI namespace. */
final class LutNative {
    static {System.loadLibrary("pmcalutlite");}
    static native String devicePreflight();
    static native long prepareDeviceLutBudget(String cube,String cache,String digest,int workers,int cacheMiB);
    static native String deviceLutLoadInfo(long cache);
    static native String deviceInfo(Object image);
    static native String deviceLutCached(Object image,long cache);
    static native String deviceLutReview(Object image,long cache,Bitmap review);
    static native void releaseDeviceLut(long cache);
}
