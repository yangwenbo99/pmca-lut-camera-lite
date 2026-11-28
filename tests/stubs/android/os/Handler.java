package android.os;
import java.util.concurrent.*;
public final class Handler {
    private final Looper looper;
    public Handler(Looper looper){this.looper=looper;}
    public boolean post(Runnable action){return postDelayed(action,0);}
    public void removeCallbacks(Runnable action){}
    public boolean postDelayed(Runnable action,long ms){
        try{looper.executor.schedule(action,ms,TimeUnit.MILLISECONDS);return true;}
        catch(RejectedExecutionException closed){return false;}
    }
}
