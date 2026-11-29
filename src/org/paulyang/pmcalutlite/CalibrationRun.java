package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.*;

/** Camera-worker ownership of a calibration run; manifest is flushed before every exposure. */
final class CalibrationRun {
    interface Driver {
        Map<String,String> read()throws Exception;
        void write(Map<String,String> values)throws Exception;
        long now();
    }
    private static final String[] FIXED={"scene-mode","iso-sensitivity","whitebalance","color-temperture-white-balance",
        "shutter-speed-nume","shutter-speed-deno","aperture","focus-mode","picture-size","jpeg-quality"};
    final File directory;
    final List<CalibrationPlan.Shot> shots;
    private final Driver driver;
    private final Map<String,String> initial,restore=new LinkedHashMap<String,String>(),base=new LinkedHashMap<String,String>();
    private final Map<String,Map<String,String>> styleRestore=new LinkedHashMap<String,Map<String,String>>();
    private final FileOutputStream stream;
    private final Writer writer;
    private final long started;
    private long shotAt;
    private int index,completed;
    private boolean inFlight,changed,finished;
    private String stop;
    CalibrationRun(Driver driver,File root,String identity)throws Exception{
        this(driver,root,identity,false);
    }
    CalibrationRun(Driver driver,File root,String identity,boolean allStyles)throws Exception{
        this.driver=driver;started=driver.now();initial=driver.read();
        require("manual-exposure".equals(initial.get("scene-mode")),"Set the mode dial to M before starting");
        require("manual".equals(initial.get("focus-mode")),"Focus the chart, then select MF before starting");
        require(number(initial.get("iso-sensitivity"))>0,"Select a fixed ISO before starting");
        require(initial.get("whitebalance")!=null&&!"auto".equals(initial.get("whitebalance")),"Select fixed white balance before starting");
        double n=number(initial.get("shutter-speed-nume")),d=number(initial.get("shutter-speed-deno"));
        require(n>0&&d>0&&n/d<=1,"Select a shutter speed of 1 second or faster");
        shots=CalibrationPlan.create(initial,allStyles);
        base.putAll(shots.get(0).values);
        for(String key:new String[]{"dro-mode","picture-effect","hdr-mode","auto-hdr-mode","flash-mode"})if(initial.get(key)!=null)base.put(key,"off");
        if(initial.get("rgb-matrix-mode")!=null)base.put("rgb-matrix-mode","false");
        for(String key:base.keySet())restore.put(key,initial.get(key));
        if(CalibrationPlan.tonal(initial.get(CalibrationPlan.STYLE)))restore.remove(CalibrationPlan.SATURATION);
        File parent=new File(root,"LUTLITE/CALIB");
        require(parent.isDirectory()||parent.mkdirs(),"Cannot create calibration directory");
        File selected=null;
        for(int i=1;i<=9999;i++){File candidate=new File(parent,String.format(Locale.US,"RUN%04d",i));if(candidate.mkdir()){selected=candidate;break;}if(!candidate.exists())throw new IOException("Cannot create "+candidate);}
        require(selected!=null,"Calibration run directories are full");directory=selected;
        stream=new FileOutputStream(new File(directory,"SHOTS.TSV"));writer=new OutputStreamWriter(stream,"UTF-8");
        try{
            line("format","lutlite-native-calibration-1");line("identity",clean(identity));line("started_utc_ms",""+System.currentTimeMillis());
            line("plan","design="+(allStyles?"full-1":"core-1")+" shots="+shots.size()+" time_cap=none JPEG=DefaultDevelopFilter; no LUT; GM=magenta-positive");
            line("initial",flatten(initial));line("restore",flatten(restore));
        }catch(Exception e){writer.close();throw e;}
    }
    private static double number(String s){try{return Double.parseDouble(s);}catch(Exception e){return -1;}}
    private static void require(boolean ok,String text)throws IOException{if(!ok)throw new IOException(text);}
    private static String clean(String s){return s==null?"":s.replace('\t',' ').replace('\r',' ').replace('\n',' ');}
    static String flatten(Map<String,String> p){StringBuilder s=new StringBuilder();for(Map.Entry<String,String> e:p.entrySet())s.append(e.getKey()).append('=').append(e.getValue()).append(';');return s.toString();}
    private void line(String kind,String value)throws IOException{writer.write(kind+"\t"+(driver.now()-started)+"\t"+value.replace('\r',' ').replace('\n',' ')+"\n");writer.flush();stream.getFD().sync();}
    int completed(){return completed;}
    boolean complete(){return finished&&stop==null&&completed==shots.size();}
    String progress(){return completed+" / "+shots.size()+" saved / "+((driver.now()-started)/1000)+" s";}
    void stop(String reason){if(stop==null)stop=reason;}
    boolean stopping(){return stop!=null;}
    boolean timedOut(){return inFlight&&driver.now()-shotAt>=CalibrationPlan.SHOT_TIMEOUT_MS;}
    boolean next()throws Exception{
        if(finished||inFlight)throw new IllegalStateException("Calibration is not idle");
        if(stop!=null||index==shots.size())return false;
        verifyFixed(driver.read());
        CalibrationPlan.Shot shot=shots.get(index);
        Map<String,String> target=target(shot);
        changed=true;
        String style=target.get(CalibrationPlan.STYLE);
        if(!styleRestore.containsKey(style)){
            driver.write(Collections.singletonMap(CalibrationPlan.STYLE,style));
            Map<String,String> current=driver.read(),saved=new LinkedHashMap<String,String>();saved.put(CalibrationPlan.STYLE,style);
            require(style.equals(current.get(CalibrationPlan.STYLE)),"Creative Style was refused: "+style);
            for(String key:new String[]{CalibrationPlan.CONTRAST,CalibrationPlan.SATURATION}){
                if(CalibrationPlan.SATURATION.equals(key)&&CalibrationPlan.tonal(style))continue;
                require(current.get(key)!=null,"Missing "+key);saved.put(key,current.get(key));
            }
            styleRestore.put(style,saved);line("restore_style",flatten(saved));
        }
        apply(target);verify(target,driver.read());
        line("prepared",(index+1)+"\t"+shot.role+"\t"+flatten(target));return true;
    }
    boolean expose()throws Exception{
        if(stop!=null)return false;
        Map<String,String> actual=driver.read();verifyFixed(actual);
        Map<String,String> target=target(shots.get(index));verify(target,actual);
        line("expose",(index+1)+"\t"+shots.get(index).role+"\t"+flatten(actual));
        inFlight=true;shotAt=driver.now();return true;
    }
    void saved(File jpeg)throws Exception{
        require(inFlight,"No calibration exposure owns this file");
        require(jpeg!=null&&StoreReceipt.jpeg(jpeg),"Calibration JPEG could not be independently identified; stopping");
        line("saved",(index+1)+"\t"+clean(jpeg.getCanonicalPath())+"\t"+jpeg.length());
        completed++;index++;inFlight=false;
    }
    private void verifyFixed(Map<String,String> actual)throws IOException{
        for(String key:FIXED)if(initial.get(key)!=null)require(initial.get(key).equals(actual.get(key)),"Setting changed during calibration: "+key);
    }
    private Map<String,String> target(CalibrationPlan.Shot shot){
        Map<String,String> target=new LinkedHashMap<String,String>(base);target.putAll(shot.values);
        if(CalibrationPlan.tonal(target.get(CalibrationPlan.STYLE)))target.remove(CalibrationPlan.SATURATION);
        return target;
    }
    private static void verify(Map<String,String> expected,Map<String,String> actual)throws IOException{
        for(Map.Entry<String,String> e:expected.entrySet())require(e.getValue().equals(actual.get(e.getKey())),"Readback mismatch: "+e.getKey()+" requested="+e.getValue()+" actual="+actual.get(e.getKey()));
    }
    private void apply(Map<String,String> p)throws Exception{
        // Changing Creative Style may reset its sliders. Apply the sliders afterwards.
        driver.write(Collections.singletonMap(CalibrationPlan.STYLE,p.get(CalibrationPlan.STYLE)));
        Map<String,String> rest=new LinkedHashMap<String,String>(p);rest.remove(CalibrationPlan.STYLE);
        if(CalibrationPlan.tonal(p.get(CalibrationPlan.STYLE)))rest.remove(CalibrationPlan.SATURATION);
        driver.write(rest);
    }
    /** Call only when no exposure/development owns the current settings. */
    String finish()throws Exception{
        if(finished)return "Calibration already closed";
        try{
            if(changed){
                Exception failure=null;
                for(Map<String,String> saved:styleRestore.values())try{apply(saved);verify(saved,driver.read());}catch(Exception e){failure=e;}
                // Even if a visited style refuses restoration, attempt the user's current style and WB.
                try{apply(restore);verify(restore,driver.read());}catch(Exception e){failure=e;}
                if(failure!=null)throw failure;
            }
            String result=(stop==null?"Complete":stop)+" / "+progress()+" / "+directory.getName();
            line("finished",result+"; settings restored");finished=true;return result;
        }catch(Exception e){try{line("restore_error",e.toString());}catch(Exception ignored){}throw e;}
        finally{if(finished)writer.close();}
    }
    void closeLog(){try{writer.close();}catch(IOException ignored){}}
}
