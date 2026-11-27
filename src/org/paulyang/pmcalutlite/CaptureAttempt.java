package org.paulyang.pmcalutlite;

/** One RAW shot per M1 session. Owned by the camera looper, never the UI. */
final class CaptureAttempt {
    interface Driver {
        void take() throws Exception;
        void cancel() throws Exception;
        void release();
        void event(String name,String detail);
    }
    private final Driver driver;
    private boolean ready,used,pending,closing,released,cancelSent,exposed,raw;
    CaptureAttempt(Driver driver){this.driver=driver;}
    void ready(){if(!closing&&!released)ready=true;}
    boolean available(){return ready&&!used&&!closing&&!released;}
    boolean pending(){return pending;}
    boolean processing(){return raw&&pending;}
    void take()throws Exception{
        if(!available())return;
        used=true;pending=true;
        driver.event("capture_request","shot=1 burstableTakePicture");
        driver.take(); // A throwing RPC can still have reached the service.
        driver.event("capture_return","not a file confirmation");
    }
    void cancel()throws Exception{
        if(!pending||exposed||raw||cancelSent||released)return;
        driver.cancel();cancelSent=true;
        driver.event("cancel_return","awaiting shutter acknowledgement");
    }
    void shutter(int status){
        driver.event("shutter","status="+status+" pending="+pending);
        if(!pending||released||exposed||raw)return;
        if(status==0)exposed=true;else pending=false;
        // End the burstable request even after a successful single exposure.
        try{driver.cancel();}catch(Exception e){driver.event("end_capture_error",e.toString());}
        if(closing&&!pending)release();
    }
    boolean raw(){
        if(!pending||released||raw)return false;
        raw=true;
        if(!exposed)try{driver.cancel();}catch(Exception e){driver.event("end_capture_error",e.toString());}
        exposed=true;return true;
    }
    void processed(){
        if(!processing())throw new IllegalStateException("No owned RAW processing");
        pending=false;if(closing)release();
    }
    void close()throws Exception{
        closing=true;
        if(pending)cancel();else release();
    }
    private void release(){if(!released){released=true;driver.release();}}
}
