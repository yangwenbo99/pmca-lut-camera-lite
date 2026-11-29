package org.paulyang.pmcalutlite;

public final class MenuTest {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    private static void route(MenuKeys keys,int key,int scan,int action,int repeat,boolean open,int expected){
        int actual=keys.route(key,scan,action,repeat,open);
        if(actual!=expected)throw new AssertionError("key="+key+" scan="+scan+" action="+action+" open="+open+" got="+actual+" expected="+expected);
    }
    private static void selectItem(SettingsMenu menu,int id){
        for(int row=0;row<menu.count();row++)if(menu.item(row)==id){menu.select(row);return;}
        throw new AssertionError("Missing item "+id+" in "+menu.title());
    }
    private static void visit(SettingsMenu menu,boolean[] seen){
        String title=menu.title();int count=menu.count();
        for(int row=0;row<count;row++){
            menu.select(row);seen[menu.selectedItem()]=true;
            check(menu.label(menu.selectedItem()).length()>0&&menu.value(menu.selectedItem(),false,false).length()>0);
            if(menu.enter()){visit(menu,seen);check(menu.back());check(menu.title().equals(title)&&menu.selected()==row);}
        }
    }
    public static void main(String[] args){
        check(ControlPanel.navigation(ControlPanel.STEP,MenuKeys.DOWN,true)==MenuKeys.RIGHT);
        check(ControlPanel.navigation(ControlPanel.STEP,MenuKeys.UP,true)==MenuKeys.LEFT);
        check(ControlPanel.navigation(ControlPanel.STEP,MenuKeys.DOWN,false)==MenuKeys.DOWN);
        check(ControlPanel.navigation(ControlPanel.LIST,MenuKeys.DOWN,true)==MenuKeys.DOWN);
        check(ControlPanel.navigation(ControlPanel.POINT,MenuKeys.DOWN,true)==ControlPanel.NEXT);
        check(ControlPanel.navigation(ControlPanel.POINT,MenuKeys.UP,true)==ControlPanel.PREVIOUS);
        check(ControlPanel.navigation(ControlPanel.POINT,MenuKeys.DOWN,false)==MenuKeys.DOWN);
        check(ControlPanel.navigation(ControlPanel.GRID,MenuKeys.DOWN,true)==ControlPanel.NEXT);
        SettingsMenu menu=new SettingsMenu();
        check(menu.root()&&menu.item(0)==SettingsMenu.EXIT&&menu.label(menu.item(0)).equals("Exit app"));
        check(!menu.back()&&!menu.enter());
        menu.textSize(120,true,true,false);check(menu.value(SettingsMenu.TEXT_SIZE,false,false).equals("120% / Saving to SD..."));
        check(menu.label(SettingsMenu.RENDERER).equals("UI renderer")&&menu.value(SettingsMenu.RENDERER,false,false).startsWith("Widgets"));
        check(menu.label(SettingsMenu.CLEAR).equals("Clear all caches")&&menu.label(SettingsMenu.ASSIGNMENTS).equals("Native button assignments"));
        menu.move(-1);check(menu.selected()==0&&menu.first()==0);
        menu.move(4);check(menu.selected()==4&&menu.first()==0);
        menu.move(1);check(menu.selected()==5&&menu.first()==5);
        menu.move(100);check(menu.selected()==menu.count()-1);
        int selection=menu.selected();menu.canvas=true;check(menu.selected()==selection);
        menu.move(-100);check(menu.selected()==0);
        boolean[] seen=new boolean[SettingsMenu.LIVE_KEY_BASE+AppConfig.LIVE_KEYS.length];visit(menu,seen);
        for(int id=0;id<=SettingsMenu.DISPLAY;id++)check(seen[id]);
        for(int id=SettingsMenu.SIZE_BASE;id<SettingsMenu.SIZE_BASE+6;id++)check(seen[id]);
        check(seen[SettingsMenu.MENU_SIZE]&&seen[SettingsMenu.ICON_SIZE]);
        check(seen[SettingsMenu.CACHE_PREVIEWS]&&menu.value(SettingsMenu.CACHE_PREVIEWS,false,false).contains("C0 S0 WB0"));
        check(seen[SettingsMenu.EXPORT_CAMERA_INFO]&&menu.value(SettingsMenu.EXPORT_CAMERA_INFO,false,false).contains("CAMERA.INF"));
        check(seen[SettingsMenu.SAVE_ORIGINAL]&&seen[SettingsMenu.SAVE_RAW]);
        check(seen[SettingsMenu.GALLERY_GRID]&&seen[SettingsMenu.GALLERY_OVERVIEW]);
        check(menu.value(SettingsMenu.GALLERY_GRID,false,false).startsWith("4 x 4"));
        menu.gallery(2,false,false);check(menu.value(SettingsMenu.GALLERY_GRID,false,false).startsWith("2 x 2")&&menu.value(SettingsMenu.GALLERY_OVERVIEW,false,false).startsWith("Off"));
        menu.gallery(2,false,true);check(menu.value(SettingsMenu.GALLERY_GRID,false,false).contains("retry"));
        menu.outputs(true,false,false);check(menu.value(7,false,false).equals("Graded + original JPEG"));
        menu.outputs(false,true,false);check(menu.value(SettingsMenu.SAVE_RAW,false,false).startsWith("On"));
        check(menu.value(SettingsMenu.SAVE_ORIGINAL,false,false).startsWith("Off"));
        // The picker opens at the applied value; navigation and cancellation never apply it.
        selectItem(menu,SettingsMenu.DISPLAY_CATEGORY);check(menu.enter());
        selectItem(menu,SettingsMenu.TEXT_SIZE);check(menu.enter());
        check(menu.chosenPercent()==120&&!menu.canChooseSize());
        menu.textSize(120,true,false,false);check(menu.canChooseSize());
        check(menu.value(menu.selectedItem(),false,false).startsWith("Current /"));
        menu.move(1);check(menu.chosenPercent()==140);
        check(menu.value(SettingsMenu.TEXT_SIZE,false,false).startsWith("120%"));
        check(menu.back()&&menu.selectedItem()==SettingsMenu.TEXT_SIZE);
        check(menu.enter()&&menu.chosenPercent()==120);
        menu.select(0);int chosen=menu.chosenPercent();check(chosen==80);check(menu.back());
        menu.textSize(chosen,true,true,false);check(!menu.canChooseSize());
        menu.textSize(chosen,true,false,true);check(menu.enter()&&menu.chosenPercent()==80&&menu.canChooseSize());
        check(menu.value(menu.selectedItem(),false,false).contains("retry"));
        menu.textSize(80,false,false,false);check(!menu.canChooseSize());
        menu.showRoot();check(menu.root()&&menu.selectedItem()==SettingsMenu.DISPLAY_CATEGORY);
        selectItem(menu,SettingsMenu.CONTROLS_CATEGORY);check(menu.enter());
        selectItem(menu,SettingsMenu.ASSIGNMENTS);check(menu.enter());
        check(menu.selected()==menu.count()-1);menu.select(0);
        menu.move(SettingsMenu.ROWS);check(menu.selected()==5&&menu.first()==5);
        selection=menu.selected();menu.canvas=false;check(menu.selected()==selection);
        check(menu.back()&&menu.selectedItem()==SettingsMenu.ASSIGNMENTS);
        check(menu.back()&&menu.selectedItem()==SettingsMenu.CONTROLS_CATEGORY);
        selectItem(menu,SettingsMenu.DISPLAY_CATEGORY);check(menu.enter());
        menu.scales(120,170,200,true,false,false);
        selectItem(menu,SettingsMenu.MENU_SIZE);check(menu.enter()&&menu.chosenPercent()==170&&menu.sizeKind()==1);
        menu.move(1);check(menu.chosenPercent()==200&&menu.first()==5);check(menu.back());
        selectItem(menu,SettingsMenu.ICON_SIZE);check(menu.enter()&&menu.chosenPercent()==200&&menu.sizeKind()==2);check(menu.back());
        selectItem(menu,SettingsMenu.TEXT_SIZE);check(menu.enter()&&menu.chosenPercent()==120&&menu.sizeKind()==0);

        menu.showRoot();selectItem(menu,SettingsMenu.LUT_CATEGORY);check(menu.enter());
        menu.preview(2,623,false);selectItem(menu,SettingsMenu.LIVE_MODE);check(menu.enter());
        check(menu.title().equals("Live view mode")&&menu.count()==3&&menu.chosenPreview()==2&&!menu.choosingPreviewKey());
        check(menu.value(menu.selectedItem(),false,false).startsWith("Current /"));
        menu.select(0);check(menu.chosenPreview()==0&&menu.value(SettingsMenu.LIVE_MODE,false,false).startsWith(AppConfig.LIVE_NAMES[2]));
        check(menu.back()&&menu.selectedItem()==SettingsMenu.LIVE_MODE&&menu.enter()&&menu.chosenPreview()==2);
        check(menu.back());selectItem(menu,SettingsMenu.LIVE_KEY);check(menu.enter());
        check(menu.title().equals("Live view toggle key")&&menu.choosingPreviewKey()&&menu.chosenPreview()==623);
        menu.select(5);check(menu.first()==5&&menu.chosenPreview()==513&&menu.label(menu.selectedItem()).equals("Soft key B"));
        check(menu.back()&&menu.selectedItem()==SettingsMenu.LIVE_KEY&&menu.enter()&&menu.chosenPreview()==623);
        menu.preview(2,623,true);check(menu.value(menu.selectedItem(),false,false).contains("retry"));
        menu.select(0);check(menu.chosenPreview()==0&&menu.label(menu.selectedItem()).equals("None"));
        check(menu.back()&&menu.back()&&menu.root());

        MenuKeys keys=new MenuKeys();
        route(keys,0,514,0,0,false,MenuKeys.OPEN);
        route(keys,0,514,0,1,true,MenuKeys.EAT);
        route(keys,0,514,1,0,true,MenuKeys.EAT);
        route(keys,0,514,0,0,true,MenuKeys.BACK);
        route(keys,0,514,0,1,true,MenuKeys.EAT);
        route(keys,0,514,1,0,true,MenuKeys.EAT);
        route(keys,0,103,0,0,true,MenuKeys.UP);
        route(keys,0,103,0,1,true,MenuKeys.UP);
        route(keys,0,103,1,0,true,MenuKeys.EAT);
        route(keys,22,106,0,0,true,MenuKeys.RIGHT);
        route(keys,22,106,1,0,true,MenuKeys.EAT);
        for(int scan:new int[]{522,525,528,635,648}){
            route(keys,0,scan,0,0,true,MenuKeys.DOWN);
            route(keys,scan,0,0,5,true,MenuKeys.DOWN);
            route(keys,0,scan,2,3,true,MenuKeys.DOWN);
            route(keys,0,scan,1,0,true,MenuKeys.EAT);
        }
        for(int scan:new int[]{523,526,529,634,649}){
            route(keys,0,scan,0,0,true,MenuKeys.UP);
            route(keys,scan,0,0,5,true,MenuKeys.UP);
            route(keys,0,scan,2,3,true,MenuKeys.UP);
            route(keys,0,scan,1,0,true,MenuKeys.EAT);
        }
        route(keys,523,525,0,0,true,MenuKeys.DOWN); // Physical scan wins over logical code.
        route(keys,525,523,0,0,true,MenuKeys.UP);
        // Rotary events can be pulses without key-up; they must not latch a held key.
        for(int scan:new int[]{522,523,525,526,528,529,634,635,648,649}){
            route(keys,0,scan,0,0,false,MenuKeys.PASS);
            route(keys,0,scan,2,3,false,MenuKeys.PASS);
        }
        route(keys,19,103,0,0,false,MenuKeys.PASS);
        route(keys,4,0,0,0,true,MenuKeys.BACK);
        route(keys,4,0,0,1,true,MenuKeys.EAT); // Holding Back cannot pop all levels.
        route(keys,4,0,1,0,false,MenuKeys.EAT); // Back release must not exit capture.
        route(keys,4,0,0,0,false,MenuKeys.PASS);
        keys=new MenuKeys();
        route(keys,23,232,0,0,true,MenuKeys.OK);
        route(keys,23,232,1,0,false,MenuKeys.EAT); // Touch-close with OK held.
        route(keys,23,232,0,0,false,MenuKeys.PASS);
        keys=new MenuKeys();
        route(keys,0,516,0,0,true,MenuKeys.CLOSE);
        route(keys,0,517,0,0,false,MenuKeys.EAT);
        route(keys,0,518,0,0,false,MenuKeys.EAT); // Same shutter press cannot take a shot.
        route(keys,0,518,0,1,false,MenuKeys.EAT);
        route(keys,0,774,0,0,false,MenuKeys.EAT);
        route(keys,0,772,0,0,false,MenuKeys.EAT);
        route(keys,0,516,0,0,false,MenuKeys.PASS);
        route(keys,0,518,0,0,false,MenuKeys.PASS); // Fresh shooting press is unaffected.
        keys=new MenuKeys();
        route(keys,80,0,0,0,true,MenuKeys.CLOSE);
        route(keys,27,0,0,0,false,MenuKeys.EAT);
        route(keys,80,0,1,0,false,MenuKeys.EAT);
        route(keys,27,0,1,0,false,MenuKeys.EAT);
        route(keys,27,0,0,0,false,MenuKeys.PASS);
        keys=new MenuKeys();
        route(keys,27,0,0,0,true,MenuKeys.EAT);
        route(keys,27,0,0,1,false,MenuKeys.EAT);
        route(keys,27,0,1,0,false,MenuKeys.EAT);
        route(keys,0,207,0,0,true,MenuKeys.EAT);
        route(keys,0,207,0,0,false,MenuKeys.PASS);

        MenuTiming timing=new MenuTiming();
        timing.input(0,1);timing.drawn(10,1000);check(timing.finish().contains("samples=0"));
        timing.start();timing.input(100,102);timing.drawn(110,5000);
        timing.input(200,201);timing.input(205,208);timing.drawn(220,9000);
        String summary=timing.finish();
        check(summary.contains("samples=2 coalesced=1")&&summary.contains("input_draw_ms=10,15,15"));
        check(summary.contains("queue_ms=2,3,3")&&summary.contains("draw_us=5,9,9"));
        timing.start();
        for(int i=0;i<300;i++){timing.input(i,i);timing.drawn(i+1,2000);}
        check(timing.finish().contains("samples=256 coalesced=0 overflow=44"));
        timing.start();timing.input(0,1);check(timing.finish().contains("pending=true"));
        timing.start();check(timing.finish().contains("samples=0 coalesced=0 overflow=0 pending=false"));
        System.out.println("PASS menu: category reachability/back selection, picker cancellation/confirmation/retry, pagination, renderer-independent selection, rotary scan/key pulses/repeats/MULTIPLE, held-input isolation, fresh shutter pass-through, bounded/coalesced timing samples");
    }
}
