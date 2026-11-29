package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Same fixed rows, text sizes and controller for widgets and direct Canvas. */
final class SettingsView extends LinearLayout {
    interface Host {void closeMenu();void clearCaches();void exit();void refreshSettings();void changeTextSize(int kind,int percent);void toggleOutput(boolean raw);void galleryPreference(boolean grid);void previewPreference(boolean key,int value);void editControl(String key);void cancelCapture();void lutMenu(int command);void gallery();void calibration(boolean allStyles);void event(String name,String value);}
    private static final String HELP="Wheel/up/down: select   Left/right: page   OK: open";
    private final Host host;
    private final SettingsMenu menu=new SettingsMenu();
    private final MenuTiming timing=new MenuTiming();
    private final TextView title,message;
    private final FrameLayout body;
    private final Button back;
    private final TextView[] labels=new TextView[SettingsMenu.ROWS],values=new TextView[SettingsMenu.ROWS];
    private final View[] rows=new View[SettingsMenu.ROWS];
    private final CameraIcon[] icons=new CameraIcon[11];
    private final int[] rowIcons=new int[SettingsMenu.ROWS];
    private CanvasRows canvas;
    private boolean clearing,cacheReady;
    private int pressedRow=-1;
    private String stage="Starting";
    private float pixelAspect=1;
    private int menuPercent=100,iconPercent=100;
    SettingsView(Context context,Host host){
        super(context);this.host=host;setOrientation(VERTICAL);setBackgroundColor(Color.BLACK);
        for(int i=0;i<icons.length;i++)icons[i]=new CameraIcon(i);
        title=text(20);title.setGravity(Gravity.CENTER_VERTICAL);addView(title,new LayoutParams(-1,44));
        body=new FrameLayout(context);addView(body,new LayoutParams(-1,0,1));
        message=text(16);message.setGravity(Gravity.CENTER_VERTICAL);addView(message,new LayoutParams(-1,40));
        back=new Button(context);UiText.style(back,18);
        back.setFocusable(false);back.setOnClickListener(new OnClickListener(){public void onClick(View view){SettingsView.this.back();}});
        addView(back,new LayoutParams(-1,48));buildRows();refresh(-1,-1);
    }
    private TextView text(int size){
        TextView text=new TextView(getContext());UiText.style(text,size);UiText.scale(text,menuPercent);text.setTextColor(Color.WHITE);
        text.setSingleLine(true);text.setIncludeFontPadding(false);text.setPadding(12,0,12,0);return text;
    }
    void showMenu(){menu.showRoot();setVisibility(VISIBLE);message.setText(HELP);refresh(-1,-1);}
    void resumeMenu(){setVisibility(VISIBLE);refresh(-1,-1);}
    void back(){pressedRow=-1;if(menu.back()){message.setText(HELP);refresh(-1,-1);}else host.closeMenu();}
    void hideMenu(){pressedRow=-1;report("close");setVisibility(GONE);}
    void stage(String value){stage=value;updateTitle();}
    void snapshot(CameraSettings value){menu.snapshot(value);if(getVisibility()==VISIBLE)refresh(-1,-1);}
    void scales(int capture,int menus,int icons,boolean ready,boolean saving,boolean failed){
        menu.scales(capture,menus,icons,ready,saving,failed);
        boolean changed=menuPercent!=menus||iconPercent!=icons;menuPercent=menus;iconPercent=icons;
        if(changed){for(CameraIcon icon:this.icons)icon.size(AppConfig.pixels(24,icons));buildRows();UiText.scale(this,menus);}
        if(getVisibility()==VISIBLE)refresh(-1,-1);
    }
    void outputs(boolean original,boolean raw,boolean failed){menu.outputs(original,raw,failed);if(getVisibility()==VISIBLE)refresh(-1,-1);}
    void gallery(int grid,boolean overview,boolean failed){menu.gallery(grid,overview,failed);if(getVisibility()==VISIBLE)refresh(-1,-1);}
    void preview(int mode,int key,boolean failed){menu.preview(mode,key,failed);if(getVisibility()==VISIBLE)refresh(-1,-1);}
    void geometry(float aspect,String description){
        pixelAspect=aspect;menu.geometry(description);
        for(CameraIcon icon:icons)icon.pixelAspect(aspect);
        for(TextView label:labels)if(label!=null&&label.getCompoundDrawables()[0] instanceof CameraIcon)
            ((CameraIcon)label.getCompoundDrawables()[0]).pixelAspect(aspect);
        if(getVisibility()==VISIBLE)refresh(-1,-1);
    }
    void cacheState(boolean ready,boolean running){cacheReady=ready;clearing=running;if(getVisibility()==VISIBLE)refresh(-1,-1);}
    private void updateTitle(){
        String value=menu.title()+" / "+(menu.first()/SettingsMenu.ROWS+1)+" of "+
            ((menu.count()+SettingsMenu.ROWS-1)/SettingsMenu.ROWS)+" / "+stage;
        if(!value.contentEquals(title.getText()))title.setText(value);
        back.setText(menu.root()?"Back to capture  /  MENU or half-press":"Back one level  /  MENU: back  /  half-press: capture");
    }
    void action(int action,long eventTime,int steps){
        int old=menu.selected(),first=menu.first();
        timing.input(eventTime,SystemClock.uptimeMillis());
        steps=Math.max(1,Math.min(menu.count(),steps));
        if(action==MenuKeys.UP)menu.move(-steps);
        else if(action==MenuKeys.DOWN)menu.move(steps);
        else if(action==MenuKeys.LEFT)menu.move(-SettingsMenu.ROWS);
        else if(action==MenuKeys.RIGHT)menu.move(SettingsMenu.ROWS);
        else if(action==MenuKeys.BACK){back();return;}
        else if(action==MenuKeys.OK){activate();return;}
        if(!HELP.contentEquals(message.getText()))message.setText(HELP);
        refresh(old,first);
    }
    private void tap(int row,long eventTime){
        int index=menu.first()+row;if(index>=menu.count())return;
        timing.input(eventTime,SystemClock.uptimeMillis());menu.select(index);activate();
    }
    private boolean touch(int row,MotionEvent event){
        if(event.getAction()==MotionEvent.ACTION_DOWN)pressedRow=row;
        else if(event.getAction()==MotionEvent.ACTION_CANCEL)pressedRow=-1;
        else if(event.getAction()==MotionEvent.ACTION_UP){
            int pressed=pressedRow;pressedRow=-1;
            if(row>=0&&row==pressed)tap(row,event.getEventTime());
        }
        return true;
    }
    private void activate(){
        int id=menu.selectedItem(),percent=menu.chosenPercent();
        int preview=menu.chosenPreview();
        if(preview>=0){
            if(!menu.canChooseSize()){message.setText("Wait for the SD config operation to finish.");refresh(-1,-1);return;}
            boolean key=menu.choosingPreviewKey();menu.back();host.previewPreference(key,preview);message.setText(HELP);refresh(-1,-1);return;
        }
        if(percent!=0){
            if(!menu.canChooseSize()){message.setText("Wait for the SD config operation to finish.");refresh(-1,-1);return;}
            int kind=menu.sizeKind();menu.back();host.changeTextSize(kind,percent);message.setText("Size selected: "+percent+"%");refresh(-1,-1);return;
        }
        if(menu.enter()){
            pressedRow=-1;if(id==SettingsMenu.ASSIGNMENTS)host.refreshSettings();
            message.setText(id==SettingsMenu.LIVE_MODE||id==SettingsMenu.LIVE_KEY?"Select an option, then OK to save. Back cancels.":id==SettingsMenu.TEXT_SIZE?"Select a size, then OK to save. Back cancels.":HELP);refresh(-1,-1);return;
        }
        if(id>=SettingsMenu.BASELINE_DETAIL&&id<SettingsMenu.BASELINE_DETAIL+9){message.setText(menu.value(id,false,false));return;}
        if(id==SettingsMenu.DISPLAY){message.setText("Pixel aspect: physical width/height of one UI pixel.");refresh(-1,-1);return;}
        String control=SettingsMenu.control(id);if(control!=null){host.editControl(control);return;}
        switch(id){
            case SettingsMenu.CALIBRATION:case SettingsMenu.CALIBRATION_ALL:host.calibration(id==SettingsMenu.CALIBRATION_ALL);return;
            case SettingsMenu.GALLERY_GRID:case SettingsMenu.GALLERY_OVERVIEW:
                if(menu.canChooseSize())host.galleryPreference(id==SettingsMenu.GALLERY_GRID);break;
            case 17:host.gallery();return;
            case 7:message.setText("Use Save original JPEG or Save RAW below; both Off saves graded JPEG only.");break;
            case SettingsMenu.SAVE_ORIGINAL:case SettingsMenu.SAVE_RAW:
                if(menu.canChooseSize())host.toggleOutput(id==SettingsMenu.SAVE_RAW);
                else message.setText("Wait for the SD config operation to finish.");break;
            case 4:case 5:host.lutMenu(id==5?LutMenu.ALL:LutMenu.RESCAN);return;
            case SettingsMenu.CACHE_PREVIEWS:host.lutMenu(LutMenu.FIT_ALL);return;
            case SettingsMenu.EXPORT_CAMERA_INFO:host.lutMenu(LutMenu.EXPORT_INFO);return;
            case 15:host.refreshSettings();message.setText("Guidelines follow the native camera's grid setting. DISP hides or shows overlays.");break;
            case SettingsMenu.RENDERER:
                boolean measuring=timing.enabled();report("switch");menu.canvas=!menu.canvas;buildRows();
                if(measuring)timing.start();message.setText("Renderer changed; selection and menu content retained.");break;
            case SettingsMenu.TIMING:
                if(timing.enabled()){report("stop");message.setText("Timings logged to LUTLITE/DIAG/TEST0.TXT");}
                else{timing.start();message.setText("Timing on: navigate, then stop or close to log.");}break;
            case SettingsMenu.CLEAR:
                if(!cacheReady){message.setText("Cache clearing is available after camera setup.");break;}
                if(!clearing)host.clearCaches();message.setText("Cache clearing runs in the background.");break;
            case SettingsMenu.EXIT:host.exit();return;
            case SettingsMenu.REFRESH:host.refreshSettings();message.setText("Refreshing on camera worker when idle.");break;
            case SettingsMenu.CANCEL_CAPTURE:host.cancelCapture();message.setText("Cancellation requested; waiting for camera acknowledgement.");break;
            default:message.setText(id>=SettingsMenu.BINDINGS?"Read-only assignment; no function applied.":menu.placeholder());break;
        }
        refresh(-1,-1);
    }
    private void report(String reason){
        if(timing.enabled())host.event("menu_timing","renderer="+(menu.canvas?"canvas":"widgets")+" reason="+reason+" "+timing.finish());
    }
    private void buildRows(){
        body.removeAllViews();canvas=null;
        if(menu.canvas){canvas=new CanvasRows();body.addView(canvas,new FrameLayout.LayoutParams(-1,-1));return;}
        LinearLayout list=new LinearLayout(getContext());list.setOrientation(VERTICAL);
        for(int i=0;i<SettingsMenu.ROWS;i++){
            final int row=i;rowIcons[i]=-1;LinearLayout item=new LinearLayout(getContext());item.setOrientation(VERTICAL);item.setFocusable(false);
            labels[i]=text(20);labels[i].setGravity(Gravity.BOTTOM);values[i]=text(16);values[i].setGravity(Gravity.TOP);values[i].setTextColor(0xffbbbbbb);
            item.addView(labels[i],new LayoutParams(-1,0,1));item.addView(values[i],new LayoutParams(-1,0,1));
            item.setOnTouchListener(new OnTouchListener(){public boolean onTouch(View view,MotionEvent event){
                boolean inside=event.getX()>=0&&event.getX()<view.getWidth()&&event.getY()>=0&&event.getY()<view.getHeight();
                return touch(inside?row:-1,event);
            }});
            rows[i]=item;list.addView(item,new LayoutParams(-1,0,1));
        }
        body.addView(list,new FrameLayout.LayoutParams(-1,-1));
    }
    private void refresh(int old,int oldFirst){
        if(oldFirst!=menu.first())updateTitle();
        if(canvas!=null){
            if(oldFirst==menu.first()&&old>=0){canvas.dirty(old-menu.first());canvas.dirty(menu.selected()-menu.first());}
            else canvas.invalidate();
            return;
        }
        for(int row=0;row<SettingsMenu.ROWS;row++){
            int index=menu.first()+row;
            if(oldFirst==menu.first()&&index!=old&&index!=menu.selected())continue;
            if(oldFirst!=menu.first()){
                labels[row].setText(index<menu.count()?menu.label(menu.item(index)):"");
                int icon=index<menu.count()?CameraIcon.menu(menu.item(index)):-1;
                if(rowIcons[row]!=icon){
                    CameraIcon drawable=icon<0?null:new CameraIcon(icon);if(drawable!=null){drawable.pixelAspect(pixelAspect);drawable.size(AppConfig.pixels(24,iconPercent));}
                    labels[row].setCompoundDrawables(drawable,null,null,null);rowIcons[row]=icon;
                }
                labels[row].setCompoundDrawablePadding(8);
                values[row].setText(index<menu.count()?value(index):"");
            }
            rows[row].setBackgroundColor(index==menu.selected()?0xff444444:Color.BLACK);
        }
    }
    private String value(int index){int id=menu.item(index);return id==SettingsMenu.CLEAR&&!cacheReady?"Available after camera setup":menu.value(id,timing.enabled(),clearing);}
    @Override protected void dispatchDraw(Canvas output){
        if(!timing.enabled()){super.dispatchDraw(output);return;}
        long begin=System.nanoTime();super.dispatchDraw(output);
        timing.drawn(SystemClock.uptimeMillis(),System.nanoTime()-begin);
    }
    private final class CanvasRows extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private float labelDescent,valueAscent;
        CanvasRows(){super(SettingsView.this.getContext());paint.setTextSize(AppConfig.pixels(20,menuPercent));labelDescent=paint.descent();paint.setTextSize(AppConfig.pixels(16,menuPercent));valueAscent=paint.ascent();}
        void dirty(int row){invalidate(0,row*getHeight()/SettingsMenu.ROWS,getWidth(),(row+1)*getHeight()/SettingsMenu.ROWS+1);}
        @Override protected void onDraw(Canvas output){
            for(int row=0;row<SettingsMenu.ROWS;row++){
                int top=row*getHeight()/SettingsMenu.ROWS,bottom=(row+1)*getHeight()/SettingsMenu.ROWS,index=menu.first()+row;
                paint.setColor(index==menu.selected()?0xff444444:Color.BLACK);output.drawRect(0,top,getWidth(),bottom,paint);
                if(index>=menu.count())continue;
                float middle=(top+bottom)/2f;paint.setColor(Color.WHITE);paint.setTextSize(AppConfig.pixels(20,menuPercent));
                int size=AppConfig.pixels(24,iconPercent);
                CameraIcon icon=icons[CameraIcon.menu(menu.item(index))];output.save();output.translate(12,middle-size);icon.draw(output);output.restore();
                output.drawText(menu.label(menu.item(index)),20+size,middle-labelDescent,paint);
                paint.setColor(0xffbbbbbb);paint.setTextSize(AppConfig.pixels(16,menuPercent));
                output.drawText(value(index),12,middle-valueAscent,paint);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent event){
            boolean inside=event.getY()>=0&&event.getY()<getHeight()&&event.getX()>=0&&event.getX()<getWidth();
            return touch(inside?(int)(event.getY()*SettingsMenu.ROWS/getHeight()):-1,event);
        }
    }
}
