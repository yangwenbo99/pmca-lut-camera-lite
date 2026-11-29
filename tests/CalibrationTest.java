package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.*;

public final class CalibrationTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static final class Driver implements CalibrationRun.Driver {
        long clock;boolean refuse,failRestore,noTonalSaturation;int writes;
        final Map<String,String> values=new LinkedHashMap<String,String>();
        Driver(){
            String[] pairs={"scene-mode=manual-exposure","focus-mode=manual","iso-sensitivity=100","whitebalance=daylight",
                "shutter-speed-nume=1","shutter-speed-deno=125","aperture=560","color-mode=portrait","contrast=1","saturation=-1",
                "light-balance-for-white-balance=2","color-compensation-for-white-balance=-2","dro-mode=auto","picture-effect=off",
                "color-mode-values=standard,neutral,vivid,portrait,landscape,sunset,bw"};
            for(String pair:pairs){int at=pair.indexOf('=');values.put(pair.substring(0,at),pair.substring(at+1));}
        }
        public long now(){return clock;}
        public Map<String,String> read(){Map<String,String> p=new LinkedHashMap<String,String>(values);if(noTonalSaturation&&CalibrationPlan.tonal(p.get("color-mode")))p.remove("saturation");return p;}
        public void write(Map<String,String> p)throws Exception{
            writes++;if(failRestore&&"auto".equals(p.get("dro-mode")))throw new IOException("restore refused");
            if(noTonalSaturation&&CalibrationPlan.tonal(values.get("color-mode"))&&p.containsKey("saturation"))throw new IOException("Saturation unavailable for tonal style");
            for(Map.Entry<String,String> e:p.entrySet())if(!refuse||!"contrast".equals(e.getKey()))values.put(e.getKey(),e.getValue());
        }
    }
    static File jpeg(File root)throws Exception{File f=new File(root,"TEST.JPG");java.nio.file.Files.copy(new File("android-assets/SAMPLE.JPG").toPath(),f.toPath());return f;}
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]);check(root.mkdirs());
        Driver d=new Driver();List<CalibrationPlan.Shot> plan=CalibrationPlan.create(d.read());check(plan.size()==158);
        int baselines=0,validation=0;
        Set<String> axes=new HashSet<String>();
        for(CalibrationPlan.Shot s:plan){if(s.role.equals("baseline"))baselines++;if(s.role.equals("validation"))validation++;
            if(s.role.equals("wb"))axes.add(s.values.get(CalibrationPlan.AB)+","+s.values.get(CalibrationPlan.GM));}
        check(baselines==16&&validation==36&&axes.size()==28);
        Map<String,String> original=d.read();CalibrationRun run=new CalibrationRun(d,root,"test firmware");
        File f=jpeg(root);
        for(int i=0;i<plan.size();i++){check(run.next());d.clock+=1500;check(run.expose());d.clock+=3000;run.saved(f);}
        check(!run.next()&&run.completed()==158&&!run.complete());check(run.finish().startsWith("Complete")&&run.complete());check(d.values.equals(original));
        String manifest=read(new File(run.directory,"SHOTS.TSV"));check(manifest.contains("expose\t")&&manifest.contains("saved\t")&&manifest.contains("settings restored"));
        // One continuous run covers all 13 styles, including the distinct tonal WB response.
        d=new Driver();d.noTonalSaturation=true;d.values.put("color-mode-values","standard,vivid,neutral,portrait,landscape,mono,clear,deep,light,sunset,night,red-leaves,sepia");
        original=d.read();plan=CalibrationPlan.create(original,true);check(plan.size()==365);
        baselines=validation=0;Map<String,Integer> wb=new HashMap<String,Integer>();Set<String> styles=new HashSet<String>();
        for(CalibrationPlan.Shot s:plan){
            String style=s.values.get(CalibrationPlan.STYLE);
            if(s.role.equals("baseline"))baselines++;else styles.add(style);
            if(s.role.equals("validation"))validation++;
            if(CalibrationPlan.tonal(style))check(!s.values.containsKey(CalibrationPlan.SATURATION));
            if(s.role.equals("wb"))wb.put(style,wb.containsKey(style)?wb.get(style)+1:1);
        }
        check(styles.size()==13&&baselines==32&&validation==92&&wb.get("standard")==28&&wb.get("mono")==28&&wb.get("sepia")==28);
        Set<String> centres=new HashSet<String>();
        for(CalibrationPlan.Shot s:plan){if(s.role.equals("style"))centres.add(s.values.get(CalibrationPlan.STYLE));else if(!s.role.equals("baseline")){check(centres.size()==13);break;}}
        run=new CalibrationRun(d,root,"test firmware",true);
        for(int i=0;i<plan.size();i++){check(run.next());d.clock+=1500;check(run.expose());d.clock+=10000;run.saved(f);}
        check(d.clock>45*60*1000&&!run.next()&&run.completed()==365&&!run.complete());
        check(run.finish().startsWith("Complete")&&run.complete()&&d.read().equals(original));
        manifest=read(new File(run.directory,"SHOTS.TSV"));check(manifest.contains("design=full-1")&&manifest.contains("time_cap=none"));
        d=new Driver();check(CalibrationPlan.create(d.read(),true).size()==158);
        // Starting in Mono without a saturation key must still restore that initial style.
        d.noTonalSaturation=true;d.values.put("color-mode","mono");d.values.put("color-mode-values","standard,mono");
        original=d.read();run=new CalibrationRun(d,root,"mono start",true);check(run.next());run.stop("user");run.finish();check(d.read().equals(original)&&!run.complete());
        // A stop between application and exposure must never produce a shot.
        d=new Driver();original=d.read();run=new CalibrationRun(d,root,"stop");check(run.next());run.stop("user");check(!run.expose());run.finish();check(d.values.equals(original)&&!run.complete());
        d=new Driver();run=new CalibrationRun(d,root,"timeout");check(run.next()&&run.expose());d.clock=CalibrationPlan.SHOT_TIMEOUT_MS;check(run.timedOut());run.stop("timeout");run.saved(f);check(!run.next());run.finish();
        // A missing filename is never treated as a successful measurement.
        d=new Driver();run=new CalibrationRun(d,root,"receipt");check(run.next()&&run.expose());
        try{run.saved(null);throw new AssertionError();}catch(IOException expected){}check(run.completed()==0);run.stop("receipt missing");run.finish();
        // Partial parameter writes still restore all owned keys; failed restore can retry.
        d=new Driver();original=d.read();run=new CalibrationRun(d,root,"write error");d.refuse=true;
        try{run.next();throw new AssertionError();}catch(IOException expected){}d.refuse=false;d.failRestore=true;
        try{run.finish();throw new AssertionError();}catch(IOException expected){}check(!run.complete());d.failRestore=false;run.stop("error");run.finish();check(d.values.equals(original)&&!run.complete());
        // Exposure changes invalidate a run instead of mixing different inputs.
        d=new Driver();run=new CalibrationRun(d,root,"drift");check(run.next());d.values.put("iso-sensitivity","200");
        try{run.expose();throw new AssertionError();}catch(IOException expected){}run.stop("drift");run.finish();check(d.values.get("iso-sensitivity").equals("200"));
        for(String[] bad:new String[][]{{"scene-mode","program-auto"},{"focus-mode","auto"},{"whitebalance","auto"},{"iso-sensitivity","0"},{"shutter-speed-nume","0"},{"color-mode-values","vivid"}}){
            d=new Driver();d.values.put(bad[0],bad[1]);try{new CalibrationRun(d,root,"invalid");throw new AssertionError();}catch(IOException|IllegalArgumentException expected){}check(d.writes==0);
        }
        System.out.println("PASS calibration: 158-shot core / 365-shot all-style run, tonal WB and absent saturation, held-out coverage, no time cap, completion after restoration, cancellation, drift and receipts");
    }
    static String read(File file)throws Exception{BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(file),"UTF-8"));StringBuilder s=new StringBuilder();try{String line;while((line=in.readLine())!=null)s.append(line).append('\n');}finally{in.close();}return s.toString();}
}
