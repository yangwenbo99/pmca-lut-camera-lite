package org.paulyang.pmcalutlite;

/** Immutable camera-worker editor result. Token rejects UI results after dismissal. */
final class ControlPanel {
    static final int CLOSED=0,LIST=1,STEP=2,POINT=3,GRID=4;
    static final int PREVIOUS=20,NEXT=21;
    final int token,kind,selected,x,y;
    final String title,current,message;
    final String[] labels;
    final boolean[] enabled;
    final String spotSize;
    ControlPanel(int token,int kind,String title,String current,String message,String[] labels,int selected,int x,int y){
        this(token,kind,title,current,message,labels,selected,x,y,new boolean[labels.length]);
    }
    ControlPanel(int token,int kind,String title,String current,String message,String[] labels,int selected,int x,int y,boolean[] enabled){
        this(token,kind,title,current,message,labels,selected,x,y,enabled,"");
    }
    ControlPanel(int token,int kind,String title,String current,String message,String[] labels,int selected,int x,int y,boolean[] enabled,String spotSize){
        this.token=token;this.kind=kind;this.title=title;this.current=current;this.message=message;
        this.labels=labels.clone();this.selected=selected;this.x=x;this.y=y;
        this.enabled=enabled.clone();
        this.spotSize=spotSize;
    }
    static ControlPanel closed(int token,String message){return new ControlPanel(token,CLOSED,"","",message,new String[0],0,0,0);}
    static int navigation(int kind,int action,boolean rotary){
        // Menu clockwise means DOWN; numeric editors use clockwise to increase.
        if(kind==STEP&&rotary){if(action==MenuKeys.DOWN)return MenuKeys.RIGHT;if(action==MenuKeys.UP)return MenuKeys.LEFT;}
        if((kind==POINT||kind==GRID)&&rotary){if(action==MenuKeys.DOWN)return NEXT;if(action==MenuKeys.UP)return PREVIOUS;}
        return action;
    }
}
