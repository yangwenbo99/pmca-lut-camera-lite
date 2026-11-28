package org.paulyang.pmcalutlite;

import android.content.Context;
import android.database.Cursor;
import com.sony.scalar.provider.AvindexStore;
import com.sony.scalar.provider.AvindexStore.Images.Media;
import java.io.*;
import java.util.*;

public final class GalleryIndexTest {
    static final String FIRST="avindex://external/00000001-default/00000001-00000002",SECOND="avindex://external/00000001-default/00000001-00000001";
    static final class Rows implements Cursor {
        final Object[][] rows;int at=-1;boolean closed,fail;
        Rows(Object[][] rows){this.rows=rows;}
        public boolean moveToFirst(){at=-1;return moveToNext();}
        public boolean moveToNext(){if(fail)throw new IllegalStateException("cursor fixture");return ++at<rows.length;}
        public String getString(int column){return (String)rows[at][column];}
        public int getInt(int column){return ((Integer)rows[at][column]).intValue();}
        public long getLong(int column){return ((Number)rows[at][column]).longValue();}
        public void close(){if(closed)throw new AssertionError("double close");closed=true;}
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void rejected(GalleryIndex.Entry entry,File root)throws Exception{
        try{GalleryIndex.file(entry,root);throw new AssertionError("invalid metadata accepted");}catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]);Context context=new Context();final List<String> events=new ArrayList<String>();
        GalleryLoader.Events log=new GalleryLoader.Events(){public void event(String name,String detail){events.add(name);}};
        // Deliberately not DCF order: the provider's capture order must survive.
        Rows rows=new Rows(new Object[][]{{FIRST,100,2},{SECOND,101,1}});context.resolver.cursor=rows;
        GalleryIndex.Listing list=GalleryIndex.list(context,root,log);
        check("Sony database".equals(list.source)&&list.entries.size()==2&&rows.closed&&events.isEmpty());
        check(list.entries.get(0).uri.equals(FIRST)&&list.entries.get(1).folder==101);
        check(Arrays.equals(context.resolver.projection,new String[]{"_data","dcf_folder_number","dcf_file_number"}));
        check("exist_jpeg=1".equals(context.resolver.selection)&&"rec_order DESC".equals(context.resolver.order));
        check(Media.metadataCalls==0&&!root.exists()); // No eager metadata or filesystem walk needed.
        AvindexStore.Info info=new AvindexStore.Info("100MSDCF","_DSC0002.JPG");Media.metadata.put(FIRST,info);
        File selected=GalleryIndex.file(list.entries.get(0),root);
        check(info.recycled&&Media.metadataCalls==1&&selected.equals(new File(root,"DCIM/100MSDCF/_DSC0002.JPG").getCanonicalFile()));
        check(GalleryIndex.file(list.entries.get(0),root).equals(selected)&&Media.metadataCalls==1);
        check(list.entries.get(1).file==null); // Resolve/cache only the selected row.
        for(String[] bad:new String[][]{{"../DCIM","DSC00001.JPG"},{"101MSDCF","../PHOTO.JPG"},{"101MSDCF","DSC00002.JPG"},{"101MSDCF","DSC00001.ARW"}}){
            info=new AvindexStore.Info(bad[0],bad[1]);Media.metadata.put(SECOND,info);rejected(list.entries.get(1),root);check(info.recycled);
        }
        info=new AvindexStore.Info("101MSDCF","DSC00001.JPG");info.fail=true;Media.metadata.put(SECOND,info);
        try{GalleryIndex.file(list.entries.get(1),root);throw new AssertionError("metadata failure lost");}catch(java.lang.reflect.InvocationTargetException expected){}
        check(info.recycled&&list.entries.get(1).file==null);
        File photo=new File(root,"DCIM/100MSDCF/DSC00001.JPG");photo.getParentFile().mkdirs();new FileOutputStream(photo).close();
        context.resolver.cursor=new Rows(new Object[0][]);list=GalleryIndex.list(context,root,log);
        check(list.entries.isEmpty()&&events.isEmpty()); // An empty database is not an error/fallback.
        context.resolver.cursor=null;list=GalleryIndex.list(context,root,log);
        check("DCIM fallback".equals(list.source)&&list.entries.size()==1&&list.entries.get(0).uri==null);
        rows=new Rows(new Object[][]{{"avindex://external/fcspoint",100,1}});context.resolver.cursor=rows;
        list=GalleryIndex.list(context,root,log);check(rows.closed&&"DCIM fallback".equals(list.source));
        rows=new Rows(new Object[0][]);rows.fail=true;context.resolver.cursor=rows;
        list=GalleryIndex.list(context,root,log);check(rows.closed&&events.size()==3&&list.entries.size()==1);
        JpegPreviewTest.write(photo,JpegPreviewTest.photo(true,1,new byte[0],0,false));
        android.graphics.BitmapFactory.allowPreview=true;int queries=context.resolver.calls;
        GalleryLoader.Image image=new GalleryLoader(context,true,log).load(photo,FIRST);
        check(context.resolver.calls==queries&&FIRST.equals(com.sony.scalar.graphics.AvindexGraphics.requested));image.bitmap.recycle();
        image=new GalleryLoader(context,true,log).thumbnail(photo,FIRST);
        check(context.resolver.calls==queries&&FIRST.equals(com.sony.scalar.graphics.AvindexGraphics.requested));
        check(image.bitmap.getWidth()<=256&&image.bitmap.getHeight()<=256&&(long)image.bitmap.getWidth()*image.bitmap.getHeight()<=49152);image.bitmap.recycle();
        System.out.println("PASS Sony catalog: JPEG-filtered capture order, no eager file/metadata reads, lazy path cache, metadata cleanup, invalid/mismatched paths, empty index and query-failure fallback");
    }
}
