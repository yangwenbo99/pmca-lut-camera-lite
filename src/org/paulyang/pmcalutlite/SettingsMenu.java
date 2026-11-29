package org.paulyang.pmcalutlite;

/** Shared, camera-independent content and selection for both menu renderers. */
final class SettingsMenu {
    static final int ROWS=5,EXIT=0,TEXT_SIZE=1,RENDERER=2,TIMING=3,MODE=8,EXPOSURE=9,ISO=10,WB=11,FOCUS=12,
        METERING=14,ASSIGNMENTS=16,CLEAR=20,REFRESH=21,BINDINGS=22;
    static final int DIALS=BINDINGS+NativeBindings.KEYS.length,DISPLAY=DIALS+1;
    static final int MENU_SIZE=69,ICON_SIZE=70;
    static final int SAVE_ORIGINAL=71,SAVE_RAW=72;
    static final int GALLERY_GRID=73,GALLERY_OVERVIEW=74;
    static final int CALIBRATION=75;
    static final int CALIBRATION_ALL=77;
    static final int CACHE_PREVIEWS=78;
    static final int PREVIEW_BASELINE=79,BASELINE_DETAIL=80;
    static final int EXPORT_CAMERA_INFO=89;
    private static final String[] BASELINE_KEYS={"color-mode","contrast","saturation","light-balance-for-white-balance","color-compensation-for-white-balance"};
    static final int LIVE_MODE=6,LIVE_KEY=76;
    static final int LIVE_MODE_BASE=120,LIVE_KEY_BASE=130;
    static final int APERTURE=60,SHUTTER=61,EV=62,FOCUS_AREA=63,FOCUS_POINT=64,FACE=65,FLASH=66,FLASH_EV=67,CANCEL_CAPTURE=68;
    static final int CAPTURE_CATEGORY=100,LUT_CATEGORY=101,DISPLAY_CATEGORY=102,CONTROLS_CATEGORY=103,TOOLS_CATEGORY=104,SIZE_BASE=110;
    private static final int ROOT=0,CAPTURE_PAGE=1,LUT_PAGE=2,DISPLAY_PAGE=3,CONTROLS_PAGE=4,SIZE_PAGE=6,BINDINGS_PAGE=7,EXPOSURE_PAGE=8,LIVE_MODE_PAGE=9,LIVE_KEY_PAGE=10;
    private static final String[] TITLES={"Settings","Capture & focus","LUT & output","Display","Native controls","Tools","Capture text size","Button assignments","Exposure adjustment","Live view mode","Live view toggle key","Style preview baseline"};
    private static final int[][] PAGES={
        {EXIT,CAPTURE_CATEGORY,LUT_CATEGORY,DISPLAY_CATEGORY,CONTROLS_CATEGORY,TOOLS_CATEGORY},
        {MODE,EXPOSURE,ISO,WB,FOCUS,FOCUS_AREA,FOCUS_POINT,FACE,13,METERING,FLASH,FLASH_EV,REFRESH,CANCEL_CAPTURE},
        {4,PREVIEW_BASELINE,LIVE_MODE,CACHE_PREVIEWS,EXPORT_CAMERA_INFO,5,CLEAR,LIVE_KEY,7,SAVE_ORIGINAL,SAVE_RAW,17},
        {TEXT_SIZE,MENU_SIZE,ICON_SIZE,15,DISPLAY,GALLERY_GRID,GALLERY_OVERVIEW},
        {ASSIGNMENTS,DIALS,REFRESH},
        {CALIBRATION_ALL,CALIBRATION,CLEAR,RENDERER,TIMING,19,18},
        {SIZE_BASE,SIZE_BASE+1,SIZE_BASE+2,SIZE_BASE+3,SIZE_BASE+4,SIZE_BASE+5},
        bindingItems(),
        {APERTURE,SHUTTER,EV},
        options(LIVE_MODE_BASE,AppConfig.LIVE_NAMES.length),
        options(LIVE_KEY_BASE,AppConfig.LIVE_KEYS.length),
        options(BASELINE_DETAIL,9)
    };
    private static int[] options(int base,int count){int[] ids=new int[count];for(int i=0;i<count;i++)ids[i]=base+i;return ids;}
    private static int[] bindingItems(){int[] ids=new int[NativeBindings.KEYS.length];for(int i=0;i<ids.length;i++)ids[i]=BINDINGS+i;return ids;}
    private static final String[][] ITEMS={
        {"Exit app","Finish pending save, then return to native camera"},
        {"Capture text size",""},
        {"UI renderer",""},{"Measure menu UI",""},
        {"LUT selection","Browse SD LUTs / built-in slay Neon"},
        {"Cache all LUTs","Reuse valid binaries; generate missing or stale caches"},
        {"Live view mode",""},
        {"Save mode","Use the original JPEG and RAW toggles"},
        {"Exposure mode","Camera setting"},
        {"Shutter / aperture / EV","OK: open adjustments"},
        {"ISO","Camera setting"},
        {"White balance","Camera setting"},
        {"Focus mode","Camera setting"},
        {"Focus magnifier","Native magnifier / ring follows camera preferences"},
        {"Metering","Camera setting"},
        {"Native guidelines","Follows the camera's grid setting"},
        {"Native button assignments","Placeholder"},
        {"Review / gallery","Browse DCIM JPEGs / PLAY also opens gallery"},
        {"Other app preferences","Placeholder"},
        {"Export logs","Placeholder"},
        {"Clear all caches","Available"},
        {"Refresh camera readback","Read only / camera worker"}
    };
    private int page;
    private final int[] selections=new int[PAGES.length];
    private CameraSettings snapshot;
    private String geometry="Waiting for display";
    private String textSize="Loading SD config...";
    private final int[] percents={100,100,100};
    private int sizeKind;
    private boolean configReady,configSaving,configFailed;
    private boolean saveOriginal,saveRaw,outputFailed;
    private int liveMode,liveKey;private boolean liveFailed;
    void preview(int mode,int key,boolean failed){liveMode=mode;liveKey=key;liveFailed=failed;}
    private int galleryGrid=4;private boolean galleryOverview=true,galleryFailed;
    void gallery(int grid,boolean overview,boolean failed){galleryGrid=grid;galleryOverview=overview;galleryFailed=failed;}
    void outputs(boolean original,boolean raw,boolean failed){saveOriginal=original;saveRaw=raw;outputFailed=failed;}
    void snapshot(CameraSettings value){snapshot=value;}
    void geometry(String value){geometry=value;}
    void textSize(int percent,boolean ready,boolean saving,boolean failed){
        percents[0]=percent;configReady=ready;configSaving=saving;configFailed=failed;
        textSize=!ready?"Loading SD config...":percent+"% / "+(saving?"Saving to SD...":failed?"Not saved / select size to retry":"OK: select size");
    }
    void scales(int capture,int menu,int icon,boolean ready,boolean saving,boolean failed){textSize(capture,ready,saving,failed);percents[1]=menu;percents[2]=icon;}
    int sizeKind(){return sizeKind;}
    boolean canvas;
    int selected(){return selections[page];}
    int first(){return selected()/ROWS*ROWS;}
    int count(){return PAGES[page].length;}
    int item(int row){return PAGES[page][row];}
    int selectedItem(){return item(selected());}
    String title(){return page==SIZE_PAGE?label(sizeKind==0?TEXT_SIZE:sizeKind==1?MENU_SIZE:ICON_SIZE):TITLES[page];}
    boolean root(){return page==ROOT;}
    void showRoot(){page=ROOT;}
    void select(int index){selections[page]=Math.max(0,Math.min(count()-1,index));}
    void move(int step){select(selected()+step);}
    boolean canChooseSize(){return configReady&&!configSaving;}
    int chosenPercent(){return page==SIZE_PAGE?AppConfig.PERCENTS[selected()]:0;}
    int chosenPreview(){return page==LIVE_MODE_PAGE?selected():page==LIVE_KEY_PAGE?AppConfig.LIVE_KEYS[selected()]:-1;}
    boolean choosingPreviewKey(){return page==LIVE_KEY_PAGE;}
    boolean enter(){
        int id=selectedItem();
        if(id>=CAPTURE_CATEGORY&&id<=TOOLS_CATEGORY){page=id-CAPTURE_CATEGORY+1;return true;}
        if(id==TEXT_SIZE||id==MENU_SIZE||id==ICON_SIZE){
            sizeKind=id==TEXT_SIZE?0:id==MENU_SIZE?1:2;page=SIZE_PAGE;
            for(int i=0;i<AppConfig.PERCENTS.length;i++)if(AppConfig.PERCENTS[i]==percents[sizeKind])select(i);return true;
        }
        if(id==ASSIGNMENTS){page=BINDINGS_PAGE;return true;}
        if(id==PREVIEW_BASELINE){page=11;return true;}
        if(id==EXPOSURE){page=EXPOSURE_PAGE;return true;}
        if(id==LIVE_MODE||id==LIVE_KEY){page=id==LIVE_MODE?LIVE_MODE_PAGE:LIVE_KEY_PAGE;select(id==LIVE_MODE?liveMode:AppConfig.liveKeyIndex(liveKey));return true;}
        return false;
    }
    boolean back(){
        if(root())return false;
        page=page==SIZE_PAGE?DISPLAY_PAGE:page==BINDINGS_PAGE?CONTROLS_PAGE:page==EXPOSURE_PAGE?CAPTURE_PAGE:page==LIVE_MODE_PAGE||page==LIVE_KEY_PAGE||page==11?LUT_PAGE:ROOT;return true;
    }
    static String control(int id){
        switch(id){
            case MODE:return "scene-mode";case APERTURE:return "aperture";case SHUTTER:return "shutter";case EV:return "ev";
            case ISO:return "iso-sensitivity";case WB:return "whitebalance";case FOCUS:return "focus-mode";
            case FOCUS_AREA:return "focus-area-type";case FOCUS_POINT:return "focus-point";case FACE:return "face-detection-mode";
            case METERING:return "metering-mode";case FLASH:return "flash-mode";case FLASH_EV:return "flash-compensation";case 13:return "magnifier";
            default:return null;
        }
    }
    String label(int index){
        if(index==EXPORT_CAMERA_INFO)return "Export camera info";
        if(index==PREVIEW_BASELINE)return baselineMatches()?"Style preview baseline":"Style preview warning";
        if(index>=BASELINE_DETAIL&&index<BASELINE_DETAIL+9)return new String[]{"Creative Style","Contrast","Saturation","WB A-B offset","WB G-M offset","When settings differ","Capture settings","Auto white balance / exposure","Matrix/gamma preview"}[index-BASELINE_DETAIL];
        if(index==CACHE_PREVIEWS)return "Cache all preview fits";
        if(index>=LIVE_KEY_BASE)return AppConfig.LIVE_KEY_NAMES[index-LIVE_KEY_BASE];
        if(index>=LIVE_MODE_BASE)return AppConfig.LIVE_NAMES[index-LIVE_MODE_BASE];
        if(index==LIVE_KEY)return "Live view toggle key";
        if(index==CALIBRATION)return "Calibrate original six styles";
        if(index==CALIBRATION_ALL)return "Calibrate all styles";
        if(index==GALLERY_GRID)return "Gallery tiles";if(index==GALLERY_OVERVIEW)return "Zoom position overview";
        if(index==SAVE_ORIGINAL)return "Save original JPEG";if(index==SAVE_RAW)return "Save RAW";
        if(index==MENU_SIZE)return "Menu text size";if(index==ICON_SIZE)return "Icon size";
        if(index>=SIZE_BASE)return AppConfig.PERCENTS[index-SIZE_BASE]+"%";
        if(index>=CAPTURE_CATEGORY)return TITLES[index-CAPTURE_CATEGORY+1];
        if(index>=APERTURE)return new String[]{"Aperture","Shutter speed","Exposure compensation","Focus area","AF point","Face priority","Flash mode","Flash compensation","Cancel pending capture"}[index-APERTURE];
        return index<BINDINGS?ITEMS[index][0]:index==DISPLAY?"Display geometry":index==DIALS?"Native dial preferences":NativeBindings.LABELS[index-BINDINGS];
    }
    String value(int index,boolean measuring,boolean clearing){
        if(index==EXPORT_CAMERA_INFO)return "For PC cache builder / LUTLITE/CONFIG/CAMERA.INF";
        if(index==PREVIEW_BASELINE)return (snapshot==null?"Readback pending":baselineMatches()?"Standard / all offsets zero":"Expected Standard / C0 S0 WB0")+" / OK: details";
        if(index>=BASELINE_DETAIL&&index<BASELINE_DETAIL+9){
            int row=index-BASELINE_DETAIL;
            if(row<5){String current=snapshot==null?"--":snapshot.raw(BASELINE_KEYS[row]);return (baselineMatches(row)?"OK: ":"Warning: ")+current+" / expected "+(row==0?"standard":"0");}
            return new String[]{"Preview may differ from the saved LUT image","Your settings are kept; no automatic normalization","Allowed / changes do not require new fits","Cached per LUT / no Standard baseline required"}[row-5];
        }
        if(index==CACHE_PREVIEWS)return "All LUTs / Standard, C0 S0 WB0 + matrix/gamma";
        if(index>=LIVE_MODE_BASE){
            if(!configReady)return "Loading SD config...";
            if(configSaving)return "Saving to SD...";
            boolean current=index>=LIVE_KEY_BASE?AppConfig.LIVE_KEYS[index-LIVE_KEY_BASE]==liveKey:index-LIVE_MODE_BASE==liveMode;
            return (current?"Current / ":"")+(current&&liveFailed?"Not saved / OK: retry":"OK: apply and save to SD");
        }
        if(index==LIVE_MODE||index==LIVE_KEY)return !configReady?"Loading SD config...":
            (index==LIVE_MODE?AppConfig.LIVE_NAMES[liveMode]:AppConfig.LIVE_KEY_NAMES[AppConfig.liveKeyIndex(liveKey)])+" / "+(liveFailed?"Not saved / select again to retry":"OK: select");
        if(index==CALIBRATION)return "Original six-style design / up to 158 JPEGs";
        if(index==CALIBRATION_ALL)return "All 13 A7 II styles / one setup / up to 365 JPEGs";
        if(index==GALLERY_GRID||index==GALLERY_OVERVIEW)return !configReady?"Loading SD config...":
            (index==GALLERY_GRID?galleryGrid+" x "+galleryGrid:galleryOverview?"On":"Off")+" / "+(galleryFailed?"Not saved / OK: retry":index==GALLERY_GRID?"OK: cycle 2, 3, 4, 5":"OK: toggle / gallery C1");
        if(index==7)return saveOriginal?"Graded + original JPEG":saveRaw?"Graded JPEG + RAW":"Graded JPEG only";
        if(index==SAVE_ORIGINAL||index==SAVE_RAW)return !configReady?"Loading SD config...":
            ((index==SAVE_ORIGINAL?saveOriginal:saveRaw)?"On":"Off")+" / "+(configSaving?"Saving to SD...":outputFailed?"Not saved / OK: retry":"OK: toggle / one extra format");
        if(index>=SIZE_BASE){
            if(!canChooseSize())return textSize;
            if(AppConfig.PERCENTS[index-SIZE_BASE]==percents[sizeKind])return configFailed?"Current / Not saved / OK: retry":"Current / OK: apply and save to SD";
            return "OK: apply and save to SD";
        }
        if(index>=CAPTURE_CATEGORY)return "OK: open category";
        if(index==MENU_SIZE||index==ICON_SIZE)return !configReady?"Loading SD config...":percents[index==MENU_SIZE?1:2]+"% / "+(configSaving?"Saving to SD...":configFailed?"Not saved / select size to retry":"OK: select size");
        if(index==CANCEL_CAPTURE)return "Request cancellation before exposure / await acknowledgement";
        if(index>=APERTURE){
            if(snapshot==null)return "Not read yet";
            if(index==APERTURE)return snapshot.aperture();if(index==SHUTTER)return snapshot.shutter();if(index==EV)return snapshot.ev();
            if(index==FOCUS_POINT)return snapshot.raw("focus-point-x")+", "+snapshot.raw("focus-point-y");
            return snapshot.raw(control(index))+" / OK: edit";
        }
        if(index==TEXT_SIZE)return textSize;
        if(index==15){
            String grid=snapshot==null?"--":snapshot.raw("grid-line");
            return "0".equals(grid)?"Off / camera setting":"1".equals(grid)?"Rule of thirds / camera setting":
                "2".equals(grid)?"Square / camera setting":"3".equals(grid)?"Diagonal + square / camera setting":"Native grid setting unavailable";
        }
        if(index==RENDERER)return canvas?"Canvas / press OK to switch":"Widgets / press OK to switch";
        if(index==TIMING)return measuring?"On / press OK to stop and log":"Off / optional comparison timings";
        if(index==CLEAR)return clearing?"Clearing...":"Remove compiled LUT and preview-fit caches";
        if(index==DISPLAY)return geometry;
        if(index>=BINDINGS)return snapshot==null?"Not read yet":index==DIALS?snapshot.dials:snapshot.binding(index-BINDINGS);
        if(index==ASSIGNMENTS)return "Read only / OK to view native assignments";
        if(index==MODE)return snapshot==null?"Not read yet":snapshot.mode()+" / mode dial or editor";
        if(index==EXPOSURE)return snapshot==null?"Not read yet":snapshot.shutter()+"  "+snapshot.aperture()+"  "+snapshot.ev();
        if(index==ISO)return snapshot==null?"Not read yet":snapshot.iso()+" / OK: edit";
        if(index==WB)return snapshot==null?"Not read yet":snapshot.raw("whitebalance")+" / OK: edit";
        if(index==FOCUS)return snapshot==null?"Not read yet":snapshot.raw("focus-mode")+" / "+snapshot.raw("af-mode");
        if(index==METERING)return snapshot==null?"Not read yet":snapshot.raw("metering-mode")+" / OK: edit";
        return ITEMS[index][1];
    }
    String placeholder(){return label(selectedItem())+": not implemented yet.";}
    private boolean baselineMatches(){for(int i=0;i<5;i++)if(!baselineMatches(i))return false;return true;}
    private boolean baselineMatches(int row){
        if(snapshot==null)return false;String value=snapshot.raw(BASELINE_KEYS[row]);
        if(row==0)return "standard".equals(value);
        try{return Integer.parseInt(value)==0;}catch(NumberFormatException e){return false;}
    }
}
