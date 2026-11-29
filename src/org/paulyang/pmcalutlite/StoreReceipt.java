package org.paulyang.pmcalutlite;

import java.io.File;
import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;

/** One outstanding store. Callback threads only publish names; file reads use the processing worker. */
final class StoreReceipt {
    private final File root;
    private boolean supported,armed,ambiguous;
    private String directory,name,last;
    private File confirmed;
    StoreReceipt(File root){this.root=root;}
    synchronized void supported(boolean value){supported=value;}
    synchronized void begin(){directory=name=null;confirmed=null;armed=supported&&!ambiguous;}
    synchronized File confirmed(){return confirmed;}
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
            if(jpeg(target)){synchronized(this){confirmed=target;}return "JPEG present: "+target.getName()+" ("+target.length()+" bytes; primary JPEG complete)";}
            if(System.nanoTime()>=deadline)return "Receipt received; primary JPEG not confirmed: "+describe(target);
            Thread.sleep(100);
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
        try{
            long length=in.length();if(in.readUnsignedShort()!=0xffd8)return false;
            boolean frame=false,scan=false;int marker=marker(in);byte[] buffer=new byte[32768];
            while(marker>=0){
                // Sony JPEGs can have padding/MPF data after the primary image.
                // Walk segment lengths so an EXIF thumbnail's EOI cannot pass this check.
                if(marker==0xd9)return frame&&scan&&in.length()==length;
                if(marker==1){marker=marker(in);continue;}
                if(marker<0xc0||marker==0xd8||(marker>=0xd0&&marker<=0xd7))return false;
                int size=in.readUnsignedShort();long end=in.getFilePointer()+size-2;
                if(size<2||end>length)return false;
                if(marker>=0xc0&&marker<=0xcf&&marker!=0xc4&&marker!=0xc8&&marker!=0xcc){
                    if(size<8)return false;
                    int precision=in.readUnsignedByte(),height=in.readUnsignedShort(),width=in.readUnsignedShort(),components=in.readUnsignedByte();
                    if(precision==0||height==0||width==0||components==0||size!=8+3*components)return false;
                    frame=true;
                }
                if(marker==0xda){
                    if(!frame||size<6)return false;
                    int components=in.readUnsignedByte();if(components==0||size!=6+2*components)return false;scan=true;
                }
                in.seek(end);marker=marker==0xda||(marker==0xdc&&scan)?entropyMarker(in,buffer):marker(in);
            }
            return false;
        }catch(EOFException incomplete){return false;}
        finally{in.close();}
    }
    private static int marker(RandomAccessFile in)throws IOException{
        if(in.read()!=0xff)return -1;int value;do{value=in.read();}while(value==0xff);return value;
    }
    private static int entropyMarker(RandomAccessFile in,byte[] buffer)throws IOException{
        boolean prefix=false;int count;
        while((count=in.read(buffer))>0)for(int i=0;i<count;i++){
            int value=buffer[i]&255;
            if(!prefix){prefix=value==0xff;continue;}
            if(value==0xff)continue;prefix=false;
            if(value==0||value==1||(value>=0xd0&&value<=0xd7))continue;
            in.seek(in.getFilePointer()-(count-i-1));return value;
        }
        return -1;
    }
    private static String describe(File file)throws IOException{
        String result="path="+file+" exists="+file.isFile()+" bytes="+file.length();
        if(!file.isFile()||file.length()<4)return result;
        RandomAccessFile in=new RandomAccessFile(file,"r");
        try{int head=in.readUnsignedShort();in.seek(in.length()-2);return result+" first="+Integer.toHexString(head)+" last="+Integer.toHexString(in.readUnsignedShort());}
        catch(EOFException changed){return result+" changed during check";}
        finally{in.close();}
    }
}
