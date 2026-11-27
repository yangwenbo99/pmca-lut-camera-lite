package org.paulyang.capturetest;

/** One capture per launch; a RAW shot remains owned until processing returns. */
final class Attempt {
    interface Driver {
        void take() throws Exception;
        void cancel() throws Exception;
        void release();
        void event(String name,String detail);
    }
    private final Driver driver;
    private final boolean processed;
    private boolean ready,used,pending,cancelSent,closing,released;
    private boolean shutterSucceeded,rawReceived;
    Attempt(Driver driver){this(driver,false);}
    Attempt(Driver driver,boolean processed){this.driver=driver;this.processed=processed;}
    void ready(){if(!closing&&!released)ready=true;}
    boolean pending(){return pending;}
    boolean available(){return ready&&!used&&!closing&&!released;}
    void take()throws Exception{
        if(!available())return;
        used=true;pending=true;
        // A throwing native call may already have reached the service.
        driver.event("capture_request",(processed?"lut_raw":"ordinary")+" burstableTakePicture");
        driver.take();
        driver.event("capture_return","request returned; not a save confirmation");
    }
    void cancel()throws Exception{
        if(!pending||cancelSent||released||shutterSucceeded||rawReceived)return;
        driver.event("cancel_request","explicit cancellation");
        driver.cancel();cancelSent=true;
        driver.event("cancel_return","awaiting shutter acknowledgement");
    }
    void shutter(int status)throws Exception{
        driver.event("shutter","status="+status+" pending="+pending);
        if(!pending||released)return;
        // Sony NormalExecutor ends burstable capture even after success.
        driver.event("end_capture","cancelTakePicture after shutter callback");
        driver.cancel();
        if(status==0)shutterSucceeded=true;
        if(!processed||(status!=0&&!rawReceived))pending=false;
        if(closing&&!pending)release();
    }
    boolean raw(){
        if(!processed||!pending||rawReceived||released)return false;
        rawReceived=true;
        // RAW can precede or replace the shutter callback on some bodies.
        if(!shutterSucceeded){
            driver.event("end_capture","RAW delivered before shutter callback");
            try{driver.cancel();}catch(Exception e){driver.event("end_capture_error",e.toString());}
        }
        return true;
    }
    void processed(){
        if(!processed||!rawReceived||!pending)throw new IllegalStateException("No RAW processing to finish");
        pending=false;if(closing)release();
    }
    void close()throws Exception{
        closing=true;
        if(pending)cancel();else release();
    }
    private void release(){if(!released){released=true;driver.release();}}
}
