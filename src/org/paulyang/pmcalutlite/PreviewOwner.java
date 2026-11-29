package org.paulyang.pmcalutlite;

import java.io.IOException;
import java.util.*;

/** Camera-worker transaction. A failed rollback retains ownership and blocks exposure. */
final class PreviewOwner {
    interface Driver {
        Map<String,String> read()throws Exception;
        void write(Map<String,String> values)throws Exception;
        void snapshotMatrix()throws Exception;
        void matrix(NativePreviewProfile fit)throws Exception;
        void restoreMatrix()throws Exception;
    }
    private final Driver driver;
    private Map<String,String> baseline;
    private final Map<String,Map<String,String>> originals=new LinkedHashMap<String,Map<String,String>>();
    private boolean matrix;
    PreviewOwner(Driver driver){this.driver=driver;}
    boolean active(){return baseline!=null;}
    private static Map<String,String> fields(Map<String,String> p,String... keys){
        Map<String,String> out=new LinkedHashMap<String,String>();for(String key:keys)if(p.get(key)!=null&&!("saturation".equals(key)&&StylePreview.tonal(p.get("color-mode"))))out.put(key,p.get(key));return out;
    }
    private void begin()throws Exception{
        if(active())throw new IllegalStateException("Preview already owns camera settings");
        baseline=driver.read();originals.clear();remember(baseline);
    }
    private void remember(Map<String,String> p){
        String name=p.get("color-mode");if(name!=null&&!originals.containsKey(name))originals.put(name,fields(p,"contrast","saturation","sharpness"));
    }
    private void style(String name)throws Exception{
        driver.write(Collections.singletonMap("color-mode",name));
        Map<String,String> p=driver.read();if(!name.equals(p.get("color-mode")))throw new IOException("Creative Style refused: "+name);remember(p);
    }
    Map<String,Map<String,String>> capabilities(Set<String> calibrated)throws Exception{
        Map<String,Map<String,String>> out=new LinkedHashMap<String,Map<String,String>>();
        String supported=StylePreview.value(driver.read(),"color-mode-values");
        for(String name:supported.split(","))if(calibrated.contains(name)){
            begin();
            try{style(name);Map<String,String> p=driver.read();p.put("color-mode-values",name);out.put(name,p);}
            catch(Exception unavailable){/* An advertised style may be unavailable in this exposure mode. */}
            finally{restore();}
        }
        return out;
    }
    void apply(StylePreview.Fit fit)throws Exception{
        begin();
        try{
            style(fit.style);Map<String,String> values=new LinkedHashMap<String,String>();
            for(int i=0;i<4;i++)if(i!=1||fit.saturationActive)values.put(StylePreview.AXES[i],String.valueOf(fit.values[i]));
            driver.write(values);verify(values);
        }catch(Exception e){restore();throw e;}
    }
    void apply(NativePreviewProfile fit)throws Exception{
        if(active())throw new IllegalStateException("Preview already owns camera settings");
        driver.snapshotMatrix();baseline=driver.read();matrix=true;
        try{driver.matrix(fit);}catch(Exception e){restore();throw e;}
    }
    private void verify(Map<String,String> values)throws Exception{
        Map<String,String> actual=driver.read();for(Map.Entry<String,String> e:values.entrySet())
            if(!e.getValue().equals(actual.get(e.getKey())))throw new IOException("Preview readback mismatch: "+e.getKey());
    }
    void restore()throws Exception{
        if(!active())return;
        if(matrix)driver.restoreMatrix();
        else{
            for(Map.Entry<String,Map<String,String>> e:originals.entrySet()){
                Map<String,String> style=Collections.singletonMap("color-mode",e.getKey());
                driver.write(style);verify(style);driver.write(e.getValue());verify(e.getValue());
            }
            Map<String,String> values=fields(baseline,"color-mode","contrast","saturation","sharpness",
                "light-balance-for-white-balance","color-compensation-for-white-balance");
            if(values.containsKey("color-mode"))driver.write(Collections.singletonMap("color-mode",values.get("color-mode")));
            driver.write(values);verify(values);
        }
        baseline=null;matrix=false;originals.clear();
    }
}
