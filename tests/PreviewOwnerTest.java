package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.*;

public final class PreviewOwnerTest {
    static void check(boolean v){if(!v)throw new AssertionError();}
    static class Driver implements PreviewOwner.Driver {
        Map<String,String> p=StylePreviewTest.parameters();Map<String,Map<String,String>> styles=new LinkedHashMap<String,Map<String,String>>();
        boolean fail,failRestore,matrix;int restores;
        Driver(){for(String name:p.get("color-mode-values").split(",")){Map<String,String> v=new LinkedHashMap<String,String>();v.put("contrast",name.equals("vivid")?"2":"0");v.put("saturation","1");v.put("sharpness","-1");styles.put(name,v);}p.putAll(styles.get("standard"));}
        public Map<String,String> read(){return new TreeMap<String,String>(p);}
        public void write(Map<String,String> v)throws Exception{
            if(failRestore&&v.containsKey("color-mode"))throw new IOException("restore blocked");
            if(v.containsKey("color-mode")){p.putAll(styles.get(v.get("color-mode")));p.put("color-mode",v.get("color-mode"));}
            p.putAll(v);for(String k:new String[]{"contrast","saturation","sharpness"})if(v.containsKey(k))styles.get(p.get("color-mode")).put(k,v.get(k));
            if(fail&&v.containsKey("light-balance-for-white-balance")){fail=false;throw new IOException("partial write");}
        }
        public void snapshotMatrix(){}
        public void matrix(NativePreviewProfile fit)throws Exception{matrix=true;if(fail){fail=false;throw new IOException("gamma attach failed");}}
        public void restoreMatrix()throws Exception{if(failRestore)throw new IOException("detach failed");matrix=false;restores++;}
    }
    static final class TonalDriver extends Driver {
        TonalDriver(){
            p.put("color-mode-values",p.get("color-mode-values")+",mono,sepia");
            for(String name:new String[]{"mono","sepia"}){Map<String,String> v=new LinkedHashMap<String,String>();v.put("contrast","1");v.put("sharpness","-1");styles.put(name,v);}
        }
        public Map<String,String> read(){Map<String,String> v=super.read();if(StylePreview.tonal(v.get("color-mode")))v.remove("saturation");return v;}
        public void write(Map<String,String> v)throws Exception{
            String name=v.containsKey("color-mode")?v.get("color-mode"):p.get("color-mode");
            if(StylePreview.tonal(name)&&v.containsKey("saturation"))throw new IOException("Inactive saturation was written");super.write(v);
        }
    }
    public static void main(String[] args)throws Exception{
        Driver d=new Driver();PreviewOwner owner=new PreviewOwner(d);Map<String,String> before=d.read();String styles=d.styles.toString();
        check(owner.capabilities(d.styles.keySet()).size()==6&&!owner.active());check(before.equals(d.read())&&styles.equals(d.styles.toString()));
        StylePreview.Fit fit=new StylePreview.Fit("vivid",new int[]{-2,-3,4,-5},0,0);
        owner.apply(fit);check(owner.active()&&d.p.get("color-mode").equals("vivid"));owner.restore();check(before.equals(d.read())&&styles.equals(d.styles.toString()));
        d.fail=true;try{owner.apply(fit);throw new AssertionError();}catch(IOException expected){}check(!owner.active()&&before.equals(d.read())&&styles.equals(d.styles.toString()));
        owner.apply(fit);d.failRestore=true;try{owner.restore();throw new AssertionError();}catch(IOException expected){}check(owner.active());
        try{owner.apply(fit);throw new AssertionError();}catch(IllegalStateException expected){}
        d.failRestore=false;owner.restore();check(before.equals(d.read()));
        // Each transaction adopts the user's current capture baseline, not startup values.
        d.p.put("light-balance-for-white-balance","3");owner.apply(fit);owner.restore();check(d.p.get("light-balance-for-white-balance").equals("3"));
        owner.apply((NativePreviewProfile)null);check(d.matrix&&owner.active());d.failRestore=true;
        try{owner.restore();throw new AssertionError();}catch(IOException expected){}check(owner.active()&&d.matrix);
        d.failRestore=false;owner.restore();check(!d.matrix&&!owner.active()&&d.restores==1);
        d.fail=true;try{owner.apply((NativePreviewProfile)null);throw new AssertionError();}catch(IOException expected){}check(!d.matrix&&!owner.active());
        for(String starting:new String[]{"standard","mono","sepia"}){
            TonalDriver td=new TonalDriver();td.write(Collections.singletonMap("color-mode",starting));owner=new PreviewOwner(td);
            before=td.read();styles=td.styles.toString();check(owner.capabilities(td.styles.keySet()).size()==8&&!owner.active());
            check(before.equals(td.read())&&styles.equals(td.styles.toString()));
            for(String name:new String[]{"mono","sepia","vivid"}){
                fit=new StylePreview.Fit(name,new int[]{-2,0,3,-4},0,0);owner.apply(fit);check(owner.active());owner.restore();
                check(before.equals(td.read())&&styles.equals(td.styles.toString()));
            }
            td.fail=true;try{owner.apply(new StylePreview.Fit("mono",new int[]{2,0,4,5},0,0));throw new AssertionError();}catch(IOException expected){}
            check(!owner.active()&&before.equals(td.read())&&styles.equals(td.styles.toString()));
        }
        System.out.println("PASS preview ownership: colour/tonal styles and absent saturation, style-local originals, partial writes, retained failed rollback, user rebasing and matrix detach failures");
    }
}
