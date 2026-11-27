package org.paulyang.pmcalutlite;

/** Sony platform version is hardware.API[.revision], independent of Android SDK. */
final class CaptureStartup {
    static int api(String platform){
        if(platform==null||!platform.matches("[0-9]+\\.[0-9]+(\\.[0-9]+)*"))return -1;
        try{return Integer.parseInt(platform.split("\\.")[1]);}
        catch(NumberFormatException invalid){return -1;}
    }
    static boolean automaticPreview(String platform){int api=api(platform);return api>=0&&api<2;}
}
