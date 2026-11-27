package org.paulyang.pmcalutlite;

public final class ReviewFitTest {
    private static void close(float actual,float expected){if(Math.abs(actual-expected)>0.001f)throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){
        float[] bounds=new float[4];
        ReviewFit.into(300,199,640,352,1,bounds);
        close(bounds[1],0);close(bounds[3],352);close(bounds[2]-bounds[0],300f*352/199);
        for(int[] image:new int[][]{{300,199},{300,200},{100,200},{1,1}}){
            for(int[] view:new int[][]{{640,272},{640,352},{320,160}})for(float aspect:new float[]{1,4f/3}){
                ReviewFit.into(image[0],image[1],view[0],view[1],aspect,bounds);
                if(bounds[0]<-0.001||bounds[1]<-0.001||bounds[2]>view[0]+0.001||bounds[3]>view[1]+0.001)
                    throw new AssertionError("image would be cropped");
                float w=bounds[2]-bounds[0],h=bounds[3]-bounds[1];
                close(w*aspect/h,(float)image[0]/image[1]);
                close(bounds[0]+bounds[2],view[0]);close(bounds[1]+bounds[3],view[1]);
                if(Math.abs(w-view[0])>0.001&&Math.abs(h-view[1])>0.001)throw new AssertionError("image not fitted to available space");
            }
        }
        ReviewFit.into(300,199,0,0,1,bounds);for(float value:bounds)close(value,0);
        System.out.println("PASS explicit review bounds: 5R review area, portrait/landscape, physical aspect correction, no crop, centred fit");
    }
}
