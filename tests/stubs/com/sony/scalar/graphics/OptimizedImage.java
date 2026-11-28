package com.sony.scalar.graphics;
public final class OptimizedImage {
    public int releases;
    public boolean graded,rawCompanion;
    public int getWidth(){return 4912;}
    public int getHeight(){return 3264;}
    public int getImageFormat(){return 0;}
    public void release(){releases++;if(releases>1)throw new AssertionError("image double release");}
}
