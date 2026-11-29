package org.paulyang.pmcalutlite;

import android.os.Environment;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.sysutil.ScalarProperties;
import java.io.*;
import java.util.concurrent.*;

/** Exercise the actual asynchronous session ownership through cancellation and close. */
public final class CalibrationSessionTest {
    static void check(boolean v){if(!v)throw new AssertionError();}
    static void await(CountDownLatch l)throws Exception{check(l.await(5,TimeUnit.SECONDS));}
    static final class Progress implements CameraSession.CalibrationChange {
        final CountDownLatch ended=new CountDownLatch(1),active=new CountDownLatch(1);volatile String text;volatile boolean complete;
        public void update(String text,boolean running,boolean complete){this.text=text;this.complete=complete;if(!running)ended.countDown();else active.countDown();}
    }
    public static void main(String[] args)throws Exception{
        Environment.external=new File(args[0]);check(Environment.external.mkdirs());
        for(String platform:new String[]{"1.1","2.10"})for(int scenario=0;scenario<4;scenario++){
            boolean close=scenario==1;
            ScalarProperties.platform=platform;
            CameraSessionTest.Listener l=new CameraSessionTest.Listener();CameraSession s=CameraSessionTest.start(l);
            CameraEx ex=CameraEx.latest;LutCapture pipe=LutCapture.latest;
            for(String pair:new String[]{"scene-mode=manual-exposure","focus-mode=manual","iso-sensitivity=100","whitebalance=daylight",
                "shutter-speed-nume=1","shutter-speed-deno=125","color-mode=portrait","color-mode-values=standard,portrait,mono",
                "contrast=1","saturation=2","light-balance-for-white-balance=3","color-compensation-for-white-balance=-2"}){
                int at=pair.indexOf('=');ex.camera.actual.set(pair.substring(0,at),pair.substring(at+1));
            }
            File jpg=new File(Environment.external,"TEST.JPG");java.nio.file.Files.copy(new File("android-assets/SAMPLE.JPG").toPath(),jpg.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);pipe.calibrationFile=jpg;
            Progress progress=new Progress();s.calibrate(scenario==3,progress);
            if(scenario==2){
                await(progress.active);s.modeControl(534);await(progress.ended);
                check(l.shotsReady.poll(3,TimeUnit.SECONDS)==1);
                Integer resumed=l.shotsReady.poll(3,TimeUnit.SECONDS);check(resumed!=null&&resumed==2);
                check(ex.takes==0&&!pipe.calibration);s.close();await(l.closed);continue;
            }
            check(l.shotsTaken.poll(5,TimeUnit.SECONDS)==1);check(pipe.calibration&&"standard".equals(ex.camera.actual.get("color-mode")));
            s.take();s.focus(true);check(ex.takes==1);
            LutCapture.entered=new CountDownLatch(1);LutCapture.proceed=new CountDownLatch(1);
            pipe.host.raw(new Object(),1);await(LutCapture.entered);
            if(close)s.close();else s.cancel();
            // Fence the camera worker: stop must leave colour settings owned by processing.
            java.lang.reflect.Field worker=CameraSession.class.getDeclaredField("work");worker.setAccessible(true);
            final CountDownLatch barrier=new CountDownLatch(1);((android.os.Handler)worker.get(s)).post(new Runnable(){public void run(){barrier.countDown();}});await(barrier);
            check(progress.ended.getCount()==1&&pipe.calibration&&"standard".equals(ex.camera.actual.get("color-mode")));
            LutCapture.proceed.countDown();await(progress.ended);
            check(progress.text.contains("1 /")&&"portrait".equals(ex.camera.actual.get("color-mode"))&&"1".equals(ex.camera.actual.get("contrast"))&&"3".equals(ex.camera.actual.get("light-balance-for-white-balance")));
            check(!pipe.calibration&&ex.takes==1&&!progress.complete);
            check(scenario!=3||progress.text.contains("1 / 131"));
            s.close();await(l.closed);check(pipe.closes==1&&ex.releases==1);
        }
        System.out.println("PASS calibration session: automatic exposure, input exclusion, cancel/close during processing, restore only after save, mode-dial stop while settling returns ready, both preview APIs");
    }
}
