package com.sony.scalar.sysutil.didep;
import java.util.concurrent.ConcurrentHashMap;
public final class Settings {
    public static final ConcurrentHashMap<Integer,Integer> custom=new ConcurrentHashMap<Integer,Integer>();
    public static int dial=1,ev;
    public static int grid;
    public static int[] launcher;
    public static int[] getCustomLauncherAssign(){if(launcher==null)throw new UnsupportedOperationException();return launcher;}
    public static int getGridLine(){return grid;}
    public static int[] getKeyFunction(int[] keys){if(!com.sony.scalar.sysutil.ScalarInput.available)throw new UnsupportedOperationException();Integer value=custom.get(keys[0]);return new int[]{value==null?2:value};}
    public static int getDialSetting(){return dial;}
    public static int getDialExposureCompensation(){return ev;}
}
