package org.paulyang.pmcalutlite;

/** Visible oriented image fractions mapped to an outward-rounded JPEG region. */
final class GalleryRegion {
    final int left,top,right,bottom,sample;
    final float[] bounds;
    GalleryRegion(int width,int height,int orientation,float[] visible,int screenWidth,int screenHeight){
        float[] raw=map(visible,orientation==6?8:orientation==8?6:orientation);
        left=Math.max(0,Math.min(width-1,(int)Math.floor(raw[0]*width)));
        top=Math.max(0,Math.min(height-1,(int)Math.floor(raw[1]*height)));
        right=Math.max(left+1,Math.min(width,(int)Math.ceil(raw[2]*width)));
        bottom=Math.max(top+1,Math.min(height,(int)Math.ceil(raw[3]*height)));
        bounds=map(new float[]{(float)left/width,(float)top/height,(float)right/width,(float)bottom/height},orientation);
        int w=right-left,h=bottom-top,s=1;
        int targetW=orientation>=5?screenHeight:screenWidth,targetH=orientation>=5?screenWidth:screenHeight;
        while(w/(s*2)>=Math.max(1,targetW)&&h/(s*2)>=Math.max(1,targetH))s*=2;
        while((w+s-1)/s>1920||(h+s-1)/s>1920||(long)((w+s-1)/s)*((h+s-1)/s)>2073600)s*=2;
        sample=s;
    }
    private static float[] map(float[] b,int orientation){
        float l=b[0],t=b[1],r=b[2],d=b[3];
        switch(orientation){
            case 2:return new float[]{1-r,t,1-l,d};
            case 3:return new float[]{1-r,1-d,1-l,1-t};
            case 4:return new float[]{l,1-d,r,1-t};
            case 5:return new float[]{t,l,d,r};
            case 6:return new float[]{1-d,l,1-t,r};
            case 7:return new float[]{1-d,1-r,1-t,1-l};
            case 8:return new float[]{t,1-r,d,1-l};
            default:return new float[]{l,t,r,d};
        }
    }
}
