package org.paulyang.pmcalutlite;

/** Read-only adaptation of the original GPL SonyControlAssignments protocol. */
final class NativeBindings {
    interface Source {Integer logic(int key,int category);Integer custom(int key);Integer setting(String name);Integer status(int key);}
    static final int[] KEYS={525,526,528,529,522,523,103,108,105,106,232,520,532,533,638,622,623,632,653,588,595,513};
    static final String[] LABELS={"Dial 1 +","Dial 1 -","Dial 2 +","Dial 2 -","Wheel +","Wheel -","Up","Down","Left","Right","Centre","Fn","AEL","AF/MF","AF/MF-AEL button","Custom 1","Custom 2","Preview button","Focus hold","Custom button","Delete button","Soft key B"};
    static boolean candidate(int key){for(int code:KEYS)if(code==key)return true;return key==620||key==634||key==635||key==648||key==649||key==602||key==603||key==604||key==605||key==607||key==608;}
    static boolean modeKey(int key){return key==572||key==624||key==680||(key>=534&&key<=551)||(key>=628&&key<=631);}
    static int physical(int key,int scan){
        // Mode notifications can be carried in either field; do not leak them to the launcher.
        if(modeKey(scan))return scan;if(modeKey(key))return key;
        if(scan!=0)return scan;
        switch(key){case 19:return 103;case 20:return 108;case 21:return 105;case 22:return 106;case 23:case 66:return 232;default:return key;}
    }
    static String keyName(int key){for(int i=0;i<KEYS.length;i++)if(KEYS[i]==key)return LABELS[i];return modeKey(key)?"Mode dial":"Key "+key;}
    static int mode(String scene){
        if("program-auto".equals(scene))return 0;if("aperture-priority".equals(scene))return 1;
        if("shutter-priority".equals(scene)||"shutter-speed".equals(scene))return 2;if("manual-exposure".equals(scene))return 3;return -1;
    }
    static String describe(Source source,int key,int mode){
        if(key==520)return "Quick grid (Fn)";
        if(key==638){Integer lever=source.status(589);if(lever!=null&&(lever==532||lever==533))key=lever;}
        Integer logical=mode<0?null:source.logic(key,mode);
        if(logical==null){
            Integer custom=source.custom(key);
            if(custom==null||custom==0)return mode<0?"Mode category unavailable":"Assignment API unavailable";
            return customName(custom)+" (C"+custom+")";
        }
        if(logical==1026||logical==1027){Integer custom=source.custom(key);return custom==null?"Custom assignment unavailable":customName(custom)+" (C"+custom+")";}
        if(logical==1028)return exposure(source,key,mode)+" (L1028)";
        if(logical==1024||logical==1214){
            switch(key){case 602:return "Exposure compensation";case 603:return "ISO";case 604:return "White balance";case 605:return "Drive mode";case 607:return "Focus magnifier";case 608:return "Display";case 653:return "Focus hold";default:return "Unassigned (L"+logical+")";}
        }
        return function(logical)+" (L"+logical+")";
    }
    private static String exposure(Source source,int key,int mode){
        if(key!=525&&key!=526&&key!=528&&key!=529)return "Unassigned";
        boolean first=key==525||key==526;String sign=(key==525||key==528)?" +":" -";
        if(mode==3){Integer swap=source.setting("getDialSetting");if(swap==null)return "Dial swap unavailable";
            return (first==(swap==1)?"Aperture":"Shutter")+sign;}
        Integer assigned=source.setting("getDialExposureCompensation"),ev=source.status(620);
        if(assigned==null)return "Dial EV assignment unavailable";
        if((ev==null||ev==0)&&assigned==(first?1:2))return "Exposure compensation"+sign;
        return (mode==1?"Aperture":mode==2?"Shutter":"Program shift")+sign;
    }
    private static String customName(int value){
        switch(value){
            case 1:return "Display";case 2:return "Unassigned";case 3:return "Exposure compensation";case 4:return "Drive mode";
            case 5:return "Flash";case 6:case 33:return "Focus mode";case 7:return "Focus area";case 8:case 9:return "Face priority";
            case 10:return "ISO";case 11:return "Metering";case 12:return "Flash compensation";case 13:return "White balance";
            case 20:case 22:return "AEL hold";case 21:case 23:return "AEL toggle";case 25:return "AF/MF hold";case 26:return "AF/MF toggle";
            case 31:return "Focus magnifier";case 32:return "Exposure mode";case 51:return "Settings";case 60:return "Focus hold";
            case 61:return "Focus settings (MF assist / AF point)";
            default:return "Unknown custom function";
        }
    }
    private static String function(int code){
        switch(code){
            case 1025:return "Unassigned";case 1031:return "Exposure compensation +";case 1182:return "Exposure compensation -";
            case 1032:return "Aperture +";case 1184:return "Aperture -";case 1154:return "Shutter +";case 1185:return "Shutter -";
            case 1152:return "Program shift +";case 1183:return "Program shift -";case 1176:return "Switch shutter/aperture";
            case 1186:return "Shutter/aperture +";case 1187:return "Shutter/aperture -";
            case 1035:return "Exposure compensation";case 1036:return "Drive mode";case 1037:return "Flash";
            case 1038:return "Focus mode";case 1039:return "Focus area";case 1040:return "Face priority";
            case 1042:return "ISO";case 1043:return "Metering";case 1044:return "Flash compensation";case 1045:return "White balance";
            case 1052:return "AEL hold";case 1053:return "AEL toggle";case 1057:return "AF/MF hold";case 1058:return "AF/MF toggle";
            case 1063:return "Focus magnifier";case 1081:return "Display";case 1156:return "Enter";case 1189:case 1196:return "Focus hold";
            default:return "Unknown native function";
        }
    }
}
