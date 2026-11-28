package org.paulyang.pmcalutlite;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.os.*;
import com.sony.scalar.provider.AvindexStore;
import com.sony.scalar.provider.AvindexStore.Images.Media;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class GalleryDeleteTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static Object field(Object target,String name)throws Exception{return GalleryViewTest.field(target,name);}
    static final class Database implements ContentResolver.Query {
        int id=1,mode;String name="DSC00001.JPG";
        public Cursor query(String[] projection,String selection){
            Media.metadata.put(GalleryIndexTest.FIRST,new AvindexStore.Info("100MSDCF",name));
            if("exist_jpeg=1".equals(selection))return new GalleryIndexTest.Rows(new Object[][]{{GalleryIndexTest.FIRST,100,1}});
            check(selection.equals("dcf_folder_number=100 AND dcf_file_number=1"));
            Object[] row={id,GalleryIndexTest.FIRST};
            return mode==1?null:new GalleryIndexTest.Rows(mode==2?new Object[0][]:mode==3?new Object[][]{row,row}:new Object[][]{row});
        }
    }
    static void write(File file)throws Exception{file.getParentFile().mkdirs();JpegPreviewTest.write(file,JpegPreviewTest.photo(true,1,new byte[0],0,false));}
    static void press(GalleryView view,int key){check(view.key(key,0,0,false));check(view.key(key,1,0,false));}
    public static void main(String[] args)throws Exception{
        final File root=new File(args[0]).getCanonicalFile(),jpeg=new File(root,"DCIM/100MSDCF/DSC00001.JPG"),raw=new File(root,"DCIM/100MSDCF/DSC00001.ARW");
        Environment.root=root;write(jpeg);write(raw);Context context=new Context();Database db=new Database();context.resolver.query=db;
        GalleryIndex.Entry entry=new GalleryIndex.Entry(jpeg);
        GalleryDelete target=GalleryDelete.prepare(context,entry,root);check(target.id==1&&target.raw.equals(raw));
        for(int mode=1;mode<=3;mode++){db.mode=mode;try{GalleryDelete.prepare(context,entry,root);throw new AssertionError();}catch(IOException expected){}}
        db.mode=0;db.name="DSC00002.JPG";try{GalleryDelete.prepare(context,entry,root);throw new AssertionError();}catch(IOException expected){}
        db.name=jpeg.getName();db.id=2;try{target.delete(context,root);throw new AssertionError();}catch(IOException expected){}
        check(Media.deletes==0&&jpeg.exists()&&raw.exists());db.id=1;
        Media.deleteResult=false;try{target.delete(context,root);throw new AssertionError();}catch(IOException expected){}
        check(jpeg.exists());Media.deleteResult=true;try{target.delete(context,root);throw new AssertionError();}catch(IOException expected){} // Success without file removal is failure.
        Media.deletes=0;BitmapFactory.allowPreview=true;final boolean[] drained={false};
        GalleryView view=new GalleryView(context,false,100,new GalleryView.Host(){public void close(boolean shutter){}public void image(){}public void event(String name,String detail){}});
        try{
            view.start();GalleryViewTest.ui();GalleryViewTest.ui();check(field(view,"image")!=null);
            GalleryViewTest.block();view.action(MenuKeys.OK,1,false);GalleryViewTest.entered();
            press(view,595);check((Boolean)field(view,"confirming")&&field(view,"deleteTarget")==null&&Media.deletes==0);
            view.action(MenuKeys.BACK,1,false);check(!(Boolean)field(view,"confirming"));
            GalleryViewTest.unblock();GalleryViewTest.ui();GalleryViewTest.ui();GalleryGridWorkerTest.idle(view);check(Media.deletes==0);
            press(view,595);GalleryViewTest.ui();check(field(view,"deleteTarget")!=null&&!(Boolean)field(view,"deleteYes"));
            view.action(MenuKeys.OK,1,false);check(!(Boolean)field(view,"confirming")&&Media.deletes==0);GalleryGridWorkerTest.idle(view);
            press(view,595);GalleryViewTest.ui();view.action(MenuKeys.RIGHT,1,false);Media.deleteResult=false;view.action(MenuKeys.OK,1,false);GalleryViewTest.ui();
            check((Boolean)field(view,"confirming")&&field(view,"deleteTarget")==null&&((List<?>)field(view,"files")).size()==1&&jpeg.exists());
            view.action(MenuKeys.BACK,1,false);GalleryGridWorkerTest.idle(view);Media.deleteResult=true;
            Media.deletion=new Runnable(){public void run(){check(jpeg.delete()&&raw.delete());}};
            press(view,595);GalleryViewTest.ui();view.action(MenuKeys.RIGHT,1,false);view.action(MenuKeys.OK,1,false);GalleryViewTest.ui();
            check(((List<?>)field(view,"files")).isEmpty()&&field(view,"image")==null&&!jpeg.exists()&&!raw.exists());
            view.dispose(new Runnable(){public void run(){drained[0]=true;}});GalleryViewTest.ui();check(drained[0]);
        }finally{if(BitmapRegionDecoder.release!=null)BitmapRegionDecoder.release.countDown();view.dispose(null);}
        write(jpeg);write(raw);drained[0]=false;
        final CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);
        Media.deletion=new Runnable(){public void run(){entered.countDown();try{check(release.await(3,TimeUnit.SECONDS));}catch(InterruptedException e){throw new AssertionError(e);}check(jpeg.delete()&&raw.delete());}};
        GalleryView closing=new GalleryView(context,false,100,new GalleryView.Host(){public void close(boolean shutter){}public void image(){}public void event(String name,String detail){}});
        try{
            closing.start();GalleryViewTest.ui();GalleryViewTest.ui();press(closing,595);GalleryViewTest.ui();
            closing.action(MenuKeys.RIGHT,1,false);closing.action(MenuKeys.OK,1,false);check(entered.await(3,TimeUnit.SECONDS));
            closing.dispose(new Runnable(){public void run(){drained[0]=true;}});check(!drained[0]&&jpeg.exists());
            release.countDown();GalleryViewTest.ui();GalleryViewTest.ui();check(drained[0]&&!jpeg.exists()&&!raw.exists());
        }finally{release.countDown();closing.dispose(null);}
        write(jpeg);write(raw);Media.deletes=0;final GalleryDelete[] transferred={null};
        GalleryView embedded=new GalleryView(context,false,100,new GalleryView.Host(){public void close(boolean shutter){}public void image(){}public void event(String name,String detail){}});
        embedded.deletion(new GalleryView.Deletion(){public void transfer(GalleryDelete target){transferred[0]=target;}});
        try{
            embedded.start();GalleryViewTest.ui();GalleryViewTest.ui();press(embedded,595);GalleryViewTest.ui();
            embedded.action(MenuKeys.RIGHT,1,false);embedded.action(MenuKeys.OK,1,false);
            check(transferred[0]!=null&&Media.deletes==0&&jpeg.exists());
            embedded.dispose(null);GalleryViewTest.ui();
        }finally{embedded.dispose(null);}
        // Reconstruct the explicit camera-free Activity payload: preserve path, URI and confirmed ID.
        GalleryIndex.Entry restored=new GalleryIndex.Entry(transferred[0].entry.uri,0,0);restored.file=jpeg;
        GalleryView cameraFree=new GalleryView(context,false,100,new GalleryView.Host(){public void close(boolean shutter){}public void image(){}public void event(String name,String detail){}});
        try{
            cameraFree.deleteOnStart(new GalleryDelete(restored,jpeg,transferred[0].id));cameraFree.start();GalleryViewTest.ui();GalleryViewTest.ui();
            check(Media.deletes==1&&!jpeg.exists()&&((List<?>)field(cameraFree,"files")).isEmpty());
            cameraFree.start();check(Media.deletes==1);
            cameraFree.dispose(null);GalleryViewTest.ui();
        }finally{cameraFree.dispose(null);}
        System.out.println("PASS indexed deletion: exact/unique target, revalidation, failure and file checks, decoder serialization, MENU/default cancellation, confirmed RAW+JPEG removal and empty-list repair");
    }
}
