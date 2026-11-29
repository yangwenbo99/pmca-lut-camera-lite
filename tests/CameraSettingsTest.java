package org.paulyang.pmcalutlite;

import java.util.LinkedHashMap;
import java.util.Map;

public final class CameraSettingsTest {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    private static final class Source implements NativeBindings.Source {
        Integer logic,custom,swap=1,evAssignment=0,ev=0,lever=533;int requestedKey,requestedMode,calls;
        public Integer logic(int key,int mode){requestedKey=key;requestedMode=mode;calls++;return logic;}
        public Integer custom(int key){return custom;}
        public Integer setting(String name){return name.equals("getDialSetting")?swap:evAssignment;}
        public Integer status(int key){return key==589?lever:ev;}
    }
    public static void main(String[] args){
        Map<String,String> values=new LinkedHashMap<String,String>();String[] bindings={"Unassigned"};
        CameraSettings empty=new CameraSettings(values,bindings,"read only","--");
        check(empty.mode().equals("--")&&empty.shutter().equals("--")&&empty.aperture().equals("F--")&&empty.iso().equals("ISO --")&&empty.ev().equals("EV --"));
        values.put("scene-mode","aperture-priority");values.put("aperture","280");values.put("shutter-speed-nume","10");values.put("shutter-speed-deno","2500");
        values.put("iso-sensitivity","0");values.put("exposure-compensation","-2");values.put("exposure-compensation-step","0.333333");values.put("whitebalance","daylight");
        CameraSettings actual=new CameraSettings(values,bindings,"read only","--");values.clear();bindings[0]="changed";
        check(actual.mode().equals("A")&&actual.aperture().equals("F2.8")&&actual.shutter().equals("1/250")&&actual.iso().equals("ISO Auto")&&actual.ev().equals("EV -0.7"));
        check(actual.binding(0).equals("Unassigned")&&actual.raw("whitebalance").equals("daylight")&&empty.raw("whitebalance").equals("--"));
        check(actual.withAutoIso(640).iso().equals("ISO A 640")&&actual.iso().equals("ISO Auto"));
        check(actual.withAutoIso(0).iso().equals("ISO Auto")&&actual.withAutoIso(-1).iso().equals("ISO Auto"));
        SettingsMenu warning=new SettingsMenu();warning.snapshot(actual);
        check(warning.label(SettingsMenu.PREVIEW_BASELINE).equals("Style preview warning"));
        Map<String,String> baseline=new LinkedHashMap<String,String>();baseline.put("color-mode","standard");
        for(String key:new String[]{"contrast","saturation","light-balance-for-white-balance","color-compensation-for-white-balance"})baseline.put(key,"0");
        warning.snapshot(new CameraSettings(baseline,new String[0],"",""));check(warning.label(SettingsMenu.PREVIEW_BASELINE).equals("Style preview baseline"));
        baseline.put("contrast","2");warning.snapshot(new CameraSettings(baseline,new String[0],"",""));
        check(warning.label(SettingsMenu.PREVIEW_BASELINE).equals("Style preview warning")&&warning.value(SettingsMenu.BASELINE_DETAIL+1,false,false).equals("Warning: 2 / expected 0"));
        values.put("scene-mode","movie");values.put("aperture","NaN");values.put("shutter-speed-nume","0");values.put("shutter-speed-deno","0");
        CameraSettings bad=new CameraSettings(values,new String[0],"","");check(bad.mode().equals("movie")&&bad.aperture().equals("F--")&&bad.shutter().equals("--"));
        Source source=new Source();
        check(NativeBindings.describe(source,525,3).contains("unavailable"));
        source.logic=1025;check(NativeBindings.describe(source,525,3).startsWith("Unassigned"));
        source.logic=1026;source.custom=2;check(NativeBindings.describe(source,622,3).startsWith("Unassigned"));
        source.custom=10;check(NativeBindings.describe(source,622,1).startsWith("ISO"));
        source.logic=null;check(NativeBindings.describe(source,622,1).startsWith("ISO"));
        source.custom=999;check(NativeBindings.describe(source,622,1).contains("Unknown custom"));
        source.logic=1028;check(NativeBindings.describe(source,525,3).startsWith("Aperture +"));
        check(NativeBindings.describe(source,529,3).startsWith("Shutter -"));source.swap=0;
        check(NativeBindings.describe(source,525,3).startsWith("Shutter +"));
        source.evAssignment=1;check(NativeBindings.describe(source,525,1).startsWith("Exposure compensation +"));
        source.ev=1;check(NativeBindings.describe(source,525,1).startsWith("Aperture +"));
        source.evAssignment=null;check(NativeBindings.describe(source,525,1).contains("unavailable"));
        source.logic=1052;check(NativeBindings.describe(source,638,2).startsWith("AEL hold")&&source.requestedKey==533&&source.requestedMode==2);
        int calls=source.calls;source.custom=null;check(NativeBindings.describe(source,525,-1).contains("category unavailable")&&source.calls==calls);
        check(NativeBindings.physical(19,0)==103&&NativeBindings.physical(0,525)==525&&NativeBindings.modeKey(572)&&!NativeBindings.modeKey(525));
        check(NativeBindings.physical(572,1)==572&&NativeBindings.physical(0,572)==572);
        SettingsMenu menu=new SettingsMenu();menu.snapshot(actual);check(menu.value(SettingsMenu.MODE,false,false).equals("A / mode dial or editor"));
        check(menu.value(SettingsMenu.ISO,false,false).equals("ISO Auto / OK: edit"));check(menu.value(SettingsMenu.BINDINGS,false,false).equals("Unassigned"));
        check(actual.modeBadge().equals("A")&&actual.wbBadge().equals("daylight")&&actual.focusBadge().equals("?"));
        check(empty.modeBadge().equals("?")&&empty.wbBadge().equals("?")&&empty.focusBadge().equals("?"));
        values.put("focus-mode","auto");values.put("af-mode","af-c");values.put("whitebalance","auto");
        CameraSettings auto=new CameraSettings(values,new String[0],"","");check(auto.focusBadge().equals("AF-C")&&auto.wbBadge().equals("AWB"));
        values.put("focus-mode","dmf");values.put("whitebalance","fluorescent-daylight");
        CameraSettings dmf=new CameraSettings(values,new String[0],"","");check(dmf.focusBadge().equals("DMF")&&dmf.wbBadge().equals("FL D"));
        values.put("focus-mode","manual");values.put("whitebalance","unknown-preset");
        CameraSettings manual=new CameraSettings(values,new String[0],"","");check(manual.focusBadge().equals("MF")&&manual.wbBadge().equals("?"));
        System.out.println("PASS read-only settings: immutable snapshots, units/missing values, native/custom/unassigned distinction, M dial swap, EV priority, lever routing, unknown mode, menu readback");
    }
}
