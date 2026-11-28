package org.paulyang.pmcalutlite;

import android.content.Context;
import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import java.io.*;

/** Sony indexed deletion, following the GPL original LUT Camera's PhotoDelete.
 * Validate both DCF identity and resolved filename before deleting a content. */
final class GalleryDelete {
    final GalleryIndex.Entry entry;final File jpeg,raw;final long id;
    GalleryDelete(GalleryIndex.Entry entry,File jpeg,long id){this.entry=entry;this.jpeg=jpeg;this.raw=new File(jpeg.getParentFile(),jpeg.getName().substring(0,8)+".ARW");this.id=id;}
    boolean matches(GalleryIndex.Entry candidate){
        if(entry.uri!=null)return entry.uri.equals(candidate.uri);
        if(candidate.file!=null)return jpeg.equals(candidate.file.getAbsoluteFile());
        return candidate.folder==Integer.parseInt(jpeg.getParentFile().getName().substring(0,3))&&candidate.number==Integer.parseInt(jpeg.getName().substring(4,8));
    }
    static GalleryDelete prepare(Context context,GalleryIndex.Entry entry,File root)throws Exception{
        File jpeg=GalleryIndex.file(entry,root).getCanonicalFile(),dir=jpeg.getParentFile();
        if(dir==null||!new File(root,"DCIM").getCanonicalFile().equals(dir.getParentFile())||
                !dir.getName().matches("[0-9]{3}[A-Za-z0-9_]{5}")||!jpeg.getName().matches("[A-Za-z0-9_]{4}[0-9]{4}\\.[Jj][Pp][Gg]"))throw new IOException("Invalid DCIM photo path");
        int folder=Integer.parseInt(dir.getName().substring(0,3)),number=Integer.parseInt(jpeg.getName().substring(4,8));
        Class<?> media=Class.forName("com.sony.scalar.provider.AvindexStore$Images$Media");
        Uri external=(Uri)media.getField("EXTERNAL_CONTENT_URI").get(null);
        Cursor cursor=context.getContentResolver().query(external,new String[]{"_id","_data"},"dcf_folder_number="+folder+" AND dcf_file_number="+number,null,null);
        if(cursor==null)throw new IOException("Sony image database unavailable");
        long id;String uri;
        try{if(!cursor.moveToNext())throw new IOException("Photo is not indexed");id=cursor.getLong(0);uri=cursor.getString(1);
            if(cursor.moveToNext())throw new IOException("Ambiguous photo index");
        }finally{cursor.close();}
        if(id<0||uri==null||(entry.uri!=null&&!entry.uri.equals(uri))||!jpeg.equals(GalleryIndex.file(new GalleryIndex.Entry(uri,folder,number),root)))throw new IOException("Photo index changed; reopen gallery");
        return new GalleryDelete(entry,jpeg,id);
    }
    void delete(Context context,File root)throws Exception{
        GalleryDelete current=prepare(context,entry,root);
        if(current.id!=id||!current.jpeg.equals(jpeg))throw new IOException("Photo changed; deletion cancelled");
        Class<?> media=Class.forName("com.sony.scalar.provider.AvindexStore$Images$Media");
        Uri external=(Uri)media.getField("EXTERNAL_CONTENT_URI").get(null);
        boolean deleted=((Boolean)media.getMethod("deleteImage",ContentResolver.class,Uri.class,long.class).invoke(null,context.getContentResolver(),external,id)).booleanValue();
        if(!deleted)throw new IOException("Camera refused deletion");
        if(jpeg.exists()||raw.exists())throw new IOException("Camera did not remove all photo files; reopen gallery");
    }
}
