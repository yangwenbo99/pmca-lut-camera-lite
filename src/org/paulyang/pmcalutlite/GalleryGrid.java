package org.paulyang.pmcalutlite;

/** Square pages, with row navigation separate from rotary sequential selection. */
final class GalleryGrid {
    final int COLUMNS,ROWS,PAGE,CACHE;
    GalleryGrid(int size){COLUMNS=ROWS=size;PAGE=size*size;CACHE=2*PAGE;}
    int first(int selected){return selected/PAGE*PAGE;}
    int move(int selected,int count,int action,int steps,boolean rotary){
        int delta=action==MenuKeys.LEFT?-1:action==MenuKeys.RIGHT?1:action==MenuKeys.UP?-(rotary?1:COLUMNS):action==MenuKeys.DOWN?(rotary?1:COLUMNS):0;
        return Math.max(0,Math.min(count-1,selected+delta*steps));
    }
    static boolean shortcut(int physical,boolean legacy,boolean grid,boolean zoom){
        return legacy?physical==108&&!grid&&!zoom:physical==638||physical==532||physical==533;
    }
    int hit(int selected,int count,int width,int height,float x,float y){
        if(width<=0||height<=0||x<0||y<0||x>=width||y>=height)return -1;
        int index=first(selected)+(int)(y*ROWS/height)*COLUMNS+(int)(x*COLUMNS/width);
        return index<count?index:-1;
    }
}
