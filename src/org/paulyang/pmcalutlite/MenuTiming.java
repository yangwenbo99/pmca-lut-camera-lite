package org.paulyang.pmcalutlite;

import java.util.Arrays;

/** Opt-in bounded input-to-draw samples. Draw completion is not screen visibility. */
final class MenuTiming {
    private static final int LIMIT=256;
    private final long[] latency=new long[LIMIT],queue=new long[LIMIT],draw=new long[LIMIT];
    private boolean enabled,pending;
    private long eventAt,dispatchAt;
    private int count,coalesced,overflow;
    boolean enabled(){return enabled;}
    void start(){enabled=true;pending=false;count=coalesced=overflow=0;}
    void input(long event,long dispatch){
        if(!enabled)return;
        if(pending)coalesced++;
        eventAt=event;dispatchAt=dispatch;pending=true;
    }
    void drawn(long complete,long nanos){
        if(!enabled||!pending)return;pending=false;
        if(count==LIMIT){overflow++;return;}
        latency[count]=Math.max(0,complete-eventAt);queue[count]=Math.max(0,dispatchAt-eventAt);
        draw[count]=Math.max(0,nanos/1000);count++;
    }
    String finish(){
        enabled=false;
        String result="samples="+count+" coalesced="+coalesced+" overflow="+overflow+" pending="+pending+
            " input_draw_ms="+stats(latency)+" queue_ms="+stats(queue)+" draw_us="+stats(draw)+" order=p50,p95,max software_proxy=true";
        pending=false;return result;
    }
    private String stats(long[] values){
        if(count==0)return "none";
        long[] sorted=Arrays.copyOf(values,count);Arrays.sort(sorted);
        return sorted[(count-1)/2]+","+sorted[(count*95+99)/100-1]+","+sorted[count-1];
    }
}
