package org.paulyang.pmcalutlite;

import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.sysutil.ScalarInput;
import com.sony.scalar.sysutil.ScalarProperties;
import com.sony.scalar.sysutil.didep.Settings;
import java.util.concurrent.CountDownLatch;

public final class ViewfinderTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        for(String platform:new String[]{"1.1","2.10"})run(platform);
        System.out.println("PASS native AF/grid: initial tables, copied callbacks, focused indexes, container rejection, lock/failure/clear, native grid values, unsupported settings, physical mode dial");
    }
    static void run(String platform)throws Exception{
        ScalarProperties.platform=platform;ScalarProperties.modeDial=true;CameraEx.controlsFixture=true;ScalarInput.available=true;
        ScalarInput.logical.clear();ScalarInput.status.clear();Settings.grid=1;
        CameraSessionTest.Listener l=new CameraSessionTest.Listener();CameraSession s=CameraSessionTest.start(l);l.shotsReady.take();
        CameraEx ex=CameraEx.latest;
        try{
            ShootingControlsTest.barrier(s);
            check(l.viewfinder.grid==1&&l.viewfinder.guides.length==1&&l.viewfinder.aspect>1.3f);
            check(java.util.Arrays.equals(l.viewfinder.guides[0],new int[]{-900,-900,900,900})&&l.viewfinder.locked.length==0);
            java.util.List<int[]> separated=new java.util.ArrayList<int[]>();
            separated.add(new int[]{-500,-400,-100,0});separated.add(new int[]{-500,10,-100,400});
            separated.add(new int[]{0,0,2500,2500});
            check(java.util.Arrays.equals(ViewfinderState.outer(separated).get(0),new int[]{-500,-400,-100,400}));
            CountDownLatch release=ShootingControlsTest.stall(s);
            CameraEx.FocusAreaInfos info=new CameraEx.FocusAreaInfos("multi",new CameraEx.FocusAreaRectInfo(8,-500,-400,-300,-200));
            ex.afArea.onFocusArea(info);info.rectInfos[0].rect.left=900;
            ex.afStart.onAutoFocusStart();int[] indexes={8};ex.afDone.onAutoFocusDone(1,indexes);indexes[0]=99;
            release.countDown();ShootingControlsTest.barrier(s);
            check(l.viewfinder.status==2&&l.viewfinder.locked.length==1&&l.viewfinder.locked[0][0]==-500);
            ViewfinderState previous=l.viewfinder;
            ex.afDone.onAutoFocusDone(2,null);ShootingControlsTest.barrier(s);check(l.viewfinder.status==3&&l.viewfinder.locked.length==0&&previous.locked[0][0]==-500);
            ex.afDone.onAutoFocusDone(0,null);ShootingControlsTest.barrier(s);check(l.viewfinder.status==0);
            for(int grid:new int[]{0,1,2,3,42}){
                Settings.grid=grid;s.modeControl(538);ShootingControlsTest.barrier(s);check(l.viewfinder.grid==(grid==42?-1:grid));
            }
            s.modeControl(540);ShootingControlsTest.barrier(s);check(ex.camera.actual.get("scene-mode").equals("manual-exposure"));
            s.editControl("magnifier",81);ShootingControlsTest.panel(l,81,ControlPanel.CLOSED);
            s.modeControl(538);ShootingControlsTest.barrier(s);check(ex.magnified==0&&ex.camera.actual.get("scene-mode").equals("shutter-speed"));
            ex.afArea.onFocusArea(new CameraEx.FocusAreaInfos("multi",new CameraEx.FocusAreaRectInfo(0,-1000,-1000,1000,1000),new CameraEx.FocusAreaRectInfo(9,0,0,2500,2500)));
            ex.afStart.onAutoFocusStart();ex.afDone.onAutoFocusDone(4,new int[]{0,9});ShootingControlsTest.barrier(s);check(l.viewfinder.locked.length==0);
            ex.camera.actual.set("focus-area-type","flex-spot");ex.camera.actual.set("focus-point-x","200");ex.camera.actual.set("focus-point-y","100");
            s.modeControl(538);ShootingControlsTest.barrier(s);
            ex.afArea.onFocusArea(new CameraEx.FocusAreaInfos("flex-spot",new CameraEx.FocusAreaRectInfo(0,-1000,-1000,1000,1000),new CameraEx.FocusAreaRectInfo(1,2000,2000,2100,2100)));
            ex.afDone.onAutoFocusDone(1,new int[]{0,1});ShootingControlsTest.barrier(s);
            check(l.viewfinder.guides.length==1&&l.viewfinder.guides[0][0]==120&&l.viewfinder.guides[0][1]==20&&l.viewfinder.locked.length==0);
            // A valid but static template must never override the confirmed point.
            ex.afArea.onFocusArea(new CameraEx.FocusAreaInfos("flex-spot",new CameraEx.FocusAreaRectInfo(1,-80,-80,80,80)));
            ShootingControlsTest.barrier(s);check(l.viewfinder.guides[0][0]==120&&l.viewfinder.guides[0][1]==20);
            ex.camera.actual.set("focus-point-x","421");ex.camera.actual.set("focus-point-y","403");s.modeControl(538);
            ShootingControlsTest.barrier(s);check(l.viewfinder.guides[0][0]==341&&l.viewfinder.guides[0][1]==323);
            ex.camera.actual.set("focus-mode","manual");s.modeControl(538);ShootingControlsTest.barrier(s);
            check(l.viewfinder.guides.length==0&&l.viewfinder.locked.length==0&&l.viewfinder.status==0);
        }finally{s.close();CameraSessionTest.await(l.closed);}
        check(ex.camera.actual.get("scene-mode").equals("shutter-speed"));
        ScalarProperties.modeDial=false;CameraEx.controlsFixture=false;ScalarInput.available=false;Settings.grid=0;
    }
}
