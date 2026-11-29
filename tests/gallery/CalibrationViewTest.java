package org.paulyang.pmcalutlite;

import android.content.Context;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

/** Real calibration view: completion-only idle exit, user input and lifecycle cancellation. */
public final class CalibrationViewTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static final class Host implements CalibrationView.Host {
        int starts,stops,closes,exits;
        public void start(){starts++;}
        public void stop(){stops++;}
        public void close(){closes++;}
        public void exit(){exits++;}
    }
    static void advance(long ms){SystemClock.testNow+=ms;View.runDue();}
    static CalibrationView start(Host host){
        CalibrationView view=new CalibrationView(new Context(),100,true,host);
        view.key(232,23,0,0);view.key(232,23,1,0);check(host.starts==1);return view;
    }
    static String text(CalibrationView view){return ((TextView)((ScrollView)view.children.get(0)).child).getText().toString();}
    public static void main(String[] args){
        SystemClock.testNow=0;
        Host host=new Host();CalibrationView view=start(host);
        view.status("Saving final JPEG",true,false);advance(120000);check(host.exits==0);
        view.status("365 / 365 saved; settings restored",false,true);
        check(text(view).contains("60 s"));advance(59000);check(host.exits==0&&text(view).contains("1 s"));
        advance(1000);check(host.exits==1);advance(120000);check(host.exits==1);
        for(int input=0;input<6;input++){
            host=new Host();view=start(host);view.status("Complete",false,true);advance(30000);
            if(input==0)view.key(649,0,2,3); // rotary MULTIPLE
            if(input==1)view.key(516,80,0,0); // shutter
            if(input==2)view.key(999,0,0,0); // unassigned key still counts as input
            if(input==3)view.dispatchTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN,20,20));
            if(input==4)view.key(514,82,0,0); // leave calibration menu
            if(input==5)view.children.get(1).performClick(); // touch/accessibility Back button
            advance(120000);check(host.exits==0);
            if(input>=4)check(host.closes==1);else check(text(view).contains("cancelled"));
            view.dispose();
        }
        for(int finish=0;finish<4;finish++){
            host=new Host();view=start(host);
            if(finish==0){view.key(514,82,0,0);check(host.stops==1);view.status("Stopped / 10 saved",false,false);}
            if(finish==1)view.status("Restoration failed",true,false);
            if(finish==2){view.status("Complete",false,true);view.dispose();} // Activity closing/pause
            if(finish==3){view.status("Complete",false,true);view.onDetachedFromWindow();}
            advance(120000);check(host.exits==0);view.dispose();
        }
        host=new Host();view=start(host);view.status("Complete",false,true);view.children.get(2).performClick();
        advance(120000);check(host.exits==1);
        System.out.println("PASS calibration UI: 60-second completion-only exit, final-save/restore wait, keys/rotary/touch cancellation, Back, explicit Exit, pause and detach cleanup");
    }
}
