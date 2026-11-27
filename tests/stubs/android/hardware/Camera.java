package android.hardware;
import android.view.SurfaceHolder;
import java.util.*;
public class Camera {
    public interface ErrorCallback {void onError(int code,Camera camera);}
    public interface AutoFocusCallback {void onAutoFocus(boolean success,Camera camera);}
    public static class Parameters {
        final Map<String,String> values=new LinkedHashMap<String,String>();
        public void set(String key,String value){values.put(key,value);}
        public String get(String key){return values.get(key);}
    }
    public static boolean automaticPreview=true,failPreview;
    public final Parameters actual=new Parameters();public Parameters last;public int releases,previewRequests,focusCancels,focusRequests;
    public boolean previewStarted;public Runnable previewEvent;
    public Parameters getParameters(){return actual;}
    public void setParameters(Parameters p){last=p;actual.values.putAll(p.values);}
    public void setErrorCallback(ErrorCallback cb){}
    public void setPreviewDisplay(SurfaceHolder holder){}
    public void startPreview(){
        previewRequests++;if(failPreview)throw new IllegalStateException("simulated preview failure");
        // startPreview is idempotent; an already-running preview does not replay its event.
        if(!previewStarted&&automaticPreview&&previewEvent!=null)previewEvent.run();
    }
    public void autoFocus(AutoFocusCallback cb){focusRequests++;cb.onAutoFocus(true,this);}
    public void cancelAutoFocus(){focusCancels++;}
    public void release(){releases++;if(releases>1)throw new AssertionError("camera double release");}
}
