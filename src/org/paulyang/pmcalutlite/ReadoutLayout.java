package org.paulyang.pmcalutlite;

/** Physical aspect wins; legacy API 0/1 has no display query and uses a right-rail default. */
final class ReadoutLayout {
    static boolean right(boolean legacy,float physicalAspect,int width,int height){
        if(physicalAspect>0&&!Float.isInfinite(physicalAspect))return physicalAspect>=1.6f;
        if(legacy)return true;
        return width>0&&height>0&&(float)width/height>=1.6f;
    }
}
