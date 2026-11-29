package android.os;
public final class SystemClock {
    public static long testNow=-1;
    public static long elapsedRealtime(){return testNow<0?System.nanoTime()/1000000:testNow;}
}
