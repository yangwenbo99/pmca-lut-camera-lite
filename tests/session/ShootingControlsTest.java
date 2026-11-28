package org.paulyang.pmcalutlite;

import android.os.Handler;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.sysutil.ScalarInput;
import com.sony.scalar.sysutil.ScalarProperties;
import com.sony.scalar.sysutil.didep.Settings;
import java.util.concurrent.*;

/** Real controller/adapter/session, with protocol and native-RPC doubles. */
public final class ShootingControlsTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void barrier(CameraSession session)throws Exception{
        java.lang.reflect.Field field=CameraSession.class.getDeclaredField("work");field.setAccessible(true);
        final CountDownLatch done=new CountDownLatch(1);((Handler)field.get(session)).post(new Runnable(){public void run(){done.countDown();}});
        check(done.await(3,TimeUnit.SECONDS));
    }
    static ControlPanel panel(CameraSessionTest.Listener listener,int token,int kind)throws Exception{
        ControlPanel p=listener.panels.poll(3,TimeUnit.SECONDS);check(p!=null&&p.token==token&&p.kind==kind);return p;
    }
    static CountDownLatch stall(CameraSession session)throws Exception{
        java.lang.reflect.Field field=CameraSession.class.getDeclaredField("work");field.setAccessible(true);
        final CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);
        ((Handler)field.get(session)).post(new Runnable(){public void run(){entered.countDown();try{check(release.await(3,TimeUnit.SECONDS));}catch(InterruptedException e){throw new AssertionError(e);}}});
        CameraSessionTest.await(entered);return release;
    }
    static void rapid(CameraSession s,CameraSessionTest.Listener l,CameraEx ex)throws Exception{
        ScalarInput.logical.put(522,1042);ScalarInput.logical.put(523,1042);
        CountDownLatch release=stall(s);int writes=ex.camera.isoWrites;
        for(int i=0;i<1000;i++){s.control(522,i%2,1,7);s.controlRelease(522);}
        s.control(523,0,1,7);release.countDown();barrier(s);
        check(ex.camera.actual.get("iso-sensitivity").equals("400")&&l.panels.isEmpty());
        check(ex.camera.isoWrites-writes==2); // Saturate once, then reverse one detent.
        s.control(523,0,3,7);barrier(s);check(ex.camera.actual.get("iso-sensitivity").equals("0"));
        release=stall(s);s.control(622,0,1,8);s.control(622,0,1,8);release.countDown();barrier(s);
        panel(l,8,ControlPanel.LIST);check(l.panels.isEmpty());s.dismissEditor(8);panel(l,8,ControlPanel.CLOSED);
        s.editControl("aperture",9);panel(l,9,ControlPanel.STEP);
        release=stall(s);int reads=ex.camera.reads;
        for(int i=0;i<40;i++)s.editorAction(9,MenuKeys.RIGHT,1,-1);
        s.editorAction(9,MenuKeys.BACK,1,-1);release.countDown();barrier(s);
        panel(l,9,ControlPanel.STEP);panel(l,9,ControlPanel.CLOSED);
        check(ex.camera.actual.get("aperture").equals("560")&&ex.camera.reads-reads<100);
        s.editControl("scene-mode",11);panel(l,11,ControlPanel.LIST);s.editorAction(11,MenuKeys.OK,1,0);panel(l,11,ControlPanel.CLOSED);
        s.editControl("scene-mode",12);panel(l,12,ControlPanel.LIST);s.editorAction(12,MenuKeys.OK,1,1);panel(l,12,ControlPanel.CLOSED);
        s.modeControl(537);s.modeControl(628);barrier(s);check(ex.camera.actual.get("scene-mode").equals("aperture-priority"));
    }
    static void fn(CameraSession s,CameraSessionTest.Listener l,CameraEx ex)throws Exception{
        int[] codes={1026,1031,1030,1028,9999,1025,1032,1035,1037,1057,1046,1042};
        FnSlots copy=new FnSlots(codes);codes[1]=1025;check("focus-area-type".equals(copy.key(1)));
        check(new FnSlots(null).size()==12&&!new FnSlots(new int[0]).nativeLayout);
        for(int[] unknown:new int[][]{new int[12],{1024,1024,1024,1024,1024,1024},{1025,1025},{-1,9999,0},{6,7,10,13}}){
            FnSlots fallback=new FnSlots(unknown);check(!fallback.nativeLayout&&fallback.size()==12);
            check(fallback.diagnostic().contains("reported="+java.util.Arrays.toString(unknown)));
        }
        check(new FnSlots(new int[]{1053,1024}).nativeLayout); // Known unimplemented entries retain their slots.
        Settings.launcher=new int[]{1026,1031,1030,1028,9999,1025,1032,1035,1037,1057,1046,1042};
        s.editControl("fn",70);ControlPanel p=panel(l,70,ControlPanel.GRID);
        check(p.current.equals("Camera layout")&&p.labels.length==12&&p.labels[0].equals("Drive mode")&&!p.enabled[0]);
        check(p.enabled[1]&&p.enabled[2]&&p.labels[2].contains("AF-S")&&p.labels[4].equals("")&&p.labels[5].equals(""));
        check(p.labels[9].equals("Grid line")&&!p.enabled[9]&&p.labels[10].equals("Image quality")&&!p.enabled[10]);
        s.editorAction(70,MenuKeys.OK,1,0);barrier(s);check(l.panels.isEmpty());
        s.editorAction(70,ControlPanel.NEXT,1,-1);p=panel(l,70,ControlPanel.GRID);check(p.selected==1);
        s.editorAction(70,MenuKeys.OK,1,-1);panel(l,70,ControlPanel.LIST);
        s.editorAction(70,MenuKeys.OK,1,2);p=panel(l,70,ControlPanel.POINT);
        check(ex.camera.actual.get("focus-area-type").equals("flex-spot"));
        int rotary=ControlPanel.navigation(ControlPanel.POINT,MenuKeys.DOWN,true);check(rotary==ControlPanel.NEXT);
        check(ControlPanel.navigation(ControlPanel.POINT,MenuKeys.DOWN,false)==MenuKeys.DOWN);
        s.editorAction(70,MenuKeys.RIGHT,2,-1);panel(l,70,ControlPanel.POINT);
        s.editorAction(70,rotary,1,-1);p=panel(l,70,ControlPanel.POINT);
        check(p.x==200&&p.y==0&&p.spotSize.equals(CameraEx.sizesAvailable?"L":"fixed"));
        s.editorAction(70,MenuKeys.BACK,1,-1);p=panel(l,70,ControlPanel.GRID);check(p.selected==1);
        check(ex.camera.actual.get("focus-area-type").equals("multi")&&ex.camera.actual.get("spot-size")==null);
        s.editorAction(70,MenuKeys.OK,1,-1);panel(l,70,ControlPanel.LIST);
        s.editorAction(70,MenuKeys.OK,1,2);panel(l,70,ControlPanel.POINT);
        s.editorAction(70,MenuKeys.RIGHT,2,-1);panel(l,70,ControlPanel.POINT);
        s.editorAction(70,rotary,1,-1);panel(l,70,ControlPanel.POINT);
        if(CameraEx.sizesAvailable){
            CameraEx.refuseSize=true;s.editorAction(70,MenuKeys.OK,1,-1);p=panel(l,70,ControlPanel.POINT);barrier(s);
            check(p.message.startsWith("Not confirmed:"));
            check(ex.camera.actual.get("focus-area-type").equals("flex-spot")&&ex.camera.actual.get("focus-point-x").equals("200"));
            CameraEx.refuseSize=false;
        }
        s.editorAction(70,MenuKeys.OK,1,-1);p=panel(l,70,ControlPanel.GRID);
        check(p.selected==1&&p.labels[1].contains("Flexible spot")&&ex.camera.actual.get("focus-point-x").equals("200"));
        if(CameraEx.sizesAvailable)check(ex.camera.actual.get("spot-size").equals("large"));
        // Dismissal while a child is open must close rather than reopen Fn.
        s.editorAction(70,MenuKeys.OK,1,3);panel(l,70,ControlPanel.LIST);s.dismissEditor(70);panel(l,70,ControlPanel.CLOSED);
        s.editorAction(70,MenuKeys.OK,1,1);barrier(s);check(l.panels.isEmpty()&&ex.camera.actual.get("iso-sensitivity").equals("0"));
        Settings.launcher=null;s.control(520,0,1,71);p=panel(l,71,ControlPanel.GRID);check(p.current.equals("App layout"));
        s.take();barrier(s);check(ex.takes==0);s.dismissEditor(71);panel(l,71,ControlPanel.CLOSED);
        // Return the point to zero for the following existing movement checks.
        s.editControl("focus-point",72);panel(l,72,ControlPanel.POINT);s.editorAction(72,MenuKeys.LEFT,2,-1);panel(l,72,ControlPanel.POINT);
        s.editorAction(72,MenuKeys.OK,1,-1);panel(l,72,ControlPanel.CLOSED);
        s.editControl("focus-point",73);panel(l,73,ControlPanel.POINT);
        s.editorAction(73,MenuKeys.RIGHT,3,-1);p=panel(l,73,ControlPanel.POINT);check(p.x==300);
        s.dismissEditor(73);panel(l,73,ControlPanel.CLOSED);check(ex.camera.actual.get("focus-point-x").equals("0"));
        s.editorAction(73,MenuKeys.RIGHT,2,-1);barrier(s);check(l.panels.isEmpty()&&ex.camera.actual.get("focus-point-x").equals("0"));
        // A nonempty but unusable API result must produce a working fallback editor.
        for(int[] unusable:new int[][]{new int[12],{1024,1025,0,-1,9999,1024}}){
            Settings.launcher=unusable;s.editControl("fn",74);p=panel(l,74,ControlPanel.GRID);
            check(p.current.equals("App layout")&&p.labels[3].startsWith("Focus area")&&p.enabled[3]&&p.enabled[4]);
            s.editorAction(74,MenuKeys.OK,1,4);panel(l,74,ControlPanel.LIST);
            s.editorAction(74,MenuKeys.OK,1,1);p=panel(l,74,ControlPanel.GRID);
            check(p.selected==4&&ex.camera.actual.get("iso-sensitivity").equals("100"));
            s.editorAction(74,MenuKeys.OK,1,4);panel(l,74,ControlPanel.LIST);
            s.editorAction(74,MenuKeys.OK,1,0);panel(l,74,ControlPanel.GRID);
            s.dismissEditor(74);panel(l,74,ControlPanel.CLOSED);
        }
        Settings.launcher=new int[]{1030,1031,1024,1029,1032,1028};s.editControl("fn",75);p=panel(l,75,ControlPanel.GRID);
        check(p.current.equals("Camera layout")&&p.labels.length==6&&p.labels[2].equals(""));
        s.editorAction(75,ControlPanel.NEXT,5,-1);p=panel(l,75,ControlPanel.GRID);check(p.selected==5);
        s.editorAction(75,MenuKeys.UP,1,-1);p=panel(l,75,ControlPanel.GRID);check(p.selected==5);
        s.dismissEditor(75);panel(l,75,ControlPanel.CLOSED);Settings.launcher=null;
    }
    public static void main(String[] args)throws Exception{
        for(String platform:new String[]{"1.1","2.10"})run(platform);
        for(String platform:new String[]{"1.1","2.10"})for(String initial:new String[]{"center","multi","flex-spot"})areaAliases(platform,initial);
        CameraEx.controlsFixture=false;ScalarInput.available=false;ScalarInput.logical.clear();ScalarInput.status.clear();Settings.custom.clear();
        System.out.println("PASS real shooting controls: legacy partial/modern full writes, native dial assignments, editor preview/cancel/confirm, custom ISO, press-time release during RAW, AFMF/focus holds/toggles, mode follow, focus point/face, magnifier, restoration");
    }
    static int choice(ControlPanel p,String label){for(int i=0;i<p.labels.length;i++)if(p.labels[i].equals(label))return i;throw new AssertionError(label);}
    static void areaAliases(String platform,String initial)throws Exception{
        CameraEx.controlsFixture=true;ScalarProperties.platform=platform;ScalarProperties.modeDial=false;
        CameraEx.focusAreaFixture=initial;CameraEx.focusAreaValuesFixture="multi,wide,center,flex-spot,local,zone";
        CameraSessionTest.Listener l=new CameraSessionTest.Listener();CameraSession s=CameraSessionTest.start(l);l.shotsReady.take();CameraEx ex=CameraEx.latest;
        try{
            ex.camera.refusedFocusAreas.add("wide");ex.camera.refusedFocusAreas.add("local");
            s.editControl("focus-area-type",80);ControlPanel p=panel(l,80,ControlPanel.LIST);
            s.editorAction(80,MenuKeys.OK,1,choice(p,"Wide"));panel(l,80,ControlPanel.CLOSED);check(ex.camera.actual.get("focus-area-type").equals("multi"));
            s.editControl("focus-area-type",81);p=panel(l,81,ControlPanel.LIST);
            s.editorAction(81,MenuKeys.OK,1,choice(p,"Zone"));panel(l,81,ControlPanel.CLOSED);check(ex.camera.actual.get("focus-area-type").equals("zone"));
            // If the preferred spelling is rejected, try its advertised alternative.
            ex.camera.refusedFocusAreas.remove("wide");ex.camera.refusedFocusAreas.add("multi");
            s.editControl("focus-area-type",82);p=panel(l,82,ControlPanel.LIST);
            s.editorAction(82,MenuKeys.OK,1,choice(p,"Wide"));panel(l,82,ControlPanel.CLOSED);check(ex.camera.actual.get("focus-area-type").equals("wide"));
            // Refused choices remain retryable within the same open editor.
            ex.camera.refusedFocusAreas.add("zone");s.editControl("focus-area-type",83);p=panel(l,83,ControlPanel.LIST);int zone=choice(p,"Zone");
            s.editorAction(83,MenuKeys.OK,1,zone);p=panel(l,83,ControlPanel.LIST);check(p.message.startsWith("Not confirmed:"));
            ex.camera.refusedFocusAreas.remove("zone");s.editorAction(83,MenuKeys.OK,1,zone);panel(l,83,ControlPanel.CLOSED);
            ex.camera.refusedFocusAreas.clear();
            // Canonical readback must be accepted by both driver and controller.
            ex.camera.focusAliases.put("multi","wide");s.editControl("focus-area-type",84);p=panel(l,84,ControlPanel.LIST);
            s.editorAction(84,MenuKeys.OK,1,choice(p,"Wide"));panel(l,84,ControlPanel.CLOSED);check(ex.camera.actual.get("focus-area-type").equals("wide"));
            ex.camera.focusAliases.put("zone","local");s.editControl("focus-area-type",85);p=panel(l,85,ControlPanel.LIST);
            s.editorAction(85,MenuKeys.OK,1,choice(p,"Zone"));panel(l,85,ControlPanel.CLOSED);
            s.editControl("focus-area-type",86);p=panel(l,86,ControlPanel.LIST);check(p.labels[p.selected].equals("Zone"));
            s.dismissEditor(86);panel(l,86,ControlPanel.CLOSED);
            ex.camera.focusAliases.clear();ex.camera.refusedFocusAreas.add("local");CameraEx.modifierAreaAliases.put("local","zone");
            new CameraControlDriver(ex,ex.camera).setFocusArea("local",0,0);
            check(ex.camera.actual.get("focus-area-type").equals("zone"));
        }finally{
            ex.camera.refusedFocusAreas.clear();ex.camera.focusAliases.clear();s.close();CameraSessionTest.await(l.closed);
            CameraEx.modifierAreaAliases.clear();
            CameraEx.focusAreaFixture=null;CameraEx.focusAreaValuesFixture=null;
        }
        check(ex.camera.actual.get("focus-area-type").equals(initial));
    }
    static void run(String platform)throws Exception{
        CameraEx.controlsFixture=true;ScalarInput.available=true;ScalarProperties.platform=platform;ScalarProperties.modeDial=false;
        CameraEx.sizesAvailable=platform.equals("2.10");Settings.launcher=null;
        ScalarInput.logical.clear();ScalarInput.status.clear();Settings.custom.clear();
        ScalarInput.logical.put(525,1028);ScalarInput.logical.put(526,1028);
        ScalarInput.logical.put(532,1052);ScalarInput.logical.put(533,1057);ScalarInput.logical.put(653,1189);
        ScalarInput.logical.put(622,1026);Settings.custom.put(622,10);
        CameraSessionTest.Listener l=new CameraSessionTest.Listener();CameraSession s=CameraSessionTest.start(l);l.shotsReady.take();
        CameraEx ex=CameraEx.latest;LutCapture pipe=LutCapture.latest;
        try{
            rapid(s,l,ex);
            ex.autoIso.onChanged(640,ex);barrier(s);check(l.settings.iso().equals("ISO A 640"));
            fn(s,l,ex);
            s.editControl("scene-mode",15);panel(l,15,ControlPanel.LIST);
            s.editorAction(15,MenuKeys.OK,1,3);panel(l,15,ControlPanel.CLOSED);check(ex.camera.actual.get("scene-mode").equals("manual-exposure"));
            s.editControl("scene-mode",16);panel(l,16,ControlPanel.LIST);s.editorAction(16,MenuKeys.OK,1,1);panel(l,16,ControlPanel.CLOSED);
            s.control(525,0,1,10);barrier(s);check(ex.camera.actual.get("aperture").equals("570")&&"aperture".equals(l.adjustment));
            s.control(525,0,5,10);s.control(526,0,1,10);barrier(s);check(ex.camera.actual.get("aperture").equals("610"));
            Settings.ev=1;ScalarInput.status.put(620,513);s.control(620,0,1,10);s.control(525,0,1,10);barrier(s);
            check(ex.camera.actual.get("exposure-compensation").equals("-1")&&ex.camera.actual.get("aperture").equals("620"));
            ScalarInput.status.put(620,0);s.control(620,0,1,10);s.control(525,0,1,10);barrier(s);
            check(ex.camera.actual.get("exposure-compensation").equals("1")&&ex.camera.actual.get("aperture").equals("620"));
            Settings.ev=0;s.control(526,0,1,10);barrier(s);
            s.editControl("aperture",20);panel(l,20,ControlPanel.STEP);
            s.editorAction(20,MenuKeys.RIGHT,1,-1);panel(l,20,ControlPanel.STEP);check(ex.camera.actual.get("aperture").equals("620"));
            s.editorAction(20,MenuKeys.BACK,1,-1);panel(l,20,ControlPanel.CLOSED);check(ex.camera.actual.get("aperture").equals("610"));
            s.control(622,0,1,30);panel(l,30,ControlPanel.LIST);
            s.editorAction(30,MenuKeys.DOWN,2,-1);ControlPanel p=panel(l,30,ControlPanel.LIST);check(p.selected==2&&ex.camera.actual.get("iso-sensitivity").equals("0"));
            s.editorAction(30,MenuKeys.OK,1,-1);panel(l,30,ControlPanel.CLOSED);check(ex.camera.actual.get("iso-sensitivity").equals("200"));
            barrier(s);ex.autoIso.onChanged(800,ex);barrier(s);check(l.settings.iso().equals("ISO 200"));
            s.controlRelease(622);s.control(533,0,1,31);barrier(s);check(ex.toggled);
            s.controlRelease(533);barrier(s);check(!ex.toggled);
            ScalarInput.logical.put(533,1058);s.control(533,0,1,31);s.control(533,1,1,31);barrier(s);check(ex.toggled);
            s.controlRelease(533);s.control(533,0,1,31);s.controlRelease(533);barrier(s);check(!ex.toggled);
            s.control(653,0,1,31);barrier(s);check(ex.focusHeld);s.controlRelease(653);barrier(s);check(!ex.focusHeld);
            Settings.custom.put(622,60);ex.failHold=true;s.control(622,0,1,31);barrier(s);check(!l.focusHeld&&!ex.focusHeld);
            s.controlRelease(622);barrier(s);ex.failHold=false;
            s.control(622,0,1,31);s.control(622,1,1,31);barrier(s);check(ex.focusHeld&&l.focusHeld);
            s.menuState(true);s.controlRelease(622);barrier(s);check(!ex.focusHeld&&!l.focusHeld);s.menuState(false);Settings.custom.put(622,10);
            s.control(532,0,1,31);barrier(s);check(ex.camera.actual.get("auto-exposure-lock").equals("true"));
            LutCapture.entered=new CountDownLatch(1);LutCapture.proceed=new CountDownLatch(1);
            s.control(653,0,1,31);barrier(s);check(l.focusHeld);
            CountDownLatch unblock=stall(s);
            s.control(522,0,3,31);s.take();s.control(523,0,1,31);unblock.countDown();
            check(l.shotsTaken.poll(3,TimeUnit.SECONDS)==1);barrier(s);check("800".equals(ex.isoAtTake)&&"800".equals(ex.camera.actual.get("iso-sensitivity")));
            pipe.host.raw(new Object(),1);CameraSessionTest.await(LutCapture.entered);
            s.controlRelease(653);barrier(s);check(ex.focusHeld&&l.focusHeld);
            ScalarInput.logical.put(532,1057);s.controlRelease(532);s.modeControl(540);barrier(s);
            check(ex.camera.actual.get("auto-exposure-lock").equals("true")&&!ex.toggled);
            LutCapture.proceed.countDown();check(l.shotsReady.poll(3,TimeUnit.SECONDS)==2);
            barrier(s);check(!ex.focusHeld&&!l.focusHeld);
            check(ex.camera.actual.get("auto-exposure-lock").equals("false")&&ex.camera.actual.get("scene-mode").equals("aperture-priority"));
            s.editControl("scene-mode",32);panel(l,32,ControlPanel.LIST);s.editorAction(32,MenuKeys.OK,1,3);panel(l,32,ControlPanel.CLOSED);
            Settings.dial=0;s.control(525,0,1,31);barrier(s);check(ex.camera.actual.get("shutter-speed-deno").equals("126"));
            s.control(526,0,1,31);barrier(s);check(ex.camera.actual.get("shutter-speed-deno").equals("125"));Settings.dial=1;
            s.editControl("whitebalance",40);panel(l,40,ControlPanel.LIST);s.editorAction(40,MenuKeys.DOWN,1,-1);panel(l,40,ControlPanel.LIST);
            s.dismissEditor(40);panel(l,40,ControlPanel.CLOSED);check(ex.camera.actual.get("whitebalance").equals("auto"));
            // Stale selection callbacks after dismissal do not apply.
            s.editorAction(40,MenuKeys.OK,1,1);barrier(s);check(ex.camera.actual.get("whitebalance").equals("auto"));
            s.editControl("focus-point",50);panel(l,50,ControlPanel.POINT);
            s.editorAction(50,MenuKeys.RIGHT,2,-1);panel(l,50,ControlPanel.POINT);check(ex.camera.actual.get("focus-point-x").equals("200"));
            s.editorAction(50,MenuKeys.OK,1,-1);panel(l,50,ControlPanel.CLOSED);check(ex.camera.actual.get("focus-point-x").equals("200"));
            s.editControl("face-detection-mode",51);panel(l,51,ControlPanel.LIST);s.editorAction(51,MenuKeys.OK,1,1);panel(l,51,ControlPanel.CLOSED);
            check(ex.camera.actual.get("face-detection-mode").equals("auto"));
            s.editControl("magnifier",52);panel(l,52,ControlPanel.CLOSED);barrier(s);check(ex.magnified==1);
            s.control(232,0,1,52);s.control(232,1,1,52);barrier(s);check(ex.magnified==2);
            s.editControl("scene-mode",54);panel(l,54,ControlPanel.LIST);check(ex.magnified==0);s.editorAction(54,MenuKeys.OK,1,3);panel(l,54,ControlPanel.CLOSED);
            s.editControl("magnifier",53);panel(l,53,ControlPanel.CLOSED);barrier(s);check(ex.magnified==1);
            s.focus(true);barrier(s);check(ex.magnified==0);s.focus(false);
            // The legacy lower-right soft key uses SK2, not CUSTOM1 or DELETE.
            check(NativeBindings.candidate(513));Settings.custom.put(513,31);
            ScalarInput.logical.put(513,1026);s.control(513,0,1,55);barrier(s);check(ex.magnified==1);
            s.controlRelease(513);s.focus(true);barrier(s);s.focus(false);barrier(s);check(ex.magnified==0);
            ScalarInput.logicUnavailable=true;s.control(513,0,1,56);barrier(s);check(ex.magnified==1);ScalarInput.logicUnavailable=false;
            s.controlRelease(513);s.focus(true);barrier(s);s.focus(false);barrier(s);check(ex.magnified==0);
            Settings.custom.put(622,61);ex.camera.actual.set("focus-mode","manual");
            s.control(622,0,1,60);barrier(s);check(ex.magnified==1);s.focus(true);barrier(s);s.focus(false);
            ex.camera.actual.set("focus-mode","auto");s.control(622,0,1,61);panel(l,61,ControlPanel.POINT);
            s.dismissEditor(61);panel(l,61,ControlPanel.CLOSED);
            s.control(653,0,1,62);barrier(s);check(l.focusHeld);
        }finally{
            ScalarInput.logicUnavailable=false;
            if(l.image!=null)l.image.recycle();s.close();CameraSessionTest.await(l.closed);
        }
        check(ex.camera.actual.get("iso-sensitivity").equals("0"));check(ex.camera.actual.get("aperture").equals("560"));
        check(ex.camera.actual.get("scene-mode").equals("aperture-priority"));
        check(ex.camera.actual.get("focus-area-type").equals("multi")&&ex.camera.actual.get("focus-point-x").equals("0"));
        check(ex.camera.actual.get("face-detection-mode").equals("off"));check(!ex.toggled&&!ex.focusHeld&&!l.focusHeld&&ex.releases==1);
        if(CameraEx.sizesAvailable)check(ex.camera.actual.get("spot-size").equals("midium"));
    }
}
