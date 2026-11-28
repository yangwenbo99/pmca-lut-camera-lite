package org.paulyang.pmcalutlite;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;

/** Immutable UI data; all native reads and focus state changes belong to the worker. */
final class ViewfinderState {
    final int grid,status;
    final float aspect;
    final int[][] guides,locked;
    final boolean visible;
    ViewfinderState(int grid,int status,float aspect,List<int[]> guides,List<int[]> locked,boolean visible){
        this.grid=grid;this.status=status;this.aspect=aspect;this.guides=copy(guides);this.locked=copy(locked);this.visible=visible;
    }
    private static int[][] copy(List<int[]> frames){
        int[][] result=new int[frames.size()][];for(int i=0;i<result.length;i++)result[i]=frames.get(i).clone();return result;
    }
    static int grid(String raw){
        try{int value=Integer.parseInt(raw);return value>=0&&value<=3?value:-1;}
        catch(NumberFormatException e){return -1;}
    }
    static float aspect(String size){
        if(size!=null)try{String[] v=size.split("x");float w=Float.parseFloat(v[0]),h=Float.parseFloat(v[1]);if(w>0&&h>0)return w/h;}catch(RuntimeException ignored){}
        return 0;
    }
    static boolean valid(int[] r){return r.length>=4&&r[0]>=-1000&&r[1]>=-1000&&r[2]<=1000&&r[3]<=1000&&r[2]>r[0]&&r[3]>r[1];}
    static List<int[]> outer(List<int[]> frames){
        List<int[]> result=new ArrayList<int[]>();int[] box=null;
        for(int[] r:frames)if(valid(r)){
            if(box==null)box=r.clone();
            else{box[0]=Math.min(box[0],r[0]);box[1]=Math.min(box[1],r[1]);box[2]=Math.max(box[2],r[2]);box[3]=Math.max(box[3],r[3]);}
        }
        if(box!=null)result.add(box);return result;
    }
    /** FocusAreaInfos.rectInfos[].{enable,index,rect}: API metadata only. */
    static List<int[]> frames(Object infos)throws Exception{
        List<int[]> result=new ArrayList<int[]>();if(infos==null)return result;
        Object rects=infos.getClass().getField("rectInfos").get(infos);
        for(int i=0;rects!=null&&i<Array.getLength(rects);i++){
            Object item=Array.get(rects,i);if(item==null||!item.getClass().getField("enable").getBoolean(item))continue;
            Object rect=item.getClass().getField("rect").get(item);if(rect==null)continue;
            int index=item.getClass().getField("index").getInt(item);
            result.add(new int[]{index,rect.getClass().getField("left").getInt(rect),rect.getClass().getField("top").getInt(rect),
                rect.getClass().getField("right").getInt(rect),rect.getClass().getField("bottom").getInt(rect)});
        }
        return result;
    }
}
