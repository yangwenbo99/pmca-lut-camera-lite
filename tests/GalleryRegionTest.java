package org.paulyang.pmcalutlite;

public final class GalleryRegionTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        // Distinct edges reveal mirror/quarter-turn mistakes; expected raw rectangles.
        float[] visible={.125f,.25f,.5f,.75f};
        int[][] expected={{1000,1000,4000,3000},{4000,1000,7000,3000},{4000,1000,7000,3000},
            {1000,1000,4000,3000},{2000,500,6000,2000},{2000,2000,6000,3500},
            {2000,2000,6000,3500},{2000,500,6000,2000}};
        // Asymmetric vertical bounds also distinguish 1/4, 2/3, 5/8 and 6/7.
        float[] asymmetric={.125f,.125f,.5f,.75f};
        int[][] corners={{1000,500,4000,3000},{4000,500,7000,3000},{4000,1000,7000,3500},
            {1000,1000,4000,3500},{1000,500,6000,2000},{1000,2000,6000,3500},
            {2000,2000,7000,3500},{2000,500,7000,2000}};
        for(int o=1;o<=8;o++){
            for(int fixture=0;fixture<2;fixture++){
                float[] v=fixture==0?visible:asymmetric;int[] e=fixture==0?expected[o-1]:corners[o-1];
                GalleryRegion r=new GalleryRegion(8000,4000,o,v,640,400);
                check(r.left==e[0]&&r.top==e[1]&&r.right==e[2]&&r.bottom==e[3]);
                for(int i=0;i<4;i++)check(Math.abs(r.bounds[i]-v[i])<.00001f);
            }
            for(float x:new float[]{0,.137f,.8f})for(float y:new float[]{0,.213f,.8f}){
                float[] v={x,y,x+.2f,y+.2f};GalleryRegion r=new GalleryRegion(6001,4003,o,v,640,400);
                check(r.left>=0&&r.top>=0&&r.right<=6001&&r.bottom<=4003);
                check(r.bounds[0]<=v[0]+.000001f&&r.bounds[1]<=v[1]+.000001f&&r.bounds[2]>=v[2]-.000001f&&r.bounds[3]>=v[3]-.000001f);
                for(int i=0;i<4;i++)check(Math.abs(r.bounds[i]-v[i])<.0003f);
            }
        }
        GalleryRegion fit=new GalleryRegion(6000,4000,1,new float[]{0,0,1,1},600,400);
        GalleryRegion zoom=new GalleryRegion(6000,4000,1,new float[]{.45f,.45f,.55f,.55f},600,400);
        check(fit.sample==8&&zoom.sample==1); // Source-pixel detail rather than preview upscaling.
        GalleryRegion huge=new GalleryRegion(60000,40000,6,new float[]{0,0,1,1},8000,8000);
        int w=(huge.right-huge.left+huge.sample-1)/huge.sample,h=(huge.bottom-huge.top+huge.sample-1)/huge.sample;
        check(w<=1920&&h<=1920&&(long)w*h<=2073600);
        System.out.println("PASS JPEG regions: eight EXIF crop mappings, fractional outward rounding, edge pans, source-pixel zoom and decode memory caps");
    }
}
