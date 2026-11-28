package com.sony.scalar.sysutil;
public final class ScalarProperties {
    public static final String PROP_MODEL_NAME="model",PROP_VERSION_PLATFORM="platform";
    public static String memory="unknown",pixels="16",platform="1.1";
    public static boolean modeDial;
    public static int[] getIntArray(String key){return modeDial?new int[]{537,538,539,540}:new int[0];}
    public static String getString(String key){return key.equals("device.memory")?memory:key.equals("mem.rawimage.size.in.mega.pixel")?pixels:key.equals(PROP_VERSION_PLATFORM)?platform:"fixture";}
    public static String getFirmwareVersion(){return "fixture";}
}
