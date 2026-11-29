package android.hardware;
import android.view.SurfaceHolder;
import java.util.*;
public class Camera {
    public interface ErrorCallback {void onError(int code,Camera camera);}
    public interface AutoFocusCallback {void onAutoFocus(boolean success,Camera camera);}
    public static class Parameters {
        final Map<String,String> values=new LinkedHashMap<String,String>();
        public void set(String key,String value){values.put(key,value);}
        public void remove(String key){values.remove(key);}
        public String get(String key){return values.get(key);}
        public String flatten(){StringBuilder s=new StringBuilder();for(Map.Entry<String,String> e:values.entrySet())s.append(e.getKey()).append('=').append(e.getValue()).append(';');return s.toString();}
        public void setFocusMode(String mode){set("focus-mode",mode);}
        public String getFocusMode(){return get("focus-mode");}
    }
    public static boolean automaticPreview=true,failPreview;
    public final Parameters actual=new Parameters();public Parameters last;public int releases,previewRequests,focusCancels,focusRequests;
    public boolean previewStarted;public Runnable previewEvent;public volatile int reads;
    public Parameters getParameters(){reads++;Parameters copy=new Parameters();copy.values.putAll(actual.values);return copy;}
    public final Set<String> refusedFocusAreas=new HashSet<String>();
    public final Map<String,String> focusAliases=new HashMap<String,String>();
    public int isoWrites,styleWrites;
    public void setParameters(Parameters p){
        if(p.get("color-mode")!=null)styleWrites++;
        if(refusedFocusAreas.contains(p.get("focus-area-type")))throw new IllegalStateException("focus area refused");
        if(p.get("iso-sensitivity")!=null)isoWrites++;last=p;actual.values.putAll(p.values);
        String alias=focusAliases.get(p.get("focus-area-type"));if(alias!=null)actual.set("focus-area-type",alias);
    }
    public void setErrorCallback(ErrorCallback cb){}
    public void setPreviewDisplay(SurfaceHolder holder){}
    public void startPreview(){
        previewRequests++;if(failPreview)throw new IllegalStateException("simulated preview failure");
        // startPreview is idempotent; an already-running preview does not replay its event.
        if(!previewStarted&&automaticPreview&&previewEvent!=null)previewEvent.run();
    }
    public void autoFocus(AutoFocusCallback cb){focusRequests++;cb.onAutoFocus(true,this);}
    public void stopPreview(){previewStarted=false;}
    public void cancelAutoFocus(){focusCancels++;}
    public void release(){releases++;if(releases>1)throw new AssertionError("camera double release");}
}
