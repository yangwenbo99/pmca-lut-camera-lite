package org.paulyang.pmcalutlite;

/** Explicit pixel bounds, independent of BitmapDrawable density and ImageView matrices. */
final class ReviewFit {
    static void into(int imageWidth,int imageHeight,int viewWidth,int viewHeight,float pixelAspect,float[] bounds){
        if(imageWidth<=0||imageHeight<=0||viewWidth<=0||viewHeight<=0){
            for(int i=0;i<4;i++)bounds[i]=0;return;
        }
        float scale=Math.min(viewWidth*pixelAspect/imageWidth,(float)viewHeight/imageHeight);
        float width=imageWidth*scale/pixelAspect,height=imageHeight*scale;
        bounds[0]=(viewWidth-width)/2;bounds[1]=(viewHeight-height)/2;
        bounds[2]=bounds[0]+width;bounds[3]=bounds[1]+height;
    }
}
