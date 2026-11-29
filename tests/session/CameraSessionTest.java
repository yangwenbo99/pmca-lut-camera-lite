package org.paulyang.pmcalutlite;
import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.Camera;
import android.view.SurfaceHolder;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.sysutil.ScalarProperties;
import java.util.*;
import java.util.concurrent.*;

public final class CameraSessionTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void await(CountDownLatch latch)throws Exception{check(latch.await(3,TimeUnit.SECONDS));}
    static final class Listener implements CameraSession.Listener {
        final CountDownLatch ready=new CountDownLatch(1),closed=new CountDownLatch(1),taken=new CountDownLatch(1),closeRequest=new CountDownLatch(1),complete=new CountDownLatch(1),canceled=new CountDownLatch(1),previewRequested=new CountDownLatch(1),failed=new CountDownLatch(1),prepared=new CountDownLatch(1);
        volatile Bitmap image;volatile String error,lastStage;
        final BlockingQueue<Integer> shotsReady=new LinkedBlockingQueue<Integer>(),shotsTaken=new LinkedBlockingQueue<Integer>();
        final BlockingQueue<ControlPanel> panels=new LinkedBlockingQueue<ControlPanel>();
        int readyCount,takenCount;volatile CameraSettings settings;
        final CountDownLatch resuming=new CountDownLatch(1);
        final List<String> order=Collections.synchronizedList(new ArrayList<String>());
        final CountDownLatch displayRequested=new CountDownLatch(1);
        boolean holdDisplay;volatile boolean sonyGraphics;volatile Runnable displayReady;
        public void status(String stage,String detail,boolean canCapture){
            lastStage=stage;
            if(stage.equals("Resuming preview"))resuming.countDown();
            if(canCapture){order.add("ready");shotsReady.add(++readyCount);}
            if(canCapture)ready.countDown();if(stage.equals("Complete"))complete.countDown();if(stage.equals("Error")){error=detail;failed.countDown();}
        }
        public void image(Bitmap b){image=b;}
        public void settings(CameraSettings value){settings=value;}
        volatile ViewfinderState viewfinder;
        public void viewfinder(ViewfinderState value){viewfinder=value;}
        volatile String adjustment;
        public void adjustment(String key){adjustment=key;}
        volatile boolean focusHeld;
        public void focusHold(boolean active){focusHeld=active;}
        final BlockingQueue<String> previewTexts=new LinkedBlockingQueue<String>();
        volatile boolean previewWarning;
        public void preview(int mode,String text,boolean warning){previewWarning=warning;previewTexts.add(mode+":"+text);}
        final BlockingQueue<Integer> previewSelections=new LinkedBlockingQueue<Integer>();
        public void previewSelection(int mode){previewSelections.add(mode);}
        public void panel(ControlPanel value){panels.add(value);}
        public void controlHint(String text){}
        public void controlsMenu(){}
        public void displayToggle(){}
        public void model(String value){check(value!=null);}
        public void prepared(){prepared.countDown();}
        public void display(boolean sony,Runnable next){sonyGraphics=sony;order.add("display");displayReady=next;displayRequested.countDown();if(!holdDisplay)next.run();}
        public void graphics(){}
        public void closed(){closed.countDown();}
        public void event(String name,String detail){
            if(name.equals("open_return"))order.add("open");
            if(name.startsWith("test_"))order.add(name.substring(5));
            if(name.equals("capture_return")){taken.countDown();shotsTaken.add(++takenCount);}if(name.equals("close_request"))closeRequest.countDown();if(name.equals("cancel_return"))canceled.countDown();if(name.equals("preview_request_done"))previewRequested.countDown();
        }
    }
    static CameraSession start(Listener listener)throws Exception{
        CameraSession s=preparedSession(listener);s.open(new SurfaceHolder(){});await(listener.ready);check(listener.error==null);return s;
    }
    static CameraSession preparedSession(Listener listener)throws Exception{
        CameraSession s=new CameraSession(new Context(),listener);s.prepare();await(listener.prepared);return s;
    }
    static void previewDuringOpen()throws Exception{
        // Model the lost-event case: automatic preview emits before the listener exists.
        CameraEx.OpenOptions options=new CameraEx.OpenOptions();options.setPreview(true);
        CameraEx ex=CameraEx.open(0,options);final int[] notifications={0};
        ex.setPreviewStartListener(new CameraEx.PreviewStartListener(){public void onPreviewStart(){notifications[0]++;}});
        ex.camera.startPreview();check(ex.camera.previewStarted&&notifications[0]==0);ex.camera.release();ex.release();
        // Capture Test starts preview during open; do not wait for a replayed event.
        Listener l=new Listener();CameraSession s=preparedSession(l);s.open(new SurfaceHolder(){});
        try{check(l.ready.await(3,TimeUnit.SECONDS));check(CameraEx.latest.camera.previewRequests==0&&LutCapture.latest.registrations==1);
            check(Boolean.TRUE.equals(CameraEx.lastOptions.inherit)&&"synthetic-card".equals(CameraEx.lastOptions.media));
            CameraEx.latest.sendPreview();CameraEx.latest.sendPreview();}
        finally{s.close();await(l.closed);}
        check(LutCapture.latest.registrations==1);
    }
    static void startupOrder()throws Exception{
        // Legacy authorizes plain UI; only modern startup requests Sony graphics.
        for(String platform:new String[]{"1.1","2.10"}){
            ScalarProperties.platform=platform;Listener l=new Listener();CameraSession s=start(l);
            try{
                List<String> expected=platform.equals("1.1")?
                    Arrays.asList("display","open","preflight","prepare","configure","register","ready"):
                    Arrays.asList("display","prepare","open","preflight","configure","register","ready");
                if(!l.order.equals(expected))throw new AssertionError(platform+" startup "+l.order+" expected "+expected);
                check(l.sonyGraphics==!platform.equals("1.1"));
            }finally{s.close();await(l.closed);}
        }
        ScalarProperties.platform="1.1";
    }
    static void displayHandoff()throws Exception{
        for(String platform:new String[]{"1.1","2.10"}){
            ScalarProperties.platform=platform;
            for(boolean cancel:new boolean[]{false,true}){
                int opens=CameraEx.opens;Listener l=new Listener();l.holdDisplay=true;
                CameraSession s=new CameraSession(new Context(),l);s.prepare();
                await(l.displayRequested);
                check(CameraEx.opens==opens&&l.ready.getCount()==1);
                check(LutCapture.latest.registrations==0);
                s.take(); // A full press before display acknowledgement must not fire.
                if(cancel){
                    s.close();await(l.closed);l.displayReady.run();
                    check(LutCapture.latest.closes==1&&l.ready.getCount()==1);
                    check(CameraEx.opens==opens);
                }else{
                    l.displayReady.run();
                    await(l.prepared);s.open(new SurfaceHolder(){});
                    await(l.ready);check(CameraEx.latest.takes==0);
                    s.close();await(l.closed);
                }
            }
        }
        ScalarProperties.platform="1.1";
    }
    static void earlyShutter()throws Exception{
        for(String platform:new String[]{"1.1","2.10"})for(boolean blockOpen:new boolean[]{true,false}){
            ScalarProperties.platform=platform;boolean legacy=platform.equals("1.1");
            CountDownLatch entered=new CountDownLatch(1),proceed=new CountDownLatch(1);
            if(blockOpen){CameraEx.openEntered=entered;CameraEx.openContinue=proceed;}
            else{LutCapture.prepareEntered=entered;LutCapture.prepareContinue=proceed;}
            Listener l=new Listener();CameraSession s=new CameraSession(new Context(),l);s.prepare();
            try{
                if(legacy||blockOpen){await(l.prepared);s.open(new SurfaceHolder(){});}
                await(entered);
                // Input arrives while the worker is opening Sony or loading the LUT.
                // Releasing S1 must not cancel AF that the app never started.
                s.focus(true);s.take();s.focus(false);
                proceed.countDown();
                if(!legacy&&!blockOpen){await(l.prepared);s.open(new SurfaceHolder(){});}
                await(l.ready);
                Camera camera=CameraEx.latest.camera;
                if(camera.focusRequests!=0||camera.focusCancels!=0||CameraEx.latest.takes!=0)
                    throw new AssertionError(platform+" early input reached camera: AF="+camera.focusRequests+" cancel="+camera.focusCancels+" take="+CameraEx.latest.takes);
                s.focus(true);s.take();await(l.taken);check(CameraEx.latest.takes==1&&camera.focusRequests==1);
                s.close();await(l.canceled);CameraEx.latest.shutter.onShutter(1);await(l.closed);
            }finally{
                proceed.countDown();s.close();CameraEx.openEntered=null;CameraEx.openContinue=null;
                LutCapture.prepareEntered=null;LutCapture.prepareContinue=null;
            }
        }
        ScalarProperties.platform="1.1";
    }
    static void repeatedShots()throws Exception{
        for(String platform:new String[]{"1.1","2.10"}){
            ScalarProperties.platform=platform;Listener l=new Listener();CameraSession s=start(l);
            check(l.shotsReady.poll(3,TimeUnit.SECONDS)==1);CameraEx ex=CameraEx.latest;LutCapture pipe=LutCapture.latest;
            for(int shot=1;shot<=20;shot++){
                LutCapture.entered=new CountDownLatch(1);LutCapture.proceed=new CountDownLatch(1);
                s.take();check(l.shotsTaken.poll(3,TimeUnit.SECONDS)==shot);CameraEx.ShutterListener old=ex.shutter;
                pipe.host.raw(new Object(),shot);await(LutCapture.entered);
                int reads=ex.camera.reads;
                s.take();s.inspectControl(525); // Busy inputs must not become a later shot/read RPC.
                java.lang.reflect.Field field=CameraSession.class.getDeclaredField("work");field.setAccessible(true);
                final CountDownLatch barrier=new CountDownLatch(1);
                ((android.os.Handler)field.get(s)).postDelayed(new Runnable(){public void run(){barrier.countDown();}},250);
                await(barrier);check(ex.camera.reads==reads);
                LutCapture.proceed.countDown();check(l.shotsReady.poll(3,TimeUnit.SECONDS)==shot+1);
                check(ex.takes==shot&&pipe.registrations==1&&pipe.rearms==shot&&pipe.closes==0);
                check(l.image!=null&&!l.image.recycled);l.image.recycle();l.image=null;
                old.onShutter(1); // Prior callback token cannot corrupt the next ready state.
                LutCapture.rawFreed=new CountDownLatch(1);pipe.host.raw(new Object(),shot);await(LutCapture.rawFreed);LutCapture.rawFreed=null;
            }
            s.close();await(l.closed);check(ex.releases==1&&pipe.closes==1);
        }
        // Modern recovery requires a new preview notification, not a stale startup callback.
        ScalarProperties.platform="2.10";Listener modern=new Listener();CameraSession session=start(modern);modern.shotsReady.take();
        CameraEx ex=CameraEx.latest;CameraEx.PreviewStartListener initial=ex.preview;LutCapture pipe=LutCapture.latest;
        LutCapture.entered=new CountDownLatch(1);LutCapture.proceed=new CountDownLatch(1);session.take();await(modern.taken);
        pipe.host.raw(new Object(),1);await(LutCapture.entered);Camera.automaticPreview=false;LutCapture.proceed.countDown();await(modern.resuming);
        session.take();initial.onPreviewStart();check(modern.shotsReady.poll(200,TimeUnit.MILLISECONDS)==null&&pipe.rearms==0);
        ex.sendPreview();check(modern.shotsReady.poll(3,TimeUnit.SECONDS)==2&&ex.takes==1&&pipe.rearms==1);
        if(modern.image!=null)modern.image.recycle();session.close();await(modern.closed);Camera.automaticPreview=true;
        ScalarProperties.platform="1.1";
        for(boolean processFailure:new boolean[]{false,true}){
            LutCapture.failProcess=processFailure;LutCapture.failRearm=!processFailure;
            LutCapture.entered=new CountDownLatch(1);LutCapture.proceed=new CountDownLatch(0);
            Listener l=new Listener();CameraSession s=start(l);l.shotsReady.take();s.take();await(l.taken);
            LutCapture.latest.host.raw(new Object(),1);await(LutCapture.entered);
            check(l.shotsReady.poll(200,TimeUnit.MILLISECONDS)==null);s.take();s.close();await(l.closed);
            check(CameraEx.latest.takes==1&&LutCapture.latest.rearms==0);
        }
        LutCapture.failProcess=LutCapture.failRearm=false;
    }
    static void recovery()throws Exception{
        for(String platform:new String[]{"1.1","2.10"}){
            ScalarProperties.platform=platform;Listener l=new Listener();CameraSession s=start(l);l.shotsReady.take();
            try{
                s.take();check(l.shotsTaken.poll(3,TimeUnit.SECONDS)==1);s.cancel();await(l.canceled);
                CameraEx.latest.shutter.onShutter(1);check(l.shotsReady.poll(3,TimeUnit.SECONDS)==2);
                LutCapture.failProcess=true;LutCapture.safeFallback=true;
                LutCapture.entered=new CountDownLatch(1);LutCapture.proceed=new CountDownLatch(0);
                s.take();check(l.shotsTaken.poll(3,TimeUnit.SECONDS)==2);LutCapture.latest.host.raw(new Object(),2);
                check(l.shotsReady.poll(3,TimeUnit.SECONDS)==3);
                check(CameraEx.latest.takes==2&&LutCapture.latest.rearms==2);
            }finally{LutCapture.failProcess=false;LutCapture.safeFallback=false;s.close();await(l.closed);}
        }
        ScalarProperties.platform="1.1";
    }
    public static void main(String[] args)throws Exception{
        galleryWork();
        outputChanges();
        lutWork();
        recovery();
        check(CaptureStartup.api("1.1")==1&&CaptureStartup.api("2.10")==10);
        check(CaptureStartup.automaticPreview("2.1.0")&&CaptureStartup.automaticPreview("1.0"));
        for(String version:new String[]{null,"", "1", "1.-1", "bad", "1.999999999999999", "1.2", "2.10"})check(!CaptureStartup.automaticPreview(version));
        earlyShutter();
        startupOrder();
        displayHandoff();
        previewDuringOpen();
        repeatedShots();
        // Legacy loads assets with the camera open; modern still loads before open.
        // Failure/cancellation must release whichever resources have been acquired.
        for(String platform:new String[]{"1.1","2.10"})for(boolean fail:new boolean[]{false,true}){
            ScalarProperties.platform=platform;boolean legacy=platform.equals("1.1");
            int opens=CameraEx.opens;LutCapture.prepareEntered=new CountDownLatch(1);LutCapture.prepareContinue=new CountDownLatch(1);LutCapture.failPrepare=fail;
            Listener listener=new Listener();CameraSession session=new CameraSession(new Context(),listener);
            session.open(new SurfaceHolder(){});session.prepare();
            if(legacy){await(listener.prepared);session.open(new SurfaceHolder(){});}
            await(LutCapture.prepareEntered);check(CameraEx.opens==opens+(legacy?1:0));
            if(!fail)session.close();LutCapture.prepareContinue.countDown();await(listener.closed);
            check(CameraEx.opens==opens+(legacy?1:0)&&LutCapture.latest.closes==1&&listener.ready.getCount()==1);
            if(legacy)check(CameraEx.latest.releases==1&&CameraEx.latest.camera.releases==1);
            else check(listener.prepared.getCount()==1);
            if(fail)await(listener.failed);
        }
        LutCapture.prepareEntered=null;LutCapture.prepareContinue=null;LutCapture.failPrepare=false;ScalarProperties.platform="1.1";
        // Close while opening, including a blocking vendor open. No setup follows close.
        CameraEx.openEntered=new CountDownLatch(1);CameraEx.openContinue=new CountDownLatch(1);
        Listener l=new Listener();CameraSession s=preparedSession(l);s.open(new SurfaceHolder(){});
        await(CameraEx.openEntered);s.close();CameraEx.openContinue.countDown();await(l.closed);
        check(CameraEx.latest.releases==1&&CameraEx.latest.camera.releases==1&&l.ready.getCount()==1);
        CameraEx.openEntered=null;CameraEx.openContinue=null;
        // Registration failure releases setup resources and reports its stage.
        LutCapture.failRegister=true;
        l=new Listener();s=preparedSession(l);s.open(new SurfaceHolder(){});await(l.failed);await(l.closed);
        check(CameraEx.latest.releases==1&&LutCapture.latest.closes==1&&l.ready.getCount()==1);
        check(l.error.contains("Registering RAW defaults"));LutCapture.failRegister=false;
        // API 10 keeps explicit preview and requires a callback before registration.
        ScalarProperties.platform="2.10";Camera.automaticPreview=false;
        l=new Listener();s=preparedSession(l);s.open(new SurfaceHolder(){});await(l.previewRequested);
        check(CameraEx.lastOptions.inherit==null&&CameraEx.lastOptions.media==null&&!CameraEx.lastOptions.preview);
        check(LutCapture.latest.registrations==0&&l.ready.getCount()==1);
        CameraEx.latest.sendPreview();CameraEx.latest.sendPreview();await(l.ready);s.close();await(l.closed);
        check(LutCapture.latest.registrations==1);
        l=new Listener();s=preparedSession(l);s.open(new SurfaceHolder(){});await(l.previewRequested);
        s.close();CameraEx.latest.sendPreview();await(l.closed);check(LutCapture.latest.registrations==0);
        l=new Listener();s=preparedSession(l);s.open(new SurfaceHolder(){});await(l.previewRequested);
        check(l.failed.await(12,TimeUnit.SECONDS));await(l.closed);check(l.error.contains("preview-start")&&LutCapture.latest.registrations==0);
        Camera.automaticPreview=true;ScalarProperties.platform="1.1";
        // Exit after AF/request waits for cancellation acknowledgement; late RAW is still released.
        l=new Listener();s=start(l);s.focus(true);s.take();await(l.taken);
        s.focus(false);s.close();await(l.canceled);CameraEx canceled=CameraEx.latest;LutCapture canceledPipe=LutCapture.latest;
        check(canceled.camera.focusCancels==0); // Half release must not cancel AF during a pending shot.
        check(canceled.releases==0&&canceled.cancels==1);
        canceled.shutter.onShutter(1);await(l.closed);check(canceled.releases==1);
        int freed=LutCapture.releases;canceledPipe.host.raw(new Object(),1);check(LutCapture.releases==freed+1);
        // A blocking store/grade worker must not block the camera queue or release its buffers.
        LutCapture.entered=new CountDownLatch(1);LutCapture.proceed=new CountDownLatch(1);
        l=new Listener();s=start(l);s.open(new SurfaceHolder(){});s.take();await(l.taken);
        CameraEx ex=CameraEx.latest;LutCapture pipe=LutCapture.latest;
        pipe.host.raw(new Object(),1);await(LutCapture.entered);s.close();await(l.closeRequest);
        check(ex.releases==0&&pipe.closes==0&&l.closed.getCount()==1);
        ex.shutter.onShutter(1); // Late cancellation cannot discard owned RAW.
        LutCapture.proceed.countDown();await(l.closed);check(ex.releases==1&&pipe.closes==1&&l.image==null);
        // A complete shot publishes an owned thumbnail, and a late shutter cannot overwrite Complete.
        LutCapture.entered=new CountDownLatch(1);LutCapture.proceed=new CountDownLatch(1);
        l=new Listener();s=start(l);s.take();await(l.taken);pipe=LutCapture.latest;
        pipe.host.raw(new Object(),1);await(LutCapture.entered);LutCapture.proceed.countDown();await(l.complete);
        l.shotsReady.take();check(l.shotsReady.poll(3,TimeUnit.SECONDS)==2);
        check(l.image!=null&&!l.image.recycled);l.image.recycle();CameraEx.latest.shutter.onShutter(1);s.close();await(l.closed);
        check(pipe.closes==1&&"Ready".equals(l.lastStage));
        // A RAW arriving inside native teardown is queued before quit and must be drained.
        l=new Listener();s=start(l);LutCapture.emitOnClose=true;LutCapture.rawFreed=new CountDownLatch(1);
        s.close();await(l.closed);await(LutCapture.rawFreed);LutCapture.rawFreed=null;
        // Closing before any surface/open is idempotent.
        l=new Listener();s=new CameraSession(new Context(),l);s.close();await(l.closed);s.close();check(s.released());
        System.out.println("PASS actual async session: legacy plain display / modern Sony graphics selection, early press/release never reaches camera, legacy camera-before-LUT, modern LUT-before-camera, display acknowledgement/cancellation, automatic-preview baseline without replayed notification, duplicate callbacks, setup failures, pending-shot focus guard, close before/during open, blocked processing responsiveness, deferred release, stale result cleanup, complete image transfer");
    }
    static void lutWork()throws Exception{
        for(String platform:new String[]{"1.1","2.10"})for(final boolean close:new boolean[]{false,true}){
            ScalarProperties.platform=platform;final Listener listener=new Listener();CameraSession s=start(listener);listener.shotsReady.take();
            final CountDownLatch entered=new CountDownLatch(1),proceed=new CountDownLatch(1),done=new CountDownLatch(1),rejected=new CountDownLatch(1);
            final LutCapture pipe=LutCapture.latest;CameraEx ex=CameraEx.latest;
            s.lutTask(new CameraSession.LutTask(){public void run(LutCapture capture,java.util.Map<String,java.util.Map<String,String>> capabilities,boolean matrix)throws Exception{
                check(capture==pipe&&Thread.currentThread().getName().equals("lite-process"));entered.countDown();await(proceed);
                if(!close)throw new java.io.IOException("fixture bad LUT");
            }public void done(String error){check(close?error==null:error.contains("fixture bad LUT"));done.countDown();}});
            await(entered);s.take();s.focus(true);
            s.lutTask(new CameraSession.LutTask(){public void run(LutCapture c,java.util.Map<String,java.util.Map<String,String>> capabilities,boolean matrix){throw new AssertionError("concurrent LUT task");}public void done(String error){check(error.contains("busy"));rejected.countDown();}});
            await(rejected);check(ex.takes==0&&ex.camera.focusRequests==0&&pipe.closes==0);
            if(close){s.close();await(listener.closeRequest);check(ex.releases==0&&pipe.closes==0);}
            proceed.countDown();await(done);
            if(!close){check(listener.shotsReady.poll(3,TimeUnit.SECONDS)==2);s.close();}
            await(listener.closed);check(ex.releases==1&&pipe.closes==1);
        }
        ScalarProperties.platform="1.1";
        // A pending exposure owns the pipeline: LUT work must not enter it.
        final Listener l=new Listener();CameraSession s=start(l);s.take();await(l.taken);final CountDownLatch refused=new CountDownLatch(1);
        s.lutTask(new CameraSession.LutTask(){public void run(LutCapture c,java.util.Map<String,java.util.Map<String,String>> capabilities,boolean matrix){throw new AssertionError("LUT task during shot");}public void done(String error){check(error.contains("busy"));refused.countDown();}});
        await(refused);s.close();await(l.canceled);CameraEx.latest.shutter.onShutter(1);await(l.closed);
        System.out.println("PASS LUT worker ownership: capture exclusion, serialized tasks, failure recovery, camera-queue responsiveness and deferred close");
    }
    static void outputChanges()throws Exception{
        Listener listener=new Listener();CameraSession session=start(listener);final LutCapture pipe=LutCapture.latest;
        final BlockingQueue<String> changes=new LinkedBlockingQueue<String>();
        CameraSession.OutputChange done=new CameraSession.OutputChange(){public void done(String error){changes.add(error==null?"ok":error);}};
        session.outputs(true,false,done);check("ok".equals(changes.poll(3,TimeUnit.SECONDS))&&pipe.saveOriginal&&!pipe.shotOriginal);
        session.take();await(listener.taken);check(pipe.shotOriginal&&!pipe.shotRaw&&pipe.outputArms==1);
        session.outputs(false,true,done);check(changes.poll(3,TimeUnit.SECONDS).contains("busy")&&pipe.saveOriginal&&!pipe.saveRaw);
        session.close();await(listener.canceled);CameraEx.latest.shutter.onShutter(1);await(listener.closed);
        session.outputs(false,true,done);check(changes.poll(3,TimeUnit.SECONDS).contains("closed"));
        listener=new Listener();session=start(listener);LutCapture.failOutputArm=true;
        try{session.take();await(listener.failed);check(CameraEx.latest.takes==0);}
        finally{LutCapture.failOutputArm=false;session.close();await(listener.closed);}
        System.out.println("PASS output controls: worker ordering, next-shot snapshot, busy/closed rejection and registration failure prevents exposure");
    }
    static void galleryWork()throws Exception{
        final BlockingQueue<String> replies=new LinkedBlockingQueue<String>();
        CameraSession.GalleryChange done=new CameraSession.GalleryChange(){public void done(String error){replies.add(error==null?"ok":error);}};
        Listener listener=new Listener();CameraSession session=start(listener);CameraEx camera=CameraEx.latest;
        session.gallery(true,done);check("ok".equals(replies.poll(3,TimeUnit.SECONDS)));
        session.take();session.focus(true);session.gallery(true,done);
        check(replies.poll(3,TimeUnit.SECONDS).contains("busy")&&camera.takes==0&&camera.camera.focusRequests==0&&camera.releases==0);
        session.gallery(false,done);check("ok".equals(replies.poll(3,TimeUnit.SECONDS)));
        session.take();await(listener.taken);check(camera.takes==1);
        session.gallery(true,done);check(replies.poll(3,TimeUnit.SECONDS).contains("busy"));
        session.close();await(listener.canceled);camera.shutter.onShutter(1);await(listener.closed);
        session.gallery(true,done);check(replies.poll(3,TimeUnit.SECONDS).contains("closed"));
        listener=new Listener();session=start(listener);session.gallery(true,done);check("ok".equals(replies.poll(3,TimeUnit.SECONDS)));
        session.close();await(listener.closed);check(CameraEx.latest.releases==1);
        System.out.println("PASS gallery camera gate: idle-only entry, no capture/focus while browsing, retained session return, pending/closed rejection, pause teardown");
    }
}
