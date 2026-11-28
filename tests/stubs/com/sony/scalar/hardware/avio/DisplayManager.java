package com.sony.scalar.hardware.avio;

public final class DisplayManager {
    public static final int ASPECT_RATIO_3_2=1,ASPECT_RATIO_4_3=2,ASPECT_RATIO_5_3=3,ASPECT_RATIO_11_9=4,ASPECT_RATIO_16_9=5;
    public static DisplayManager latest;public static boolean failRead;public static int opens;
    public static int reportedAspect=ASPECT_RATIO_4_3;public static String device="DEVICE_ID_PANEL";
    public int reads,shows,finishes,unregisters;public DisplayEventListener callback;
    public static void ui(){if(!"lite-ui".equals(Thread.currentThread().getName()))throw new AssertionError("graphics call off UI thread");}
    public DisplayManager(){ui();latest=this;opens++;}
    public interface DisplayEventListener {void changed();}
    public static class Info {public int aspect=reportedAspect;}
    public void setDisplayStatusListener(DisplayEventListener listener){ui();callback=listener;}
    public String getActiveDevice(){ui();return device;}
    public Info getDeviceInfo(String device){ui();reads++;if(failRead)throw new IllegalStateException("simulated display failure");return new Info();}
    public void controlGraphicsOutputAll(boolean enabled){ui();if(!enabled)throw new AssertionError();shows++;}
    public void releaseDisplayStatusListener(){ui();unregisters++;}
    public void finish(){ui();finishes++;if(finishes>1)throw new AssertionError("double finish");}
}
