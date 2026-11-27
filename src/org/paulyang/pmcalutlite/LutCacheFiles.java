package org.paulyang.pmcalutlite;

import android.content.Context;
import android.os.Environment;
import java.io.File;
import java.io.IOException;

/** Disk caches only; serialize deletion with source extraction/binary compilation. */
final class LutCacheFiles {
    static final Object LOCK=new Object();
    static File directory(){return new File(Environment.getExternalStorageDirectory(),"LUTLITE/CACHE");}
    static int clear(Context context)throws IOException{
        synchronized(LOCK){
            File card=new File(Environment.getExternalStorageDirectory().getCanonicalFile(),"LUTLITE/CACHE");
            File privateCache=context.getCacheDir();
            privateCache=new File(privateCache.getParentFile().getCanonicalFile(),privateCache.getName());
            return clearDirectory(card)+clearDirectory(privateCache);
        }
    }
    private static int clearDirectory(File directory)throws IOException{
        if(!directory.exists())return 0;
        // Do not traverse a substituted cache directory or links within it.
        if(!directory.getCanonicalFile().equals(directory.getAbsoluteFile()))throw new IOException("Cache path is a link: "+directory);
        File[] children=directory.listFiles();
        if(children==null)throw new IOException("Cannot list cache: "+directory);
        int count=0;for(File child:children)count+=remove(child);return count;
    }
    private static int remove(File file)throws IOException{
        int count=0;
        if(file.isDirectory()&&file.getCanonicalFile().equals(file.getAbsoluteFile()))count=clearDirectory(file);
        if(!file.delete())throw new IOException("Cannot erase cache: "+file);
        return count+1;
    }
}
