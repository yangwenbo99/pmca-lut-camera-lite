package org.paulyang.capturetest;

import java.util.LinkedList;

/** Bounded asynchronous logging: neither camera callbacks nor UI wait for SD IO. */
final class LogWriter extends Thread {
    interface Sink {void write(String line);}
    private static final class Entry {
        final String line;final Runnable done;
        Entry(String line,Runnable done){this.line=line;this.done=done;}
    }
    private final Sink sink;
    private final LinkedList<Entry> queue=new LinkedList<Entry>();
    private boolean closing;
    private int dropped;
    LogWriter(Sink sink){super("capture-test-log");this.sink=sink;start();}
    synchronized void write(String line){
        if(closing)return;
        if(queue.size()>=64){dropped++;return;}
        queue.add(new Entry(line.substring(0,Math.min(4096,line.length())),null));notifyAll();
    }
    synchronized void flush(Runnable done){
        if(closing)throw new IllegalStateException("Logger closed");
        queue.add(new Entry(null,done));notifyAll();
    }
    synchronized void shutdown(){closing=true;notifyAll();}
    public void run(){
        while(true){
            Entry entry;int lost;
            synchronized(this){
                while(queue.isEmpty()&&!closing)try{wait();}catch(InterruptedException e){closing=true;}
                if(queue.isEmpty())return;
                entry=queue.removeFirst();lost=dropped;dropped=0;
            }
            if(lost!=0)sink.write("log_queue_dropped count="+lost);
            if(entry.line!=null)sink.write(entry.line);else entry.done.run();
        }
    }
}
