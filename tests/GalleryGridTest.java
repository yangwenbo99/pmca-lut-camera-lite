package org.paulyang.pmcalutlite;

public final class GalleryGridTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        check(GalleryGrid.first(0)==0&&GalleryGrid.first(8)==0&&GalleryGrid.first(9)==9&&GalleryGrid.first(27)==27);
        check(GalleryGrid.move(4,28,MenuKeys.DOWN,1,false)==7);
        check(GalleryGrid.move(4,28,MenuKeys.DOWN,1,true)==5);
        check(GalleryGrid.move(4,28,MenuKeys.UP,1,false)==1);
        check(GalleryGrid.move(8,28,MenuKeys.RIGHT,1,false)==9);
        check(GalleryGrid.move(26,28,MenuKeys.DOWN,1,false)==27);
        check(GalleryGrid.move(0,28,MenuKeys.LEFT,12,false)==0);
        check(GalleryGrid.hit(9,28,600,300,0,0)==9&&GalleryGrid.hit(9,28,600,300,599,299)==17);
        check(GalleryGrid.hit(27,28,600,300,0,0)==27&&GalleryGrid.hit(27,28,600,300,201,0)==-1);
        check(GalleryGrid.hit(0,28,600,300,600,0)==-1&&GalleryGrid.hit(0,28,600,300,-1,0)==-1);
        for(int key:new int[]{638,532,533})check(GalleryGrid.shortcut(key,false,false,false)&&GalleryGrid.shortcut(key,false,true,true));
        check(GalleryGrid.shortcut(108,true,false,false));
        check(!GalleryGrid.shortcut(108,true,true,false)&&!GalleryGrid.shortcut(108,true,false,true)&&!GalleryGrid.shortcut(108,false,false,false));
        System.out.println("PASS gallery grid: row/rotary navigation, page and partial-page bounds, touch selection, A7II aliases and contextual 5R Down");
    }
}
