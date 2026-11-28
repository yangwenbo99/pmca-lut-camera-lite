package org.paulyang.pmcalutlite;

/** CustomLauncherFunction is a separate namespace from shooting-key functions. */
final class FnSlots {
    private final int[] codes;
    private final String reported;
    final boolean nativeLayout;
    FnSlots(int[] nativeCodes){
        reported=java.util.Arrays.toString(nativeCodes);
        boolean recognized=false;
        if(nativeCodes!=null&&nativeCodes.length<=64)for(int code:nativeCodes)recognized|=known(code);
        nativeLayout=recognized;
        codes=nativeLayout?nativeCodes.clone():new int[]{1026,1027,1030,1031,1028,1029,1032,1037,1035,1033,1034,1036};
    }
    static FnSlots read(){
        int[] values=null;
        try{values=(int[])Class.forName("com.sony.scalar.sysutil.didep.Settings").getMethod("getCustomLauncherAssign").invoke(null);}
        catch(Exception unavailable){}catch(LinkageError unavailable){}
        return new FnSlots(values);
    }
    int size(){return codes.length;}
    String diagnostic(){return (nativeLayout?"native ":"fallback reported="+reported+" slots=")+java.util.Arrays.toString(codes);}
    private static boolean known(int code){return code>=1026&&code<=1080;}
    String key(int slot){
        switch(codes[slot]){
            case 1027:return "flash-mode";case 1028:return "iso-sensitivity";case 1029:return "metering-mode";
            case 1030:return "focus-mode";case 1031:return "focus-area-type";case 1032:return "whitebalance";
            case 1035:return "flash-compensation";case 1037:return "ev";case 1042:return "scene-mode";
            default:return null;
        }
    }
    String label(int slot){
        int code=codes[slot];
        if(!known(code))return "";
        return LABELS[code-1026];
    }
    private static final String[] LABELS={
        "Drive mode","Flash mode","ISO","Metering","Focus mode","Focus area","White balance","DRO / HDR",
        "Creative style","Flash comp.","Picture effect","Exposure comp.","Smile shutter","Auto framing","Tracking","Soft skin",
        "Exposure mode","Sub exposure mode","Image size","Recording media","Image quality","Aspect ratio","SteadyShot","Gain",
        "Auto backlight","Cinematone","Movie SteadyShot","SteadyShot","Audio level","Audio level display","Zebra","Grid line",
        "Peaking level","Peaking colour","Phase AF area","Contrast AF area","ND filter","Lock-on AF","Still SteadyShot",
        "Contrast AF area","Marker display","Picture profile","Centre lock-on AF","SteadyShot adjust","Focal length",
        "SteadyShot adjust","Focal length","Dual recording","Auto ISO min. SS","Bracket self-timer","HFR frame rate",
        "Silent shooting","Low-pass filter","S-Log assist","Finder frame rate"};
}
