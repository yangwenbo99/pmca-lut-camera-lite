package org.paulyang.pmcalutlite;

/** Fit-relative preview zoom; pan is normalized to the available image overhang. */
final class GalleryTransform {
    float zoom=1,x,y;
    void reset(){zoom=1;x=y=0;}
    void zoom(int steps){zoom=Math.max(1,Math.min(8,zoom*(float)Math.pow(1.25,Math.max(-12,Math.min(12,steps)))));if(zoom==1)x=y=0;}
    void pan(int dx,int dy){x=Math.max(-1,Math.min(1,x+dx*0.2f));y=Math.max(-1,Math.min(1,y+dy*0.2f));}
    void into(int imageWidth,int imageHeight,int width,int height,float pixelAspect,float[] bounds){
        ReviewFit.into(imageWidth,imageHeight,width,height,pixelAspect,bounds);
        float w=(bounds[2]-bounds[0])*zoom,h=(bounds[3]-bounds[1])*zoom;
        float cx=width/2f-x*Math.max(0,(w-width)/2),cy=height/2f-y*Math.max(0,(h-height)/2);
        bounds[0]=cx-w/2;bounds[1]=cy-h/2;bounds[2]=cx+w/2;bounds[3]=cy+h/2;
    }
}
