package org.paulyang.pmcalutlite;

public final class ScreenGeometryTest {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    private static void near(float actual,float expected){if(Math.abs(actual-expected)>0.0001f)throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){
        for(String model:new String[]{"NEX-5R","NEX-5T","NEX-6","ILCE-5000","ILCE-5100","ILCE-6000","ILCE-6300","ILCE-6500"}){
            near(ScreenGeometry.panelAspect(model),16f/9);
            near(ScreenGeometry.panelAspect(model.toLowerCase(java.util.Locale.US).replace("-","")),16f/9);
        }
        for(String model:new String[]{null,"","NEX-5","NEX-5N","NEX-7","ILCE-6400","ILCE-7M2","ILCE-65000"})near(ScreenGeometry.panelAspect(model),0);
        // Rear-LCD fallback for legacy; actual output always wins, including EVF.
        near(ScreenGeometry.aspect("NEX-5R",true,0),16f/9);
        near(ScreenGeometry.aspect("NEX-6",true,4f/3),4f/3);
        near(ScreenGeometry.aspect("ILCE-6000",false,4f/3),4f/3);
        near(ScreenGeometry.aspect("ILCE-6000",false,0),0);
        near(ScreenGeometry.aspect("unknown",true,0),0);
        near(ScreenGeometry.aspect("unknown",false,16f/9),16f/9);
        float pixels=ScreenGeometry.pixelAspect(ScreenGeometry.aspect("NEX-5R",true,0),640,480);
        near(pixels,4f/3);near(ScreenGeometry.iconX(pixels),0.75f);near(ScreenGeometry.iconY(pixels),1);
        near(ScreenGeometry.pixelAspect(16f/9,960,540),1);
        near(ScreenGeometry.pixelAspect(4f/3,640,480),1);
        for(float physical:new float[]{0,Float.NaN,Float.POSITIVE_INFINITY})near(ScreenGeometry.pixelAspect(physical,640,480),1);
        near(ScreenGeometry.pixelAspect(16f/9,0,480),1);near(ScreenGeometry.pixelAspect(16f/9,640,0),1);
        // Corrected squares stay physically square and fit inside the original icon bounds.
        for(float pixelAspect:new float[]{0.75f,1,1.125f,4f/3,2}){
            float x=ScreenGeometry.iconX(pixelAspect),y=ScreenGeometry.iconY(pixelAspect);
            near(pixelAspect*x/y,1);check(x>0&&x<=1&&y>0&&y<=1);
        }
        String profile=ScreenGeometry.describe("NEX-5R",true,0,640,480);
        check(profile.contains("rear LCD profile")&&profile.contains("pixel 1.333"));
        check(ScreenGeometry.describe("ILCE-6000",false,4f/3,640,480).contains("active display"));
        SettingsMenu menu=new SettingsMenu();menu.geometry(profile);
        check(menu.label(SettingsMenu.DISPLAY).equals("Display geometry")&&menu.value(SettingsMenu.DISPLAY,false,false).equals(profile));
        check(menu.label(SettingsMenu.DIALS).equals("Native dial preferences")&&menu.value(SettingsMenu.DIALS,false,false).equals("Not read yet"));
        System.out.println("PASS screen profiles: eight models, exact matching, active-output priority, conservative unknowns, 5R 0.75x width correction, square-pixel no-op, bounded physical-square icons, menu identification");
    }
}
