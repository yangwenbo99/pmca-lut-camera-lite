package org.paulyang.pmcalutlite;

public final class GalleryGridTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        GalleryGrid grid=new GalleryGrid(3);
        check(grid.first(0)==0&&grid.first(8)==0&&grid.first(9)==9&&grid.first(27)==27);
        check(grid.move(4,28,MenuKeys.DOWN,1,false)==7);
        check(grid.move(4,28,MenuKeys.DOWN,1,true)==5);
        check(grid.move(4,28,MenuKeys.UP,1,false)==1);
        check(grid.move(8,28,MenuKeys.RIGHT,1,false)==9);
        check(grid.move(26,28,MenuKeys.DOWN,1,false)==27);
        check(grid.move(0,28,MenuKeys.LEFT,12,false)==0);
        check(grid.hit(9,28,600,300,0,0)==9&&grid.hit(9,28,600,300,599,299)==17);
        check(grid.hit(27,28,600,300,0,0)==27&&grid.hit(27,28,600,300,201,0)==-1);
        check(grid.hit(0,28,600,300,600,0)==-1&&grid.hit(0,28,600,300,-1,0)==-1);
        for(int size=2;size<=5;size++){
            GalleryGrid tiles=new GalleryGrid(size);int page=size*size;
            check(tiles.first(page-1)==0&&tiles.first(page)==page);
            check(tiles.move(0,100,MenuKeys.DOWN,1,false)==size&&tiles.move(size,100,MenuKeys.UP,1,false)==0);
            check(tiles.move(0,100,MenuKeys.DOWN,1,true)==1);
            check(tiles.hit(page,2*page,600,300,599,299)==2*page-1);
            check(tiles.hit(page,page+1,600,300,599,299)==-1);
        }
        for(int key:new int[]{638,532,533})check(GalleryGrid.shortcut(key,false,false,false)&&GalleryGrid.shortcut(key,false,true,true));
        check(GalleryGrid.shortcut(108,true,false,false));
        check(!GalleryGrid.shortcut(108,true,true,false)&&!GalleryGrid.shortcut(108,true,false,true)&&!GalleryGrid.shortcut(108,false,false,false));
        System.out.println("PASS gallery grid: row/rotary navigation, page and partial-page bounds, touch selection, A7II aliases and contextual 5R Down");
    }
}
