package org.paulyang.pmcalutlite;

import android.hardware.Camera;
import java.util.LinkedHashMap;
import java.util.Map;

/** Camera-worker-only reflection adapter; no parameter or native-setting writes. */
final class CameraSettingsReader {
    private String scene;
    private String isoSetting;
    private int autoIso;
    void autoIso(int value){if(isoSetting==null||"0".equals(isoSetting))autoIso=Math.max(0,value);}
    private String[] bindings;
    private String dials="Not read yet",input="Native camera controls active";
    private final NativeBindings.Source source=new NativeBindings.Source(){
        public Integer logic(int key,int category){return integer("com.sony.scalar.sysutil.ScalarInput","getKeyLogicCode",new Class<?>[]{int.class,int.class,int.class},new Object[]{key,1,category});}
        public Integer custom(int key){
            try{int[] value=(int[])Class.forName("com.sony.scalar.sysutil.didep.Settings").getMethod("getKeyFunction",int[].class).invoke(null,new Object[]{new int[]{key}});
                return value!=null&&value.length==1?value[0]:null;
            }catch(Exception e){return null;}catch(LinkageError e){return null;}
        }
        public Integer setting(String name){return integer("com.sony.scalar.sysutil.didep.Settings",name,new Class<?>[0],new Object[0]);}
        public Integer status(int key){
            try{Object status=Class.forName("com.sony.scalar.sysutil.ScalarInput").getMethod("getKeyStatus",int.class).invoke(null,key);
                return status!=null&&status.getClass().getField("valid").getInt(status)==1?status.getClass().getField("status").getInt(status):null;
            }catch(Exception e){return null;}catch(LinkageError e){return null;}
        }
    };
    private static Integer integer(String type,String method,Class<?>[] signature,Object[] args){
        try{return (Integer)Class.forName(type).getMethod(method,signature).invoke(null,args);}
        catch(Exception e){return null;}catch(LinkageError e){return null;}
    }
    CameraSettings read(Camera camera,boolean refresh,int key){
        Camera.Parameters p=camera.getParameters();Map<String,String> values=new LinkedHashMap<String,String>();
        for(String name:CameraSettings.KEYS)values.put(name,p.get(name));
        String iso=p.get("iso-sensitivity");
        if(isoSetting!=null&&!isoSetting.equals(iso))autoIso=0;isoSetting=iso;
        values.put("auto-iso","0".equals(iso)&&autoIso>0?Integer.toString(autoIso):null);
        Integer grid=source.setting("getGridLine");values.put("grid-line",grid==null?null:grid.toString());
        String current=p.get("scene-mode");int mode=NativeBindings.mode(current);
        if(bindings==null||refresh||!(current==null?scene==null:current.equals(scene))){
            scene=current;bindings=new String[NativeBindings.KEYS.length];
            for(int i=0;i<bindings.length;i++)bindings[i]=NativeBindings.describe(source,NativeBindings.KEYS[i],mode);
            dials="Raw: swap="+source.setting("getDialSetting")+" EV dial="+source.setting("getDialExposureCompensation")+
                " EV="+source.status(620)+" mode="+source.status(572);
        }
        if(key>=0)input=NativeBindings.keyName(key)+": "+(NativeBindings.modeKey(key)?"firmware mode readback":NativeBindings.describe(source,key,mode))+" / read only";
        return new CameraSettings(values,bindings,input,dials.replace("null","--"));
    }
}
