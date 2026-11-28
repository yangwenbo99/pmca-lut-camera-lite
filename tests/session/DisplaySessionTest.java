package org.paulyang.pmcalutlite;

import android.os.Handler;
import android.os.HandlerThread;
import com.sony.scalar.hardware.avio.DisplayManager;
import com.sony.scalar.sysutil.didep.Gpelibrary;
import java.util.concurrent.*;

public final class DisplaySessionTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void run(Handler ui,final Runnable action)throws Exception{
        final CountDownLatch done=new CountDownLatch(1);final Throwable[] failure={null};
        ui.post(new Runnable(){public void run(){try{action.run();}catch(Throwable e){failure[0]=e;}finally{done.countDown();}}});
        check(done.await(3,TimeUnit.SECONDS));if(failure[0]!=null)throw new AssertionError(failure[0]);
    }
    public static void main(String[] args)throws Exception{
        HandlerThread thread=new HandlerThread("lite-ui");thread.start();final Handler ui=new Handler(thread.getLooper());
        final DisplaySession[] session={null};final int[] aspects={0};final float[] lastAspect={0};
        final boolean[] finder={false};
        try{
            run(ui,new Runnable(){public void run(){
                session[0]=new DisplaySession(ui,new DisplaySession.Listener(){
                    public void output(float value,boolean evf){DisplayManager.ui();lastAspect[0]=value;finder[0]=evf;aspects[0]++;}
                    public void event(String name,String detail){DisplayManager.ui();}
                });
                // A failing vendor graphics API must be irrelevant to the plain
                // 5R path, including show/close calls during capture and teardown.
                DisplayManager.failRead=true;Gpelibrary.failAcquire=true;
                try{session[0].open(false);session[0].show();session[0].close();session[0].open(false);session[0].close();}
                catch(Exception e){throw new AssertionError(e);}
                check(DisplayManager.opens==0&&Gpelibrary.acquires==0&&Gpelibrary.releases==0&&aspects[0]==0);
                check(Gpelibrary.current==Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444);
                DisplayManager.failRead=false;Gpelibrary.failAcquire=false;
                // Legacy startup stays plain, but photographs can request 8-bit
                // graphics without opening/rerouting DisplayManager.
                try{session[0].open(false);}catch(Exception e){throw new AssertionError(e);}
                session[0].image(true);check(DisplayManager.opens==0&&Gpelibrary.current==Gpelibrary.GS_FRAMEBUFFER_TYPE.ABGR8888);
                Gpelibrary.current=Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444;session[0].show();
                check(Gpelibrary.current==Gpelibrary.GS_FRAMEBUFFER_TYPE.ABGR8888);
                session[0].image(false);check(Gpelibrary.current==Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444);
                // A setter that applies and then throws still owns restoration.
                Gpelibrary.failAcquire=true;session[0].image(true);session[0].close();Gpelibrary.failAcquire=false;
                check(Gpelibrary.current==Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444&&DisplayManager.opens==0);
                session[0].image(true);check(Gpelibrary.current==Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444); // Closed delivery ignored.
                Gpelibrary.releases=0;
                try{session[0].open(true);session[0].open(true);}catch(Exception e){throw new AssertionError(e);}
            }});
            final DisplayManager first=DisplayManager.latest;check(DisplayManager.opens==1&&first.shows==1&&aspects[0]==1&&lastAspect[0]==4f/3);
            run(ui,new Runnable(){public void run(){
                Gpelibrary.current=Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444;session[0].image(true);
                check(Gpelibrary.current==Gpelibrary.GS_FRAMEBUFFER_TYPE.ABGR8888);
                Gpelibrary.current=Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444;
            }});
            // Firmware callback from a non-UI thread must marshal all graphics work onto UI.
            first.callback.changed();run(ui,new Runnable(){public void run(){check(aspects[0]==2&&first.shows==2&&Gpelibrary.current==Gpelibrary.GS_FRAMEBUFFER_TYPE.ABGR8888);}});
            run(ui,new Runnable(){public void run(){first.callback.changed();session[0].close();session[0].close();}});
            run(ui,new Runnable(){public void run(){check(aspects[0]==2&&first.finishes==1&&first.unregisters==1);}});
            check(Gpelibrary.current==Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444&&Gpelibrary.releases==1);
            // An event belonging to the old display cannot affect a new instance.
            run(ui,new Runnable(){public void run(){try{session[0].open(true);}catch(Exception e){throw new AssertionError(e);}first.callback.changed();}});
            run(ui,new Runnable(){public void run(){check(aspects[0]==3);session[0].close();}});
            // Failed setup, including a setter that applied before throwing, restores precision.
            for(final boolean precisionFailure:new boolean[]{false,true}){
                run(ui,new Runnable(){public void run(){
                    DisplayManager.failRead=!precisionFailure;Gpelibrary.failAcquire=precisionFailure;
                    try{session[0].open(true);throw new AssertionError("setup should fail");}catch(Exception expected){}
                    check(DisplayManager.latest.finishes==1&&Gpelibrary.current==Gpelibrary.GS_FRAMEBUFFER_TYPE.RGBA4444);
                    session[0].close();DisplayManager.failRead=false;Gpelibrary.failAcquire=false;
                }});
            }
            run(ui,new Runnable(){public void run(){try{session[0].open(true);}catch(Exception e){throw new AssertionError(e);}}});
            for(final int aspect:new int[]{DisplayManager.ASPECT_RATIO_16_9,DisplayManager.ASPECT_RATIO_4_3,999}){
                run(ui,new Runnable(){public void run(){DisplayManager.reportedAspect=aspect;DisplayManager.latest.callback.changed();}});
                run(ui,new Runnable(){public void run(){check(lastAspect[0]==(aspect==999?0:aspect==DisplayManager.ASPECT_RATIO_16_9?16f/9:4f/3));}});
            }
            run(ui,new Runnable(){public void run(){DisplayManager.device="DEVICE_ID_NONE";DisplayManager.latest.callback.changed();}});
            run(ui,new Runnable(){public void run(){check(lastAspect[0]==0&&!finder[0]);DisplayManager.device="DEVICE_ID_FINDER";DisplayManager.reportedAspect=DisplayManager.ASPECT_RATIO_4_3;DisplayManager.latest.callback.changed();}});
            run(ui,new Runnable(){public void run(){check(lastAspect[0]==4f/3&&finder[0]);DisplayManager.device="DEVICE_ID_PANEL";DisplayManager.latest.callback.changed();}});
            run(ui,new Runnable(){public void run(){check(lastAspect[0]==4f/3&&!finder[0]);DisplayManager.device="DEVICE_ID_FINDER";DisplayManager.latest.callback.changed();}});
            run(ui,new Runnable(){public void run(){check(finder[0]);DisplayManager.failRead=true;DisplayManager.latest.callback.changed();}});
            run(ui,new Runnable(){public void run(){check(lastAspect[0]==0&&!finder[0]);session[0].close();DisplayManager.failRead=false;DisplayManager.device="DEVICE_ID_PANEL";}});
            System.out.println("PASS actual display owner: plain legacy startup, image-only precision/restoration, post-capture precision refresh, modern UI-thread calls, output changes, stale events and partial setup cleanup");
        }finally{thread.quit();}
    }
}
