package org.paulyang.pmcalutlite;

import android.hardware.Camera;
import android.os.Handler;
import com.sony.scalar.hardware.CameraEx;
import java.lang.reflect.*;
import java.util.concurrent.*;

/** Actual coordinator, manually controlled preview-start notifications. */
public final class PreviewSessionTest {
    static void check(boolean v){if(!v)throw new AssertionError();}
    static Object field(CameraSession s,String name)throws Exception{Field f=CameraSession.class.getDeclaredField(name);f.setAccessible(true);return f.get(s);}
    static void fence(CameraSession s)throws Exception{final CountDownLatch done=new CountDownLatch(1);((Handler)field(s,"work")).post(new Runnable(){public void run(){done.countDown();}});CameraSessionTest.await(done);}
    static void arm(final CameraSession s)throws Exception{
        final Handler work=(Handler)field(s,"work");final CountDownLatch done=new CountDownLatch(1);final Throwable[] failure={null};
        work.post(new Runnable(){public void run(){try{
            CameraEx ex=CameraEx.latest;
            for(java.util.Map.Entry<String,String> e:StylePreviewTest.parameters().entrySet())ex.camera.actual.set(e.getKey(),e.getValue());
            ((PreviewOwner)field(s,"previewOwner")).apply(new StylePreview.Fit("vivid",new int[]{2,1,3,-2},0,0));
        }catch(Throwable e){failure[0]=e;}finally{done.countDown();}}});CameraSessionTest.await(done);if(failure[0]!=null)throw new AssertionError(failure[0]);
    }
    static void waitPreview(CameraSessionTest.Listener listener,String text)throws Exception{
        long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
        while(System.nanoTime()<until){String next=listener.previewTexts.poll(100,TimeUnit.MILLISECONDS);if(next!=null&&next.contains(text))return;}
        throw new AssertionError("Missing preview status "+text+" / "+listener.error);
    }
    static void capabilities(final CameraSession s,final boolean refresh)throws Exception{
        final CountDownLatch done=new CountDownLatch(1);final Throwable[] failure={null};
        ((Handler)field(s,"work")).post(new Runnable(){public void run(){try{
            Method method=CameraSession.class.getDeclaredMethod("previewCapabilities",java.util.Map.class,boolean.class);method.setAccessible(true);
            method.invoke(s,((PreviewCamera)field(s,"previewCamera")).read(),refresh);
        }catch(Throwable e){failure[0]=e;}finally{done.countDown();}}});
        CameraSessionTest.await(done);if(failure[0]!=null)throw new AssertionError(failure[0]);
    }
    static NativePreviewProfile matrix()throws Exception{
        String digest="aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        StringBuilder text=new StringBuilder("SONY_PREVIEW_V2\n"+digest+"\nmatrix_gamma\n1 1 2 3 4\n1024 0 0 0 1024 0 0 0 1024\n");
        for(int i=0;i<1024;i++)text.append(i).append(' ');
        return NativePreviewProfile.read(new java.io.ByteArrayInputStream(text.toString().getBytes("US-ASCII")),digest);
    }
    static void startupInfo()throws Exception{
        java.io.InputStream in=new java.io.FileInputStream("android-assets/A7II.CAL");try{LutCapture.previewModel=new StylePreview(in);}finally{in.close();}
        LutCapture.startupParameters=StylePreviewTest.parameters();LutCapture.startupParameters.put("scene-mode","manual-exposure");
        try{
            for(boolean close:new boolean[]{false,true}){
                LutCapture.infoMissing=true;LutCapture.infoSaveEntered=new CountDownLatch(1);LutCapture.infoSaveContinue=new CountDownLatch(1);
                CameraSessionTest.Listener l=new CameraSessionTest.Listener();CameraSession s=CameraSessionTest.preparedSession(l);
                s.open(new android.view.SurfaceHolder(){});
                try{
                    CameraSessionTest.await(LutCapture.infoSaveEntered);CameraEx ex=CameraEx.latest;
                    check(l.ready.getCount()==1&&LutCapture.latest.capabilityScans==1&&LutCapture.latest.fitModes.isEmpty());
                    check(ex.camera.styleWrites>6&&ex.camera.actual.get("color-mode").equals("standard"));
                    s.take();s.focus(true);fence(s);check(ex.takes==0&&ex.camera.focusRequests==0);
                    if(close){s.close();CameraSessionTest.await(l.closeRequest);check(LutCapture.latest.closes==0);}
                    LutCapture.infoSaveContinue.countDown();
                    if(close){CameraSessionTest.await(l.closed);check(l.ready.getCount()==1);}
                    else{
                        CameraSessionTest.await(l.ready);check(LutCapture.latest.infoSaves==1&&LutCapture.latest.fitModes.isEmpty());
                        int scans=LutCapture.latest.capabilityScans;
                        PreviewFit fit=new PreviewFit();fit.styles.add(new StylePreview.Fit("vivid",new int[]{1,1,0,0},1,2));LutCapture.previewResult=fit;
                        s.selectPreview(1);waitPreview(l,"Style ~");check(LutCapture.latest.capabilityScans==scans);
                    }
                }finally{LutCapture.infoSaveContinue.countDown();s.close();CameraSessionTest.await(l.closed);LutCapture.previewResult=null;}
            }
            LutCapture.infoSaveEntered=null;LutCapture.infoSaveContinue=null;
            // Existing file: no startup scan, even with live preview Off.
            LutCapture.infoMissing=false;CameraSessionTest.Listener l=new CameraSessionTest.Listener();CameraSession s=CameraSessionTest.start(l);
            try{check(LutCapture.latest.capabilityScans==0&&LutCapture.latest.infoSaves==0&&CameraEx.latest.camera.styleWrites==0);}
            finally{s.close();CameraSessionTest.await(l.closed);}
            // A failed SD write is reported but a restored camera can still become ready.
            LutCapture.infoMissing=true;LutCapture.failInfoSave=true;l=new CameraSessionTest.Listener();s=CameraSessionTest.start(l);
            try{check(LutCapture.latest.capabilityScans==1&&LutCapture.latest.infoSaves==1&&LutCapture.infoMissing&&CameraEx.latest.camera.actual.get("color-mode").equals("standard"));}
            finally{s.close();CameraSessionTest.await(l.closed);}
        }finally{LutCapture.previewModel=null;LutCapture.startupParameters=null;LutCapture.infoMissing=false;LutCapture.failInfoSave=false;LutCapture.infoSaveEntered=null;LutCapture.infoSaveContinue=null;}
        System.out.println("PASS first-start capabilities: before Ready even with preview Off, worker publication, early shutter exclusion, no scan with file, write failure and close during save");
    }
    public static void main(String[] args)throws Exception{
        CameraSessionTest.Listener l=new CameraSessionTest.Listener();CameraSession s=CameraSessionTest.start(l);CameraEx ex=CameraEx.latest;
        try{
            CameraEx.PreviewStartListener stale=ex.preview;arm(s);Camera.automaticPreview=false;
            s.focus(true);fence(s);check(ex.camera.focusRequests==0&&ex.takes==0&&ex.camera.actual.get("color-mode").equals("standard"));
            stale.onPreviewStart();fence(s);check(ex.camera.focusRequests==0);
            // Full shutter during S1 restoration is retained once, not lost or fired early.
            s.take();fence(s);check(ex.takes==0&&LutCapture.latest.outputArms==0);
            ex.sendPreview();CameraSessionTest.await(l.taken);check(ex.takes==1&&LutCapture.latest.outputArms==1);
            s.close();CameraSessionTest.await(l.canceled);ex.shutter.onShutter(1);CameraSessionTest.await(l.closed);
        }finally{Camera.automaticPreview=true;s.close();}
        l=new CameraSessionTest.Listener();s=CameraSessionTest.start(l);ex=CameraEx.latest;
        try{
            arm(s);Camera.automaticPreview=false;s.focus(true);fence(s);s.focus(false);fence(s);ex.sendPreview();fence(s);fence(s);
            check(ex.camera.focusRequests==0&&ex.takes==0); // Released S1 must not autofocus later.
            arm(s);s.menuState(true);fence(s);check(ex.camera.actual.get("color-mode").equals("standard"));
            s.menuState(false);fence(s);arm(s);s.close();CameraSessionTest.await(l.closed);check(ex.camera.actual.get("color-mode").equals("standard"));
        }finally{Camera.automaticPreview=true;s.close();}
        // Real mode selection applies a worker-produced fit and skips unavailable matrix mode.
        l=new CameraSessionTest.Listener();s=CameraSessionTest.start(l);ex=CameraEx.latest;
        try{
            for(java.util.Map.Entry<String,String> e:StylePreviewTest.parameters().entrySet())ex.camera.actual.set(e.getKey(),e.getValue());
            PreviewFit result=new PreviewFit();result.styles.add(new StylePreview.Fit("vivid",new int[]{1,2,3,4},1.2,3.4));LutCapture.previewResult=result;
            s.cyclePreview();waitPreview(l,"Style ~ MAE 1.2");check(ex.camera.actual.get("color-mode").equals("vivid"));
            check(!l.previewWarning); // Fitted offsets must not be mistaken for the user's baseline.
            s.cyclePreview();waitPreview(l,"0:Preview off");check(ex.camera.actual.get("color-mode").equals("standard"));
            s.selectPreview(1);waitPreview(l,"Style ~ MAE 1.2");
            s.selectPreview(2);waitPreview(l,"Style ~ MAE 1.2");check(((Integer)field(s,"previewMode"))==1);
            s.selectPreview(0);waitPreview(l,"0:Preview off");check(ex.camera.actual.get("color-mode").equals("standard"));
            s.selectPreview(1);waitPreview(l,"Style ~ MAE 1.2");s.menuState(true);fence(s);check(ex.camera.actual.get("color-mode").equals("standard"));
            s.menuState(false);waitPreview(l,"Style ~ MAE 1.2");
            s.selectPreview(0);waitPreview(l,"0:Preview off");ex.camera.actual.set("contrast","2");ex.camera.actual.set("whitebalance","auto");
            s.selectPreview(1);waitPreview(l,"Expected Standard");check(l.previewWarning);
            s.selectPreview(0);waitPreview(l,"0:Preview off");check(!l.previewWarning&&ex.camera.actual.get("contrast").equals("2")&&ex.camera.actual.get("whitebalance").equals("auto"));
        }finally{LutCapture.previewResult=null;s.close();CameraSessionTest.await(l.closed);}
        // Capability lookup must avoid the native style sweep; forced export still refreshes.
        l=new CameraSessionTest.Listener();s=CameraSessionTest.start(l);ex=CameraEx.latest;
        try{
            for(java.util.Map.Entry<String,String> e:StylePreviewTest.parameters().entrySet())ex.camera.actual.set(e.getKey(),e.getValue());
            java.io.InputStream in=new java.io.FileInputStream("android-assets/A7II.CAL");try{LutCapture.previewModel=new StylePreview(in);}finally{in.close();}
            capabilities(s,false);int writes=ex.camera.styleWrites;check(writes>6&&ex.camera.actual.get("color-mode").equals("standard"));
            capabilities(s,false);check(ex.camera.styleWrites==writes);
            ex.camera.actual.set("iso-sensitivity","1600");ex.camera.actual.set("contrast","2");
            capabilities(s,false);check(ex.camera.styleWrites==writes);
            capabilities(s,true);check(ex.camera.styleWrites>writes&&ex.camera.actual.get("contrast").equals("2"));
            writes=ex.camera.styleWrites;ex.camera.actual.set("scene-mode","aperture-priority");capabilities(s,false);check(ex.camera.styleWrites>writes);
        }finally{LutCapture.previewModel=null;s.close();CameraSessionTest.await(l.closed);}
        // Cycling prepares only the destination method; Matrix -> Off does no fit work.
        l=new CameraSessionTest.Listener();s=CameraSessionTest.start(l);ex=CameraEx.latest;
        try{
            for(java.util.Map.Entry<String,String> e:StylePreviewTest.parameters().entrySet())ex.camera.actual.set(e.getKey(),e.getValue());
            ex.camera.actual.set("rgb-matrix-supported","true");ex.camera.actual.set("extended-gamma-table-supported","true");ex.camera.actual.set("rgb-matrix-mode","false");
            ex.camera.actual.set("rgb-matrix","0,0,0,0,0,0,0,0,0");
            PreviewFit fit=new PreviewFit();fit.styles.add(new StylePreview.Fit("vivid",new int[]{1,2,0,0},1,2));fit.matrix=matrix();LutCapture.previewResult=fit;
            s.cyclePreview();waitPreview(l,"Style ~");int scans=LutCapture.latest.capabilityScans;
            s.cyclePreview();waitPreview(l,"Matrix ~");check(LutCapture.latest.capabilityScans==scans);
            s.cyclePreview();waitPreview(l,"0:Preview off");
            fence(s);check(l.previewSelections.isEmpty());
            check(LutCapture.latest.fitModes.equals(java.util.Arrays.asList(1,2))&&ex.camera.actual.get("color-mode").equals("standard")&&ex.gamma==null);
            // An unavailable style still falls through to supported matrix mode.
            fit.styles.clear();s.cyclePreview();waitPreview(l,"Matrix ~");check(LutCapture.latest.fitModes.equals(java.util.Arrays.asList(1,2,1,2)));
            fence(s);check(l.previewSelections.isEmpty());
            // Only accepted Settings selections request persistence; status updates and
            // failed selections never overwrite the user's startup preference.
            s.selectPreview(1);waitPreview(l,"Matrix ~");fence(s);check(l.previewSelections.isEmpty());
            s.selectPreview(2);waitPreview(l,"Matrix ~");fence(s);check(l.previewSelections.poll().equals(2)&&l.previewSelections.isEmpty());
            s.selectPreview(0);waitPreview(l,"0:Preview off");fence(s);check(l.previewSelections.poll().equals(0)&&l.previewSelections.isEmpty());
        }finally{LutCapture.previewResult=null;s.close();CameraSessionTest.await(l.closed);}
        startupInfo();
        System.out.println("PASS actual preview/capture barrier: restored settings, stale callback rejection, queued full press, released half press, menu and close restoration");
        System.out.println("PASS capability lookup: no native style writes on record reuse, explicit refresh and mode-context invalidation");
        System.out.println("PASS destination-only mode cycling: no style preparation for Matrix, no fitting for Off, unavailable-mode fallback");
        System.out.println("PASS preview preferences: hot-key cycles are temporary, accepted Settings choices request saving, refused modes do not");
    }
}
