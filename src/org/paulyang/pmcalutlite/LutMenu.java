package org.paulyang.pmcalutlite;

import java.util.*;

/** Shared physical/touch navigation for the LUT browser. */
final class LutMenu {
    static final int ROWS=7,SELECT=1,GENERATE=2,PREVIEW=3,RESCAN=4,ALL=5,CLEAR=6,FIT_ALL=7,EXPORT_INFO=8;
    List<LutFiles.Entry> entries=new ArrayList<LutFiles.Entry>();
    LutFiles.Entry previewed;
    int selected;
    int count(){return entries.size()+3;}
    int first(){return selected/ROWS*ROWS;}
    void move(int steps){selected=Math.max(0,Math.min(count()-1,selected+steps));}
    void moveLut(int steps){if(!entries.isEmpty())selected=Math.max(0,Math.min(entries.size()-1,selected+steps));}
    void previewed(LutFiles.Entry entry){
        previewed=entry;
        if(entry!=null)for(int i=0;i<entries.size();i++)if(entry.id.equals(entries.get(i).id)){selected=i;break;}
    }
    LutFiles.Entry entry(){return selected<entries.size()?entries.get(selected):null;}
    int command(){return entry()!=null?SELECT:RESCAN+selected-entries.size();}
    void scanned(List<LutFiles.Entry> values){
        LutFiles.Entry old=entry();entries=new ArrayList<LutFiles.Entry>(values);
        selected=0;if(old!=null)for(int i=0;i<entries.size();i++)if(old.id.equals(entries.get(i).id)){selected=i;break;}
    }
    static int shortcut(int physical,boolean legacy){
        if(physical==622||(legacy&&physical==513))return GENERATE;
        if(physical==623||(legacy&&physical==207))return PREVIEW;
        return 0;
    }
}
