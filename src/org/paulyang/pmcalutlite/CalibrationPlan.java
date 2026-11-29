package org.paulyang.pmcalutlite;

import java.util.*;

/** Finite measurement design, independent of the camera and of any selected LUT. */
final class CalibrationPlan {
    static final long SHOT_TIMEOUT_MS=90*1000L,SETTLE_MS=1500;
    static final String STYLE="color-mode",CONTRAST="contrast",SATURATION="saturation",
        AB="light-balance-for-white-balance",GM="color-compensation-for-white-balance";
    static final String[] AXES={STYLE,CONTRAST,SATURATION,AB,GM};
    static final String[] EXTRA={"mono","sepia","clear","deep","light","night","red-leaves"};
    static boolean tonal(String style){return "mono".equals(style)||"sepia".equals(style);}
    static final class Shot {
        final String role;final Map<String,String> values;
        Shot(String role,String style,int contrast,int saturation,int ab,int gm){
            this.role=role;Map<String,String> p=new LinkedHashMap<String,String>();
            p.put(STYLE,style);p.put(CONTRAST,""+contrast);if(!tonal(style))p.put(SATURATION,""+saturation);p.put(AB,""+ab);p.put(GM,""+gm);
            values=Collections.unmodifiableMap(p);
        }
    }
    static List<Shot> create(Map<String,String> p){
        return create(p,false);
    }
    static List<Shot> create(Map<String,String> p,boolean allStyles){
        for(String key:AXES)if(p.get(key)==null&&!(SATURATION.equals(key)&&tonal(p.get(STYLE))))throw new IllegalArgumentException("Camera does not expose "+key);
        String advertised=p.get(STYLE+"-values");
        Set<String> supported=new HashSet<String>();
        if(advertised!=null)for(String style:advertised.split(","))supported.add(style.trim());
        if(!supported.contains("standard"))throw new IllegalArgumentException("Standard Creative Style is not advertised by this camera");
        List<String> styles=new ArrayList<String>();
        for(String style:new String[]{"standard","neutral","vivid","portrait","landscape","sunset"})if(supported.contains(style))styles.add(style);
        List<Shot> samples=new ArrayList<Shot>();
        // Measure each centre early, before spending time on finer sweeps.
        for(String style:styles)samples.add(new Shot("style",style,0,0,0,0));
        for(int axis=0;axis<2;axis++)for(int value:new int[]{-1,1,-2,2,-3,3,-4,4,-5,5,-6,6,-7,7})
            samples.add(new Shot("wb","standard",0,0,axis==0?value:0,axis==1?value:0));
        for(String style:styles){
            for(int value:new int[]{-1,1,-2,2,-3,3}){
                samples.add(new Shot("contrast",style,value,0,0,0));
                samples.add(new Shot("saturation",style,0,value,0,0));
            }
            for(int c:new int[]{-2,2})for(int s:new int[]{-2,2})samples.add(new Shot("validation",style,c,s,0,0));
        }
        for(int ab:new int[]{-4,4})for(int gm:new int[]{-4,4})samples.add(new Shot("validation","standard",0,0,ab,gm));
        for(int i=0;i<8;i++)samples.add(new Shot("validation","standard",(i&1)==0?-1:1,(i&2)==0?-2:2,(i&4)==0?-3:3,(i&1)==0?3:-3));
        if(allStyles){
            samples.addAll(additional(supported));
            List<Shot> ordered=new ArrayList<Shot>();
            for(Shot shot:samples)if("style".equals(shot.role))ordered.add(shot);
            for(Shot shot:samples)if(!"style".equals(shot.role))ordered.add(shot);
            samples=ordered;
        }
        return bracket(samples);
    }
    private static List<Shot> additional(Set<String> supported){
        List<Shot> samples=new ArrayList<Shot>();
        for(String style:EXTRA)if(supported.contains(style))samples.add(new Shot("style",style,0,0,0,0));
        for(String style:EXTRA)if(supported.contains(style)){
            for(int value:new int[]{-1,1,-2,2,-3,3}){
                samples.add(new Shot("contrast",style,value,0,0,0));
                if(!tonal(style))samples.add(new Shot("saturation",style,0,value,0,0));
            }
            if(tonal(style)){
                for(int axis=0;axis<2;axis++)for(int value:new int[]{-1,1,-2,2,-3,3,-4,4,-5,5,-6,6,-7,7})
                    samples.add(new Shot("wb",style,0,0,axis==0?value:0,axis==1?value:0));
                for(int a:new int[]{-4,4})for(int g:new int[]{-4,4})samples.add(new Shot("validation",style,0,0,a,g));
            }else for(int c:new int[]{-2,2})for(int s:new int[]{-2,2})samples.add(new Shot("validation",style,c,s,0,0));
            for(int i=0;i<4;i++)samples.add(new Shot("validation",style,(i&1)==0?-2:2,tonal(style)?0:(i&2)==0?-2:2,
                (i&2)==0?-3:3,(i&1)==0?3:-3));
        }
        return samples;
    }
    private static List<Shot> bracket(List<Shot> samples){
        List<Shot> shots=new ArrayList<Shot>();
        shots.add(baseline());shots.add(baseline());shots.add(baseline());
        for(int i=0;i<samples.size();i++){shots.add(samples.get(i));if((i+1)%12==0)shots.add(baseline());}
        shots.add(baseline());shots.add(baseline());return Collections.unmodifiableList(shots);
    }
    private static Shot baseline(){return new Shot("baseline","standard",0,0,0,0);}
}
