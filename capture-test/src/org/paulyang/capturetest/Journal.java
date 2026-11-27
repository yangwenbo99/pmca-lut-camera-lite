package org.paulyang.capturetest;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Two bounded 8.3-name logs; never holds a file open between events. */
final class Journal implements LogWriter.Sink {
    private final File current,previous;
    private volatile String error="";
    Journal(File directory){current=new File(directory,"TEST0.TXT");previous=new File(directory,"TEST1.TXT");}
    public synchronized void write(String line){
        try{
            File directory=current.getParentFile();
            if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create "+directory);
            byte[] data=(line.substring(0,Math.min(4096,line.length()))+"\n").getBytes("UTF-8");
            if(current.length()+data.length>128*1024){
                if(previous.exists()&&!previous.delete())throw new IOException("Cannot rotate previous log");
                if(!current.renameTo(previous))throw new IOException("Cannot rotate current log");
            }
            FileOutputStream out=new FileOutputStream(current,true);
            try{out.write(data);}finally{out.close();}
            error="";
        }catch(IOException e){error=e.toString();}
        catch(SecurityException e){error=e.toString();}
    }
    String error(){return error;}
}
