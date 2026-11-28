package io.github.englandlobster.lutcamera;
import android.hardware.Camera;
import java.util.LinkedHashMap;
import java.util.Map;

/** Sony CameraEx extends the normal Camera.Parameters map with ISO and metering. */
final class CameraExposureDriver implements ParameterDriver {
    private final Camera camera;
    private Object cameraEx;private boolean partial;
    CameraExposureDriver(Camera camera){this.camera=camera;}
    void partial(Object owner,boolean enabled){cameraEx=owner;partial=enabled;}
    public Map<String,String> read(){
        Map<String,String> result=new LinkedHashMap<String,String>();
        for(String item:camera.getParameters().flatten().split(";")){
            int i=item.indexOf('=');if(i>0)result.put(item.substring(0,i),item.substring(i+1));
        }
        return result;
    }
    public void write(Map<String,String> patch){
        Camera.Parameters p;
        try{p=partial?(Camera.Parameters)cameraEx.getClass().getMethod("createEmptyParameters").invoke(cameraEx):camera.getParameters();}
        catch(Exception e){throw new IllegalStateException("Cannot create partial camera parameters",e);}
        if(partial)p.set("isEmptyParameters","1");
        for(Map.Entry<String,String> e:patch.entrySet())p.set(e.getKey(),e.getValue());
        camera.setParameters(p);
    }
}
