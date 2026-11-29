package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.Color;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

/** Developer tool. The capture screen retains its button-free layout. */
final class CalibrationView extends LinearLayout {
    interface Host {void start();void stop();void close();void exit();}
    private final Host host;
    private final TextView text;
    private final Button action,exit;
    private final MenuKeys keys=new MenuKeys();
    private boolean started,running;
    private int selected;
    private long exitAt;
    private String statusText="";
    private final Runnable idleExit=new Runnable(){public void run(){
        if(exitAt==0)return;
        long remaining=exitAt-SystemClock.elapsedRealtime();
        if(remaining<=0){dispose();host.exit();return;}
        text.setText(statusText+"\nExit app in "+((remaining+999)/1000)+" s.\nAny input cancels auto-exit; MENU: back to capture.");
        postDelayed(this,1000);
    }};
    CalibrationView(Context context,int percent,boolean allStyles,Host host){
        super(context);this.host=host;setOrientation(VERTICAL);setBackgroundColor(Color.BLACK);
        text=new TextView(context);text.setTextColor(Color.WHITE);UiText.style(text,18);text.setPadding(12,8,12,8);
        text.setText((allStyles?"All 13 Creative Styles / one setup\nNo need to match the earlier run's lighting.\n":"Original six-style calibration\n")+
            "Tripod; steady lighting; chart fills most of frame.\nSet M, fixed ISO / WB, MF, sRGB, JPEG Fine.\nPicture Profile OFF. JPEG only; Save RAW disabled.\n"+
            (allStyles?"Up to 365 JPEGs; roughly 43 min on A7 II.\n":"Up to 158 ungraded JPEGs.\n")+
            "No time cap; settings restored at end.\nAuto-exit 60 s after completion unless you interact.\nOK: start / MENU: back.");
        ScrollView scroll=new ScrollView(context);scroll.addView(text);addView(scroll,new LayoutParams(-1,0,1));
        action=new Button(context);UiText.style(action,18);action.setText("Start calibration / OK");action.setFocusable(false);
        action.setOnClickListener(new OnClickListener(){public void onClick(View v){activate();}});addView(action,new LayoutParams(-1,48));
        exit=new Button(context);UiText.style(exit,18);exit.setText("Exit app");exit.setFocusable(false);
        exit.setOnClickListener(new OnClickListener(){public void onClick(View v){dispose();CalibrationView.this.host.exit();}});addView(exit,new LayoutParams(-1,48));
        UiText.scale(this,percent);buttons();
    }
    private void activate(){
        cancelExit();
        if(running){text.setText("Stopping after the current save; restoring settings...");host.stop();}
        else if(started)host.close();
        else{started=running=true;text.setText("Checking camera settings...");buttons();host.start();}
    }
    private void buttons(){
        action.setText((selected==0?"> ":"")+(running?"Stop calibration":started?"Back to capture":"Start calibration"));
        exit.setText((selected==1?"> ":"")+"Exit app");
    }
    void status(String value,boolean busy,boolean complete){
        dispose();running=busy;statusText=value;text.setText(value);buttons();
        if(complete&&!busy){exitAt=SystemClock.elapsedRealtime()+60000;idleExit.run();}
    }
    void dispose(){exitAt=0;removeCallbacks(idleExit);}
    private void cancelExit(){if(exitAt!=0){dispose();text.setText(statusText+"\nAuto-exit cancelled. MENU: back to capture.");}}
    @Override protected void onDetachedFromWindow(){dispose();super.onDetachedFromWindow();}
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(event.getAction()==MotionEvent.ACTION_DOWN)cancelExit();
        return super.dispatchTouchEvent(event);
    }
    boolean key(int physical,int androidKey,int event,int repeat){
        cancelExit();
        int command=keys.route(androidKey,physical,event,repeat,true);
        if(command==MenuKeys.BACK){if(running)activate();else host.close();}
        else if(command==MenuKeys.OK){if(selected==0)activate();else host.exit();}
        else if(command==MenuKeys.UP||command==MenuKeys.DOWN||command==MenuKeys.LEFT||command==MenuKeys.RIGHT){selected=1-selected;buttons();}
        return true;
    }
}
