package org.paulyang.pmcalutlite;

/** Rear 3:2 starts at the top-left; EVF 3:2 and all 16:9 are vertically centred. */
final class LiveViewFit {
    static void into(float imageAspect,int viewWidth,int viewHeight,float pixelAspect,float[] bounds){
        into(imageAspect,viewWidth,viewHeight,pixelAspect,false,bounds);
    }
    static void into(float imageAspect,int viewWidth,int viewHeight,float pixelAspect,boolean finder,float[] bounds){
        bounds[0]=bounds[1]=0;
        bounds[2]=Math.max(0,viewWidth);bounds[3]=Math.max(0,viewHeight);
        if(imageAspect>0&&viewWidth>0&&viewHeight>0){
            bounds[2]=Math.min(viewWidth,viewHeight*imageAspect/pixelAspect);
            bounds[3]=bounds[2]*pixelAspect/imageAspect;
            // Picture dimensions can round the nominal 16:9 aspect slightly.
            if(Math.abs(imageAspect-16f/9)<0.01f){
                bounds[0]=(viewWidth-bounds[2])/2;bounds[1]=(viewHeight-bounds[3])/2;
                bounds[2]+=bounds[0];bounds[3]+=bounds[1];
            }else if(finder&&Math.abs(imageAspect-3f/2)<0.01f){
                bounds[1]=(viewHeight-bounds[3])/2;bounds[3]+=bounds[1];
            }
        }
    }
}
