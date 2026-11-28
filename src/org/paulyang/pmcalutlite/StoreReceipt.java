package org.paulyang.pmcalutlite;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/** One outstanding store. Callback threads only publish names; file reads use the processing worker. */
final class StoreReceipt {
    private final File root;
    private boolean supported,armed,ambiguous;
    private String directory,name,last;
    StoreReceipt(File root){this.root=root;}
    synchronized void supported(boolean value){supported=value;}
    synchronized void begin(){directory=name=null;armed=supported&&!ambiguous;}
    synchronized void named(String directory,String name){
        if(!armed||name==null||(directory+"/"+name).equals(last))return;
        this.directory=directory;this.name=name;notifyAll();
    }
    synchronized void uncertain(){armed=false;ambiguous=true;notifyAll();}
    String confirm(long timeout)throws Exception{
        String dir,file;
        long deadline=System.nanoTime()+timeout*1000000L;
        synchronized(this){
            if(!supported)return "Store returned; named receipt API unavailable";
            if(ambiguous)return "Store returned; receipt attribution unavailable after earlier uncertainty";
            while(name==null&&armed){long left=(deadline-System.nanoTime())/1000000L;if(left<=0)break;wait(left);}
            armed=false;
            if(name==null){ambiguous=true;return "Store returned; receipt timed out (file unconfirmed)";}
            dir=directory;file=name;last=dir+"/"+file;
        }
        File target=resolve(root,dir,file);
        while(true){
            if(jpeg(target))return "JPEG present: "+target.getName()+" ("+target.length()+" bytes; SOI/EOI checked)";
            if(System.nanoTime()>=deadline)return "Receipt received: "+target.getName()+"; JPEG boundaries not confirmed";
            Thread.sleep(50);
        }
    }
    static File resolve(File root,String directory,String name)throws IOException{
        // A7 II reports a DCF basename without an extension (e.g. _DSC8045).
        // This pipeline stores JPEG only; accept the observed 8-character form.
        if(name!=null&&name.matches("[A-Za-z0-9_]{4}[0-9]{4}"))name+=".JPG";
        if(directory==null||name==null||name.indexOf('/')>=0||name.indexOf('\\')>=0||!name.toUpperCase(java.util.Locale.US).endsWith(".JPG"))throw new IOException("Invalid JPEG receipt path");
        File dcim=new File(root,"DCIM").getCanonicalFile();String dir=directory.replace('\\','/');
        if(dir.startsWith("/android/"))dir=dir.substring(8);
        File parent=new File(dir);
        if(!parent.isAbsolute())parent=dir.startsWith("DCIM/")?new File(root,dir):new File(dcim,dir);
        File target=new File(parent,name).getCanonicalFile();
        if(!target.getPath().startsWith(dcim.getPath()+File.separator))throw new IOException("Receipt outside DCIM");
        return target;
    }
    static boolean jpeg(File file)throws IOException{
        if(!file.isFile()||file.length()<4)return false;
        RandomAccessFile in=new RandomAccessFile(file,"r");
        try{if(in.readUnsignedShort()!=0xffd8)return false;in.seek(in.length()-2);return in.readUnsignedShort()==0xffd9;}
        finally{in.close();}
    }
}
