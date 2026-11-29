package org.paulyang.pmcalutlite;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Locale;

/** Immutable parameter readback; missing values never become invented defaults. */
final class CameraSettings {
    static final String[] KEYS={"scene-mode","aperture","shutter-speed-nume","shutter-speed-deno","iso-sensitivity",
        "whitebalance","exposure-compensation","exposure-compensation-step","focus-mode","af-mode","focus-area-type","focus-point-x","focus-point-y","face-detection-mode","metering-mode","flash-mode","flash-compensation","picture-size","preview-size","jpeg-quality",
        "color-mode","contrast","saturation","light-balance-for-white-balance","color-compensation-for-white-balance"};
    private final Map<String,String> values;
    private final String[] bindings;
    final String input,dials;
    CameraSettings(Map<String,String> values,String[] bindings,String input,String dials){
        this.values=new LinkedHashMap<String,String>(values);this.bindings=bindings.clone();this.input=input;this.dials=dials;
    }
    String raw(String key){String value=values.get(key);return value==null||value.length()==0?"--":value;}
    String binding(int index){return index<bindings.length?bindings[index]:"Not read yet";}
    String mode(){int mode=NativeBindings.mode(values.get("scene-mode"));return mode<0?raw("scene-mode"):new String[]{"P","A","S","M"}[mode];}
    String modeBadge(){String mode=mode();return mode.length()==1?mode:"auto".equals(mode)?"AUTO":"?";}
    String wbBadge(){
        String wb=raw("whitebalance");
        if("auto".equals(wb))return "AWB";
        if("daylight".equals(wb)||"cloudy-daylight".equals(wb)||"shade".equals(wb)||"incandescent".equals(wb)||"flash".equals(wb))return wb;
        if("fluorescent-warmwhite".equals(wb)||"warm-fluorescent".equals(wb))return "FL W";
        if("fluorescent-coolwhite".equals(wb))return "FL C";
        if("fluorescent-daywhite".equals(wb))return "FL N";
        if("fluorescent-daylight".equals(wb))return "FL D";
        if("fluorescent".equals(wb))return "FL";
        if("color-temp".equals(wb))return "K";
        if("custom".equals(wb))return "C";
        if("custom1".equals(wb))return "C1";if("custom2".equals(wb))return "C2";if("custom3".equals(wb))return "C3";
        return "?";
    }
    String focusBadge(){
        String focus=raw("focus-mode");
        if("manual".equals(focus))return "MF";if("dmf".equals(focus))return "DMF";
        if("auto".equals(focus)){String af=raw("af-mode");return "af-s".equals(af)?"AF-S":"af-c".equals(af)?"AF-C":"af-a".equals(af)?"AF-A":"AF";}
        if("af-s".equals(focus))return "AF-S";if("af-c".equals(focus)||"continuous-picture".equals(focus))return "AF-C";
        if("af-a".equals(focus))return "AF-A";return "?";
    }
    String aperture(){Double value=number("aperture");return value==null||value<=0?"F--":String.format(Locale.US,"F%.1f",value/100);}
    String shutter(){
        Double n=number("shutter-speed-nume"),d=number("shutter-speed-deno");if(n==null||d==null||n<=0||d<=0)return "--";
        double seconds=n/d,reciprocal=d/n;
        if(seconds<1&&Math.abs(reciprocal-Math.rint(reciprocal))<0.001)return "1/"+(long)Math.rint(reciprocal);
        return String.format(Locale.US,"%.3fs",seconds);
    }
    String iso(){
        try{int value=Integer.parseInt(values.get("iso-sensitivity"));
            if(value==0){Double actual=number("auto-iso");return actual!=null&&actual>0?"ISO A "+actual.intValue():"ISO Auto";}
            return value<0?"ISO --":"ISO "+value;}
        catch(RuntimeException e){return "ISO --";}
    }
    CameraSettings withAutoIso(int value){
        Map<String,String> updated=new LinkedHashMap<String,String>(values);
        updated.put("auto-iso",value>0?Integer.toString(value):null);return new CameraSettings(updated,bindings,input,dials);
    }
    String ev(){Double index=number("exposure-compensation"),step=number("exposure-compensation-step");return index==null||step==null||step<=0?"EV --":String.format(Locale.US,"EV %+.1f",index*step);}
    private Double number(String key){try{double v=Double.parseDouble(values.get(key));return Double.isNaN(v)||Double.isInfinite(v)?null:v;}catch(RuntimeException e){return null;}}
    String signature(){return values.toString()+java.util.Arrays.toString(bindings)+dials+input;}
}
