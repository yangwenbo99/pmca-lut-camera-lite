package org.paulyang.pmcalutlite;

import android.hardware.Camera;
import java.util.*;

/** Native API adapter; matrix driver derived from the original GPL LUT Camera. */
final class PreviewCamera implements PreviewOwner.Driver {
    private final Camera camera;private final Object ex;private final boolean partial;
    private CameraNativePreviewDriver matrix;
    PreviewCamera(Camera camera,Object ex,boolean partial){this.camera=camera;this.ex=ex;this.partial=partial;}
    public Map<String,String> read(){
        Map<String,String> p=new TreeMap<String,String>();for(String part:camera.getParameters().flatten().split(";")){
            int at=part.indexOf('=');if(at>0)p.put(part.substring(0,at),part.substring(at+1));
        }return p;
    }
    public void write(Map<String,String> values)throws Exception{
        if(values.isEmpty())return;
        Camera.Parameters p=partial?(Camera.Parameters)ex.getClass().getMethod("createEmptyParameters").invoke(ex):camera.getParameters();
        if(partial)p.set("isEmptyParameters","1");
        for(Map.Entry<String,String> e:values.entrySet())p.set(e.getKey(),e.getValue());camera.setParameters(p);
    }
    public void snapshotMatrix()throws Exception{
        if(matrix==null)matrix=new CameraNativePreviewDriver(ex,camera);matrix.snapshot();
    }
    public void matrix(NativePreviewProfile fit)throws Exception{matrix.applyMatrix(fit.matrix);matrix.applyGamma(fit.gamma);matrix.verifyApplied(fit.matrix,fit.gamma);}
    public void restoreMatrix()throws Exception{
        matrix.restoreGamma();matrix.restoreMatrix();matrix.verifyBaseline();matrix.releaseOwned();
    }
    void cameraReleased()throws Exception{if(matrix!=null)matrix.cameraReleased();}
    boolean matrixSupported(){Map<String,String> p=read();return "true".equals(p.get("rgb-matrix-supported"))&&"true".equals(p.get("extended-gamma-table-supported"));}
}
