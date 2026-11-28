package io.github.englandlobster.lutcamera;

import java.util.ArrayList;
import java.util.List;

/** GPL Sony LUT Camera focus feedback, adapted for Lite's worker snapshots.
 * CameraEx statuses: 0 CLEAR, 1 LOCK, 2 LOCK_WARN, 3 WORKING, 4 CONTINUOUS.
 * Frames use Sony's -1000..1000 space; unknown coordinates are never drawn. */
final class FocusFeedback {
    enum State { NONE, WORKING, LOCKED, FAILED }
    static final int CLEAR=0,LOCK=1,LOCK_WARN=2,WORKING=3,CONTINUOUS=4;
    static final int LIMIT=1000;
    private State state=State.NONE;
    private String mode;
    private final List<int[]> areas=new ArrayList<int[]>();
    private final List<Integer> focused=new ArrayList<Integer>();
    private final List<int[]> held=new ArrayList<int[]>();
    private boolean started;
    private List<int[]> shown=new ArrayList<int[]>();
    void start(){state=State.WORKING;focused.clear();shown=new ArrayList<int[]>();started=true;}
    void done(int status,int[] indexes){
        focused.clear();shown=new ArrayList<int[]>();
        switch(status){
            case LOCK:case CONTINUOUS:
                state=State.LOCKED;
                if(indexes!=null)for(int i:indexes)focused.add(Integer.valueOf(i));
                shown=resolve();
                if(!shown.isEmpty()){held.clear();held.addAll(shown);}
                else if(status==LOCK&&!started&&indexes!=null&&!held.isEmpty()&&!pointMode())shown=new ArrayList<int[]>(held);
                else if(started)held.clear();
                started=false;break;
            case LOCK_WARN:state=State.FAILED;break;
            case WORKING:state=State.WORKING;break;
            default:state=State.NONE;
        }
    }
    void clear(){state=State.NONE;focused.clear();shown=new ArrayList<int[]>();started=false;}
    void areas(String focusAreaMode,List<int[]> frames){mode=focusAreaMode;areas.clear();if(frames!=null)areas.addAll(frames);held.clear();}
    State state(){return state;}
    List<int[]> lockedFrames(){return state==State.LOCKED?new ArrayList<int[]>(shown):new ArrayList<int[]>();}
    private boolean pointMode(){return mode!=null&&mode.indexOf("flex-spot")>=0;}
    private List<int[]> resolve(){
        List<int[]> out=new ArrayList<int[]>();if(pointMode())return out;
        for(int[] a:areas){
            if(!focused.contains(Integer.valueOf(a[0]))||!frameSpace(a)||container(a))continue;
            out.add(new int[]{a[1],a[2],a[3],a[4]});
        }
        return out;
    }
    private static boolean container(int[] a){return a[3]-a[1]>LIMIT||a[4]-a[2]>LIMIT;}
    private static boolean frameSpace(int[] a){
        for(int i=1;i<5;i++)if(a[i]<-LIMIT||a[i]>LIMIT)return false;
        return a[3]>a[1]&&a[4]>a[2];
    }
}
