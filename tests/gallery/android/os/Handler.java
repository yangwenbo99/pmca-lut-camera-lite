package android.os;
import java.util.concurrent.*;
public final class Handler {
    public static final BlockingQueue<Runnable> queue=new LinkedBlockingQueue<Runnable>();
    public boolean post(Runnable action){queue.add(action);return true;}
}
