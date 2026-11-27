package org.paulyang.capturetest;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class LogWriterTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        final CountDownLatch entered=new CountDownLatch(1),unblock=new CountDownLatch(1),flushed=new CountDownLatch(1);
        final List<String> lines=new ArrayList<String>();
        LogWriter writer=new LogWriter(new LogWriter.Sink(){public void write(String line){
            entered.countDown();try{unblock.await();}catch(InterruptedException e){throw new AssertionError(e);}
            lines.add(line);
        }});
        try{
            writer.write("first");check(entered.await(2,TimeUnit.SECONDS));
            final LogWriter logger=writer;final CountDownLatch responsive=new CountDownLatch(1);
            new Thread(new Runnable(){public void run(){
                for(int i=0;i<200;i++)logger.write("event "+i);
                logger.flush(new Runnable(){public void run(){flushed.countDown();}});responsive.countDown();
            }}).start();
            check(responsive.await(2,TimeUnit.SECONDS));check(flushed.getCount()==1);
            unblock.countDown();check(flushed.await(2,TimeUnit.SECONDS));
            check(lines.size()<=66&&lines.get(0).equals("first"));
            boolean dropped=false;for(String line:lines)if(line.startsWith("log_queue_dropped"))dropped=true;
            check(dropped);
        }finally{unblock.countDown();writer.shutdown();writer.join(2000);check(!writer.isAlive());}
        // Reading the status must not acquire the file writer's monitor.
        final Journal journal=new Journal(new File(args[0]));
        final CountDownLatch read=new CountDownLatch(1);
        synchronized(journal){
            new Thread(new Runnable(){public void run(){journal.error();read.countDown();}}).start();
            check(read.await(2,TimeUnit.SECONDS));
        }
        System.out.println("PASS blocked SD: producer/UI responsive, bounded queue, flush ordering, shutdown, lock-free error read");
    }
}
