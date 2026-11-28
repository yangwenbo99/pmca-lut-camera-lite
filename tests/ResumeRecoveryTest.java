package org.paulyang.pmcalutlite;
public final class ResumeRecoveryTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        ResumeRecovery r=new ResumeRecovery();check(!r.take(true,true,false,false));
        r.paused(false);check(!r.take(false,true,false,false));check(!r.take(true,false,false,false));
        check(r.take(true,true,false,false));check(!r.take(true,true,false,false));
        r.paused(false);check(!r.take(true,true,false,false));
        r=new ResumeRecovery();r.paused(true);check(!r.take(true,true,false,false));
        r=new ResumeRecovery();r.paused(false);check(!r.take(true,true,true,false));check(!r.take(true,true,false,true));
        check(r.take(true,true,false,false));
        System.out.println("PASS resumed-closing Activity gate: await ownership release, foreground only, once, explicit exit/error/destruction excluded");
    }
}
