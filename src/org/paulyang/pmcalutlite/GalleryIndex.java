package org.paulyang.pmcalutlite;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import java.io.*;
import java.lang.reflect.Method;
import java.util.*;
import java.util.regex.Pattern;

/** Worker-only Sony catalog query; file metadata is resolved only for selected photos. */
final class GalleryIndex {
    private static final Pattern IMAGE_URI=Pattern.compile("avindex://[A-Za-z0-9]+/[0-9A-Fa-f]{8}-default/[0-9A-Fa-f]{8}-[0-9A-Fa-f]{8}");
    static final class Entry {
        final String uri;final int folder,number;
        volatile File file;
        Entry(String uri,int folder,int number){this.uri=uri;this.folder=folder;this.number=number;}
        Entry(File file){this(null,0,0);this.file=file;}
        String label(){File f=file;return f==null?String.format(Locale.US,"DCF %03d / %04d",folder,number):f.getParentFile().getName()+"/"+f.getName();}
    }
    static final class Listing {
        final List<Entry> entries;final String source;
        Listing(List<Entry> entries,String source){this.entries=entries;this.source=source;}
    }
    static Listing list(Context context,File root,GalleryLoader.Events events)throws IOException{
        try{
            Class<?> media=Class.forName("com.sony.scalar.provider.AvindexStore$Images$Media");
            Uri external=(Uri)media.getField("EXTERNAL_CONTENT_URI").get(null);
            Cursor cursor=context.getContentResolver().query(external,new String[]{"_data","dcf_folder_number","dcf_file_number"},"exist_jpeg=1",null,"rec_order DESC");
            if(cursor==null)throw new IOException("Sony image database unavailable");
            List<Entry> entries=new ArrayList<Entry>();
            try{while(cursor.moveToNext()){
                String uri=cursor.getString(0);int folder=cursor.getInt(1),number=cursor.getInt(2);
                if(uri==null||!IMAGE_URI.matcher(uri).matches()||folder<100||folder>999||number<1||number>9999)
                    throw new IOException("Unsupported Sony image database entry");
                entries.add(new Entry(uri,folder,number));
            }}finally{cursor.close();}
            return new Listing(entries,"Sony database");
        }catch(Exception e){events.event("gallery_index_fallback",CameraSession.cause(e).toString());}
        catch(LinkageError e){events.event("gallery_index_fallback",e.toString());}
        List<Entry> entries=new ArrayList<Entry>();for(File file:GalleryFiles.scan(root))entries.add(new Entry(file));
        return new Listing(entries,"DCIM fallback");
    }
    static File file(Entry entry,File root)throws Exception{
        if(entry.file!=null)return entry.file;
        Class<?> media=Class.forName("com.sony.scalar.provider.AvindexStore$Images$Media");
        Object info=media.getMethod("getImageInfo",String.class).invoke(null,entry.uri);
        if(info==null)throw new IOException("Sony photo metadata unavailable; press Retry");
        String folder,name;
        try{
            Method attribute=info.getClass().getMethod("getAttribute",String.class);
            folder=(String)attribute.invoke(info,"DCF_TBLDirName");name=(String)attribute.invoke(info,"DCF_TBLFileName");
        }finally{info.getClass().getMethod("recycle").invoke(info);}
        if(folder==null||name==null||!folder.matches("[0-9]{3}[A-Za-z0-9_]{5}")||!name.matches("[A-Za-z0-9_]{4}[0-9]{4}\\.[Jj][Pp][Gg]")
                ||Integer.parseInt(folder.substring(0,3))!=entry.folder||Integer.parseInt(name.substring(4,8))!=entry.number)
            throw new IOException("Sony photo filename does not match its index entry");
        File dcim=new File(root,"DCIM").getCanonicalFile(),file=new File(new File(dcim,folder),name).getCanonicalFile();
        if(file.getParentFile()==null||!new File(dcim,folder).equals(file.getParentFile()))throw new IOException("Photo outside its DCIM folder");
        entry.file=file;return file;
    }
}
