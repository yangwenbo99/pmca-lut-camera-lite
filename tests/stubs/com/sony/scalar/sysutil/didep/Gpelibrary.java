package com.sony.scalar.sysutil.didep;
import com.sony.scalar.hardware.avio.DisplayManager;
public final class Gpelibrary {
    public enum GS_FRAMEBUFFER_TYPE {ABGR8888,RGBA4444}
    public static GS_FRAMEBUFFER_TYPE current=GS_FRAMEBUFFER_TYPE.RGBA4444;
    public static int acquires,releases;public static boolean failAcquire;
    public static void changeFrameBufferPixel(GS_FRAMEBUFFER_TYPE type){
        DisplayManager.ui();current=type;
        if(type==GS_FRAMEBUFFER_TYPE.ABGR8888){acquires++;if(failAcquire)throw new IllegalStateException("changed precision, then failed");}
        else releases++;
    }
}
