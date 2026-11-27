package org.paulyang.capturetest;

import java.io.File;
import java.io.FileInputStream;

public final class JournalTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File directory=new File(args[0]);Journal log=new Journal(directory);
        StringBuilder line=new StringBuilder();for(int i=0;i<5000;i++)line.append('x');
        for(int i=0;i<100;i++)log.write(line.toString());
        File current=new File(directory,"TEST0.TXT"),previous=new File(directory,"TEST1.TXT");
        check(log.error().length()==0&&current.length()<=128*1024&&previous.length()<=128*1024&&previous.length()>0);
        log.write("last event");
        FileInputStream in=new FileInputStream(current);byte[] bytes=new byte[(int)current.length()];
        try{int n=0,r;while((r=in.read(bytes,n,bytes.length-n))>0)n+=r;check(n==bytes.length);}finally{in.close();}
        check(new String(bytes,"UTF-8").endsWith("last event\n"));
        Journal broken=new Journal(current);broken.write("fail");check(broken.error().length()>0);
        System.out.println("PASS bounded SD logs: rotation, immediate readable append, write failure reporting");
    }
}
