package android.os;
public final class HandlerThread {
    private final Looper looper;
    public HandlerThread(String name){looper=new Looper(name);}
    public void start(){}
    public Looper getLooper(){return looper;}
    public boolean quit(){looper.executor.shutdown();return true;}
}
