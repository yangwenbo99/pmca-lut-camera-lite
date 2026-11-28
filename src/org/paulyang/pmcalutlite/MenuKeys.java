package org.paulyang.pmcalutlite;

/** Contextual routing, including releases after a menu-closing key press. */
final class MenuKeys {
    static final int PASS=0,EAT=1,OPEN=2,CLOSE=3,UP=4,DOWN=5,LEFT=6,RIGHT=7,OK=8,BACK=10;
    private static final int MENU=9,HALF=11,FULL=12;
    private int held;
    private boolean shutterBlocked;
    void blockShutter(){shutterBlocked=true;held|=1<<HALF;}
    private static boolean is(int key,int scan,int code){return key==code||scan==code;}
    private static int rotary(int code){
        switch(code){
            case 523:case 526:case 529:case 634:case 649:return UP;
            case 522:case 525:case 528:case 635:case 648:return DOWN;
            default:return 0;
        }
    }
    int route(int key,int scan,int action,int repeat,boolean open){
        int dial=rotary(scan);if(dial==0)dial=rotary(key);
        // Prefer the physical scan code. Pulses/repeated DOWN and Android MULTIPLE
        // events do not latch a held key; UP is consumed without a second movement.
        if(dial!=0)return !open?PASS:action==0||action==2?dial:EAT;
        int command=0;
        boolean release=action==1||is(key,scan,772)||is(key,scan,774);
        if(is(key,scan,514)||key==82)command=MENU;
        else if(key==4)command=BACK;
        else if(is(key,scan,516)||is(key,scan,517)||is(key,scan,772)||key==80)command=HALF;
        else if(is(key,scan,518)||is(key,scan,774)||key==27)command=FULL;
        else if(is(key,scan,232)||key==23||key==66)command=OK;
        else if(is(key,scan,103)||key==19)command=UP;
        else if(is(key,scan,108)||key==20)command=DOWN;
        else if(is(key,scan,105)||key==21)command=LEFT;
        else if(is(key,scan,106)||key==22)command=RIGHT;
        if(command==0)return open?EAT:PASS;
        int bit=1<<command;
        if(release){
            boolean consumed=(held&bit)!=0;held&=~bit;
            if(command==HALF)shutterBlocked=false;
            return open||consumed?EAT:PASS;
        }
        if(action!=0)return open?EAT:PASS;
        if(!open&&command!=MENU&&(held&bit)==0&&!(shutterBlocked&&(command==HALF||command==FULL)))return PASS;
        held|=bit;
        if(repeat!=0&&!(open&&command>=UP&&command<=RIGHT))return EAT;
        if(command==MENU)return open?BACK:OPEN;
        if(!open)return EAT;
        if(command==BACK)return BACK;
        if(command==HALF){shutterBlocked=true;return CLOSE;}
        if(command==FULL)return EAT;
        return command;
    }
}
