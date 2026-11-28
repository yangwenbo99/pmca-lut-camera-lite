package org.paulyang.pmcalutlite;

/** UI-thread gate: replace a paused session once, only after all camera owners close. */
final class ResumeRecovery {
    private boolean pending,issued;
    void paused(boolean alreadyClosing){if(!alreadyClosing&&!issued)pending=true;}
    boolean take(boolean active,boolean released,boolean exit,boolean destroyed){
        if(!pending||issued||!active||!released||exit||destroyed)return false;
        pending=false;issued=true;return true;
    }
}
