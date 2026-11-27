package android.os;
import java.util.concurrent.*;
public final class Looper {
    final ScheduledThreadPoolExecutor executor;
    Looper(final String name){executor=new ScheduledThreadPoolExecutor(1,new ThreadFactory(){
        public Thread newThread(Runnable r){Thread t=new Thread(r,name);t.setDaemon(true);return t;}
    });executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);}
}
