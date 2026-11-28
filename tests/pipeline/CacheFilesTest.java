package org.paulyang.pmcalutlite;

import android.content.Context;
import android.os.Environment;
import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.nio.file.Files;

public final class CacheFilesTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]).getCanonicalFile();
        final Context context=new Context();context.cache=new File(root,"private/cache");
        Environment.external=new File(root,"card");
        File cache=LutCacheFiles.directory();
        File photo=new File(Environment.external,"DCIM/100MSDCF/DSC00001.JPG");
        File log=new File(Environment.external,"LUTLITE/DIAG/TEST0.TXT");
        File imported=new File(Environment.external,"LUTS/USER.CUB");
        File setting=new File(root,"private/settings");
        File uiConfig=new File(Environment.external,"LUTLITE/CONFIG/APP.CFG");
        for(File f:new File[]{photo,log,imported,setting,uiConfig})StartupTest.write(f,new byte[]{42});
        for(String name:new String[]{"ILDEL400.CUB","ILDEL400.BIN","ILDEL400.TMP","nested/OLD.BIN"})
            StartupTest.write(new File(cache,name),new byte[]{1,2,3});
        StartupTest.write(new File(context.cache,"ILDEL400.CUB"),new byte[]{1});
        // A link within the cache is deleted, never followed into photos or logs.
        Files.createSymbolicLink(new File(cache,"LINK").toPath(),photo.getParentFile().toPath());
        final CountDownLatch entered=new CountDownLatch(1),done=new CountDownLatch(1);
        final Throwable[] error={null};final int[] count={0};
        synchronized(LutCacheFiles.LOCK){
            new Thread(new Runnable(){public void run(){entered.countDown();try{count[0]=LutCacheFiles.clear(context);}catch(Throwable e){error[0]=e;}finally{done.countDown();}}}).start();
            check(entered.await(3,TimeUnit.SECONDS));
            check(!done.await(100,TimeUnit.MILLISECONDS)); // Wait for active extraction/compilation.
            check(new File(cache,"ILDEL400.BIN").exists());
        }
        check(done.await(3,TimeUnit.SECONDS));if(error[0]!=null)throw new AssertionError(error[0]);
        check(count[0]==7&&cache.list().length==0&&context.cache.list().length==0);
        for(File f:new File[]{photo,log,imported,setting,uiConfig})check(f.isFile()&&f.length()==1);
        check(LutCacheFiles.clear(context)==0);
        // Replaced top-level cache path must not cause traversal of another directory.
        check(cache.delete());Files.createSymbolicLink(cache.toPath(),photo.getParentFile().toPath());
        try{LutCacheFiles.clear(context);throw new AssertionError();}catch(java.io.IOException expected){}
        check(photo.isFile());
        System.out.println("PASS cache clear: SD/private files and partial/nested caches, compilation serialization, idempotence, photo/log/import/settings preservation, link boundaries");
    }
}
