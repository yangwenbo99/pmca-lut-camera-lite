package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import com.sony.scalar.provider.AvindexStore;
import com.sony.scalar.provider.AvindexStore.Images.Media;
import java.io.*;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.*;

public final class GalleryGridWorkerTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static Object field(Object target,String name)throws Exception{return GalleryViewTest.field(target,name);}
    static void ui()throws Exception{GalleryViewTest.ui();}
    static void idle(GalleryView view)throws Exception{
        int reads=0;while((Boolean)field(view,"reading")){check(++reads<=20);ui();}
    }
    @SuppressWarnings("unchecked") static Map<Integer,Bitmap> cache(GalleryView view)throws Exception{return (Map<Integer,Bitmap>)field(view,"thumbnails");}
    static void block(){BitmapFactory.entered=new CountDownLatch(1);BitmapFactory.release=new CountDownLatch(1);}
    static void entered()throws Exception{check(BitmapFactory.entered.await(3,TimeUnit.SECONDS));}
    static void unblock(){BitmapFactory.entered=null;BitmapFactory.release.countDown();}
    public static void main(String[] args)throws Exception{
        Environment.root=new File(args[0]);Object[][] rows=new Object[28][];
        for(int i=0;i<rows.length;i++){
            String uri=String.format(Locale.US,"avindex://external/00000001-default/00000001-%08x",i+1),name=String.format(Locale.US,"DSC0%04d.JPG",i+1);
            File photo=new File(Environment.root,"DCIM/100MSDCF/"+name);photo.getParentFile().mkdirs();
            JpegPreviewTest.write(photo,JpegPreviewTest.photo(true,1,new byte[0],0,false));
            Media.metadata.put(uri,new AvindexStore.Info("100MSDCF",name));rows[i]=new Object[]{uri,100,i+1};
        }
        Context context=new Context();context.resolver.cursor=new GalleryIndexTest.Rows(rows);BitmapFactory.allowPreview=true;
        final boolean[] drained={false};GalleryView view=new GalleryView(context,false,100,new GalleryView.Host(){
            public void close(boolean shutter){}public void image(){}public void event(String name,String detail){}
        });
        view.preferences(3,true,null);
        try{
            view.start();ui();idle(view);Bitmap fit=(Bitmap)field(view,"image");
            BitmapFactory.failFile="DSC00003.JPG";
            check(view.key(638,0,0,false)&&view.key(638,0,1,false)&&view.key(638,1,0,false));
            check((Boolean)field(view,"grid")&&fit.recycled);idle(view);
            check(cache(view).size()==9&&cache(view).get(2)==null&&BitmapFactory.paths.size()==10);
            for(Bitmap thumb:cache(view).values())if(thumb!=null)check(thumb.width<=256&&thumb.height<=256&&(long)thumb.width*thumb.height<=49152);
            Object picture=field(view,"picture");Method draw=picture.getClass().getDeclaredMethod("onDraw",Canvas.class);draw.setAccessible(true);
            Canvas canvas=new Canvas();draw.invoke(picture,canvas);check(canvas.rectangles==9&&canvas.bitmaps==8&&canvas.selected==1);
            for(String label:canvas.texts)check(!label.matches("[0-9]+"));
            BitmapFactory.failFile=null;view.action(MenuKeys.RIGHT,2,false);
            check(view.children.size()==2); // Only the filename/info header and photo region.
            List<Bitmap> firstPage=new ArrayList<Bitmap>(cache(view).values());
            int before=BitmapFactory.paths.size();view.action(MenuKeys.DOWN,9,true);idle(view);
            check((Integer)field(view,"selected")==11&&BitmapFactory.paths.size()==before+9&&BitmapFactory.paths.get(before).endsWith("DSC00012.JPG"));
            view.action(MenuKeys.DOWN,9,true);idle(view);check(cache(view).size()==18);
            for(Bitmap thumb:firstPage)if(thumb!=null)check(thumb.recycled); // Two-page cache evicts the older page.
            before=BitmapFactory.paths.size();view.action(MenuKeys.DOWN,12,true);idle(view);
            check((Integer)field(view,"selected")==27&&BitmapFactory.paths.size()==before+1&&cache(view).size()==18);
            canvas=new Canvas();draw.invoke(picture,canvas);check(canvas.rectangles==1&&canvas.bitmaps==1);
            block();view.action(MenuKeys.LEFT,12,false);entered(); // Page one needs an evicted cell.
            view.action(MenuKeys.LEFT,12,false);check((Integer)field(view,"selected")==3);
            unblock();Runnable stale=Handler.queue.poll(3,TimeUnit.SECONDS);check(stale!=null);
            Bitmap old=BitmapFactory.decoded.get(BitmapFactory.decoded.size()-1);stale.run();check(old.recycled);idle(view);
            for(int i=0;i<9;i++)check(cache(view).containsKey(i));
            view.action(MenuKeys.OK,1,false);idle(view);check(!(Boolean)field(view,"grid")&&field(view,"image")!=null);
            before=BitmapFactory.paths.size();check(view.key(108,0,0,true)&&view.key(108,0,1,true)&&view.key(108,1,0,true));idle(view);
            check((Boolean)field(view,"grid")&&BitmapFactory.paths.size()==before); // Warm page uses only cached cells.
            check(!view.key(108,0,0,true));view.action(MenuKeys.DOWN,1,false);check((Integer)field(view,"selected")==6);
            List<Bitmap> retained=new ArrayList<Bitmap>(cache(view).values());
            block();view.action(MenuKeys.DOWN,12,true);entered();
            view.dispose(new Runnable(){public void run(){drained[0]=true;}});
            check(!drained[0]&&cache(view).isEmpty());for(Bitmap thumb:retained)if(thumb!=null)check(thumb.recycled);
            unblock();ui();check(BitmapFactory.decoded.get(BitmapFactory.decoded.size()-1).recycled);ui();check(drained[0]);
            System.out.println("PASS actual grid worker: visible-only/selected-first decoding, partial pages, failed-cell placeholder, bounded cache/reuse, drawn selection, stale-page disposal, key-repeat isolation and decoder-drained close");
        }finally{if(BitmapFactory.release!=null)BitmapFactory.release.countDown();view.dispose(null);}
    }
}
