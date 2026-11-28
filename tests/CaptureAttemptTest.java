package org.paulyang.pmcalutlite;

public final class CaptureAttemptTest {
    static final class Driver implements CaptureAttempt.Driver {
        int takes,cancels,releases;boolean failTake,failCancel;
        public void take()throws Exception{takes++;if(failTake)throw new Exception("uncertain RPC");}
        public void cancel()throws Exception{cancels++;if(failCancel)throw new Exception("cancel failed");}
        public void release(){releases++;}
        public void event(String name,String detail){}
    }
    static void check(boolean condition){if(!condition)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Driver d=new Driver();CaptureAttempt a=new CaptureAttempt(d);
        a.take();check(d.takes==0);a.ready();a.take();a.take();check(d.takes==1&&a.pending());
        a.shutter(0);a.close();check(d.releases==0&&a.pending());check(a.raw());check(!a.raw());
        a.shutter(1);check(a.processing());a.processed();a.close();check(d.releases==1);
        d=new Driver();a=new CaptureAttempt(d);a.ready();a.take();a.close();
        check(d.cancels==1&&d.releases==0);a.shutter(1);check(d.releases==1&&!a.pending());
        d=new Driver();a=new CaptureAttempt(d);a.ready();a.take();check(a.raw());
        a.shutter(2);a.close();check(d.releases==0);a.processed();check(d.releases==1);
        d=new Driver();a=new CaptureAttempt(d);d.failTake=true;a.ready();
        try{a.take();throw new AssertionError();}catch(Exception expected){}
        a.close();check(a.pending()&&d.releases==0);a.shutter(2);check(d.releases==1);
        d=new Driver();a=new CaptureAttempt(d);a.ready();a.take();d.failCancel=true;
        a.shutter(0);a.shutter(1);check(a.pending());check(a.raw());a.processed();a.close();check(d.releases==1);
        d=new Driver();a=new CaptureAttempt(d);a.close();a.ready();a.take();check(d.releases==1&&d.takes==0);
        d=new Driver();a=new CaptureAttempt(d);a.ready();
        for(int shot=1;shot<=20;shot++){
            a.take();check(a.shot()==shot&&!a.canRearm());
            try{a.rearm();throw new AssertionError();}catch(IllegalStateException expected){}
            check(a.raw());a.processed();check(a.canRearm()&&!a.available());a.take();check(d.takes==shot);
            a.rearm();check(a.available());check(!a.raw());
        }
        a.close();check(d.releases==1&&!a.canRearm());
        d=new Driver();a=new CaptureAttempt(d);a.ready();a.take();d.failCancel=true;check(a.raw());a.processed();check(!a.canRearm());
        try{a.rearm();throw new AssertionError();}catch(IllegalStateException expected){}a.close();
        d=new Driver();a=new CaptureAttempt(d);a.ready();a.take();a.cancel();a.shutter(1);
        check(a.canRearm()&&!a.pending());a.rearm();a.take();check(a.shot()==2&&d.takes==2);a.close();a.shutter(1);
        System.out.println("PASS capture ownership: repeated explicit rearm, no concurrent/failed-stop rearm, duplicate/late RAW, cancel races, uncertain take/cancel, close");
    }
}
