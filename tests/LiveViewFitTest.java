package org.paulyang.pmcalutlite;

public final class LiveViewFitTest {
    static void close(float actual,float expected){if(Math.abs(actual-expected)>0.001f)throw new AssertionError(actual+" != "+expected);}
    static void bounds(float aspect,int w,int h,float pixel,float right,float bottom){
        bounds(aspect,w,h,pixel,0,0,right,bottom);
    }
    static void bounds(float aspect,int w,int h,float pixel,float left,float top,float right,float bottom){
        float[] b=new float[4];LiveViewFit.into(aspect,w,h,pixel,b);
        close(b[0],left);close(b[1],top);close(b[2],right);close(b[3],bottom);
    }
    public static void main(String[] args){
        // A7 II: 3:2 is top-left, but 16:9 has equal top and bottom margins.
        bounds(3f/2,640,480,1,640,1280f/3);
        bounds(16f/9,640,480,1,0,60,640,420);
        bounds(6000f/3376,640,480,1,0,59.94667f,640,420.05333f);
        bounds(16f/9,960,480,1,53.33333f,0,906.66667f,480);
        bounds(4f/3,640,480,1,640,480);
        // Wide physical LCD pixels: 3:2 leaves only a right margin.
        bounds(3f/2,640,480,4f/3,540,480);
        bounds(16f/9,640,480,4f/3,640,480);
        bounds(1,640,480,1,480,480);
        bounds(3f/2,960,540,1,810,540);
        bounds(0,640,480,1,640,480);
        bounds(3f/2,0,0,1,0,0);
        // Coordinate zero and thirds must refer to the image, not the black margin.
        float[] b=new float[4];LiveViewFit.into(3f/2,640,480,1,b);
        close(b[1]+(0+1000)*(b[3]-b[1])/2000,640f/3);
        close(b[1]+(b[3]-b[1])/3,1280f/9);
        LiveViewFit.into(3f/2,640,480,4f/3,b);
        close(b[0]+(0+1000)*(b[2]-b[0])/2000,270);
        close(b[0]+(b[2]-b[0])*2/3,360);
        LiveViewFit.into(16f/9,640,480,1,b);
        close(b[1]+(0+1000)*(b[3]-b[1])/2000,240);
        close(b[1]+(b[3]-b[1])/3,180);
        LiveViewFit.into(3f/2,640,480,1,b);close(b[0],0);close(b[1],0);close(b[3],1280f/3);
        LiveViewFit.into(3f/2,640,480,1,true,b);close(b[0],0);close(b[1],80f/3);close(b[3],1360f/3);
        close((b[1]+b[3])/2,240); // AF zero follows the EVF image centre.
        LiveViewFit.into(6000f/4000,640,480,1,false,b);close(b[1],0); // Same aspect, LCD again.
        System.out.println("PASS live-view bounds: top-left 3:2, centred 16:9, rounded dimensions, aspect changes, physical pixels, AF centre and grid thirds");
    }
}
