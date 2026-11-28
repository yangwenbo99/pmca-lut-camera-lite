package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import com.sony.scalar.provider.AvindexStore;
import com.sony.scalar.provider.AvindexStore.Images.Media;
import java.io.*;
import java.util.*;

public final class GalleryKeysTest {
    static int closes;
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static Object field(Object object,String name)throws Exception{return GalleryViewTest.field(object,name);}
    static int selected(GalleryView view)throws Exception{return (Integer)field(view,"selected");}
    static boolean zoomed(GalleryView view)throws Exception{return (Boolean)field(view,"zooming");}
    static float zoom(GalleryView view)throws Exception{return ((GalleryTransform)field(view,"transform")).zoom;}
    static void idle(GalleryView view)throws Exception{GalleryGridWorkerTest.idle(view);}
    static Canvas draw(GalleryView view)throws Exception{
        Object picture=field(view,"picture");java.lang.reflect.Method method=picture.getClass().getDeclaredMethod("onDraw",Canvas.class);method.setAccessible(true);
        Canvas canvas=new Canvas();canvas.gridBounds=false;method.invoke(picture,canvas);return canvas;
    }
    // Match CaptureActivity's gallery-specific shortcut and modal routing.
    static void key(GalleryView view,MenuKeys keys,int key,int scan,int action,int repeat,boolean legacy){
        int physical=NativeBindings.physical(key,scan);
        if(view.key(physical,action,repeat,legacy))return;
        int command=keys.route(key,scan,action,repeat,true);
        if(command!=MenuKeys.EAT&&command!=MenuKeys.PASS)view.action(command,action==2?repeat:1,physical==522||physical==523);
    }
    static void press(GalleryView view,MenuKeys keys,int physical,boolean legacy){key(view,keys,physical,0,0,0,legacy);key(view,keys,physical,0,1,0,legacy);}
    public static void main(String[] args)throws Exception{
        Environment.root=new File(args[0]);Object[][] rows=new Object[3][];
        for(int i=0;i<3;i++){
            int number=3-i;String uri=String.format(Locale.US,"avindex://external/00000001-default/00000001-%08x",number),name=String.format(Locale.US,"DSC0%04d.JPG",number);
            File file=new File(Environment.root,"DCIM/100MSDCF/"+name);file.getParentFile().mkdirs();
            JpegPreviewTest.write(file,JpegPreviewTest.photo(true,1,new byte[0],0,false));
            Media.metadata.put(uri,new AvindexStore.Info("100MSDCF",name));rows[i]=new Object[]{uri,100,number};
        }
        Context context=new Context();context.resolver.cursor=new GalleryIndexTest.Rows(rows);BitmapFactory.allowPreview=true;
        GalleryView view=new GalleryView(context,false,100,new GalleryView.Host(){
            public void close(boolean shutter){closes++;}public void image(){}public void event(String name,String detail){}
        });MenuKeys keys=new MenuKeys();
        try{
            view.start();GalleryViewTest.ui();idle(view);check(selected(view)==0);
            press(view,keys,21,false);idle(view);check(selected(view)==1); // Android Left -> older.
            press(view,keys,106,false);idle(view);check(selected(view)==0); // Native Right -> newer.
            key(view,keys,0,523,0,0,false);key(view,keys,0,523,1,0,false);idle(view);check(selected(view)==1);
            press(view,keys,522,false);idle(view);check(selected(view)==0);
            key(view,keys,0,523,2,2,false);idle(view);check(selected(view)==2); // Multiple rotary pulses.
            press(view,keys,105,false);check(selected(view)==2); // Clamp oldest edge.
            key(view,keys,0,522,2,2,false);idle(view);check(selected(view)==0);
            check(view.children.size()==2);
            final boolean[] saved={true};view.preferences(4,true,new GalleryView.Preferences(){public void overview(boolean enabled){saved[0]=enabled;}});
            key(view,keys,622,0,0,0,false);check(!saved[0]&&!(Boolean)field(view,"overview"));
            key(view,keys,622,0,0,1,false);key(view,keys,622,0,1,0,false);check(!saved[0]);
            press(view,keys,622,false);check(saved[0]);
            View picture=(View)field(view,"picture");picture.onTouchEvent(new MotionEvent(0,20,30));picture.onTouchEvent(new MotionEvent(1,100,30));idle(view);check(selected(view)==1);
            picture.onTouchEvent(new MotionEvent(0,100,30));picture.onTouchEvent(new MotionEvent(1,20,30));idle(view);check(selected(view)==0);
            press(view,keys,659,true);check(!zoomed(view)); // C3 is not a legacy shortcut.
            GalleryViewTest.block();key(view,keys,659,0,0,0,false);GalleryViewTest.entered();
            float initial=zoom(view);key(view,keys,659,0,0,1,false);check(zoom(view)==initial);
            key(view,keys,514,0,0,0,false);check(!zoomed(view)&&closes==0&&field(view,"image")!=null);
            key(view,keys,514,0,0,0,false);key(view,keys,514,0,0,1,false);check(closes==0); // Held MENU must not exit after changing modes.
            key(view,keys,659,0,1,0,false);key(view,keys,514,0,1,0,false);check(!zoomed(view));
            GalleryViewTest.unblock();idle(view);check(Bitmap.decoded.recycled&&field(view,"detail")==null);
            press(view,keys,514,false);check(closes==1); // A fresh MENU at fit still returns to capture.
            press(view,keys,659,false);idle(view);check(zoomed(view));initial=zoom(view);
            Canvas overview=draw(view);check(overview.rectangles==3);
            float[] full=overview.boxes.get(1),visible=overview.boxes.get(2);
            check(visible[0]>full[0]&&visible[2]<full[2]);
            view.action(MenuKeys.RIGHT,12,false);view.action(MenuKeys.DOWN,12,false);idle(view);
            visible=draw(view).boxes.get(2);check(Math.abs(visible[2]-full[2])<.01f&&Math.abs(visible[3]-full[3])<.01f);
            press(view,keys,622,false);check(draw(view).rectangles==0);press(view,keys,622,false);
            press(view,keys,659,false);idle(view);check(zoom(view)<initial&&zoomed(view));
            press(view,keys,638,false);idle(view);check(zoomed(view)&&!(Boolean)field(view,"grid"));
            press(view,keys,532,false);idle(view);check(!zoomed(view)&&zoom(view)==1&&!(Boolean)field(view,"grid"));
            press(view,keys,659,false);idle(view);initial=zoom(view);press(view,keys,533,false);idle(view);check(zoom(view)<initial);
            press(view,keys,82,false);idle(view);check(!zoomed(view)&&closes==1); // Android MENU alias.
            check(draw(view).rectangles==0);
            press(view,keys,638,false);idle(view);check((Boolean)field(view,"grid"));
            press(view,keys,659,false);idle(view);check(!(Boolean)field(view,"grid")&&!zoomed(view)); // C3 opens selected grid photo.
            press(view,keys,659,false);idle(view);press(view,keys,516,false);check(closes==2); // Half-press still exits zoom to capture.
            System.out.println("PASS gallery bindings: older/newer arrows, rotary and touch; C3 enter/out; AEL aliases out; MENU fit during pending detail; held-key isolation; grid open and half-press exit");
        }finally{if(BitmapRegionDecoder.release!=null)BitmapRegionDecoder.release.countDown();view.dispose(null);}
    }
}
