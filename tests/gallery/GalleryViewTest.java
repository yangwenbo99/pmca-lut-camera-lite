package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import java.io.*;
import java.lang.reflect.Field;
import java.util.concurrent.*;

public final class GalleryViewTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static Object field(Object target,String name)throws Exception{Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    static void ui()throws Exception{Runnable next=Handler.queue.poll(3,TimeUnit.SECONDS);check(next!=null);next.run();}
    static void block(){BitmapRegionDecoder.entered=new CountDownLatch(1);BitmapRegionDecoder.release=new CountDownLatch(1);}
    static void entered()throws Exception{check(BitmapRegionDecoder.entered.await(3,TimeUnit.SECONDS));}
    static void unblock(){BitmapRegionDecoder.entered=null;BitmapRegionDecoder.release.countDown();}
    public static void main(String[] args)throws Exception{
        Environment.root=new File(args[0]);File photo=new File(Environment.root,"DCIM/100MSDCF/DSC00001.JPG");photo.getParentFile().mkdirs();
        JpegPreviewTest.write(photo,JpegPreviewTest.photo(true,1,new byte[0],0,false));BitmapFactory.allowPreview=true;
        final boolean[] drained={false};
        Context context=new Context();context.resolver.cursor=new GalleryIndexTest.Rows(new Object[][]{{GalleryIndexTest.FIRST,100,1}});
        com.sony.scalar.provider.AvindexStore.Images.Media.metadata.put(GalleryIndexTest.FIRST,new com.sony.scalar.provider.AvindexStore.Info("100MSDCF","DSC00001.JPG"));
        GalleryView view=new GalleryView(context,false,100,new GalleryView.Host(){
            public void close(boolean shutter){}public void image(){}public void event(String name,String detail){}
        });
        try{
            view.start();ui();ui();check(field(view,"image")!=null);
            check(context.resolver.calls==1&&com.sony.scalar.provider.AvindexStore.Images.Media.metadataCalls==1);
            block();view.action(MenuKeys.OK,1,false);entered(); // First detail read is blocked.
            view.action(MenuKeys.DOWN,6,true);view.action(MenuKeys.RIGHT,4,false);view.action(MenuKeys.DOWN,2,false);
            check(BitmapRegionDecoder.calls==1);unblock();
            // Capture the stale result before its UI callback schedules the latest request.
            Runnable stale=Handler.queue.poll(3,TimeUnit.SECONDS);check(stale!=null);Bitmap old=Bitmap.decoded;
            stale.run();check(old.recycled);ui();
            check(BitmapRegionDecoder.calls==2&&field(view,"detail")!=null);
            GalleryLoader.Detail current=(GalleryLoader.Detail)field(view,"detail");
            check(current.region.sample==1); // Zoomed past preview detail into source pixels.
            view.action(MenuKeys.OK,1,false);check(current.bitmap.recycled&&field(view,"detail")==null);
            check(BitmapRegionDecoder.calls==2); // Returning to fit performs no region read.
            block();view.action(MenuKeys.OK,1,false);entered();
            view.action(MenuKeys.OK,1,false);unblock();ui();
            check(Bitmap.decoded.recycled&&field(view,"detail")==null&&BitmapRegionDecoder.calls==3);
            block();view.action(MenuKeys.OK,1,false);entered();
            view.dispose(new Runnable(){public void run(){drained[0]=true;}});
            check(!drained[0]&&field(view,"image")==null);unblock();ui();
            check(Bitmap.decoded.recycled&&BitmapRegionDecoder.latest.recycled);ui();check(drained[0]);
            check(field(view,"detail")==null&&BitmapRegionDecoder.calls==4);
            System.out.println("PASS actual gallery worker: rapid zoom/pan coalescing, stale bitmap disposal, full-detail replacement, fit cancellation and close-after-decoder-drain");
        }finally{if(BitmapRegionDecoder.release!=null)BitmapRegionDecoder.release.countDown();view.dispose(null);}
    }
}
