package org.paulyang.pmcalutlite;

import java.util.Locale;

/** Rear-LCD specifications, not a list of device-verified Android stretch factors.
 * Sources and the legacy rear-LCD assumption are recorded in docs/SCREEN_GEOMETRY.md. */
final class ScreenGeometry {
    static float panelAspect(String model){
        if(model==null)return 0;
        String name=model.trim().toUpperCase(Locale.US).replace("-","");
        if(name.equals("NEX5R")||name.equals("NEX5T")||name.equals("NEX6")||
            name.equals("ILCE5000")||name.equals("ILCE5100")||name.equals("ILCE6000")||
            name.equals("ILCE6300")||name.equals("ILCE6500"))return 16f/9;
        return 0;
    }
    static float aspect(String model,boolean legacy,float reported){
        if(reported>0&&!Float.isInfinite(reported))return reported;
        // Modern output can be EVF/HDMI: an unavailable query is not evidence for rear LCD.
        return legacy?panelAspect(model):0;
    }
    static float pixelAspect(float physical,int width,int height){
        if(!(physical>0)||Float.isInfinite(physical)||width<=0||height<=0)return 1;
        return physical*height/width;
    }
    static float iconX(float pixelAspect){return 1/Math.max(1,pixelAspect);}
    static float iconY(float pixelAspect){return Math.min(1,pixelAspect);}
    static String describe(String model,boolean legacy,float reported,int width,int height){
        float physical=aspect(model,legacy,reported);
        String source=reported>0&&!Float.isInfinite(reported)?"active display":physical>0?"rear LCD profile":"aspect unknown";
        return (model==null?"Unknown model":model)+" / "+source+" / "+width+"x"+height+
            String.format(Locale.US," / pixel %.3f",pixelAspect(physical,width,height));
    }
}
