package org.paulyang.pmcalutlite;

import java.io.*;
import java.security.MessageDigest;
import java.util.*;

/** SD catalogue and content identities. All filesystem work belongs on a worker. */
final class LutFiles {
    static final String DIRECTORY="LUTLITE/LUTS",DEFAULT_ID="@SLNEON",DEFAULT_FILE="SLNEON.CUB",DEFAULT_TITLE="slay Neon";
    static final long MAX_BYTES=64L*1024*1024;
    static final class Entry {
        final String id,name,title,comment,error;
        final File file;
        Entry(String id,File file,String title,String comment,String error){
            this.id=id;this.file=file;name=file.getName();this.title=title;this.comment=comment;this.error=error;
        }
        String label(){return title.length()>0?title:name;}
    }
    static Entry bundled(){return new Entry(DEFAULT_ID,new File(DEFAULT_FILE),DEFAULT_TITLE,"Cyan shadows, magenta highlights and night-city contrast.","");}
    static boolean name(String value){
        if(value==null||value.length()==0||value.indexOf('/')>=0||value.indexOf('\\')>=0)return false;
        String upper=value.toUpperCase(Locale.US);return upper.endsWith(".CUB")||upper.endsWith(".CUBE");
    }
    static File source(File directory,String name)throws IOException{
        if(!name(name))throw new IOException("Invalid LUT filename");
        File file=new File(directory,name);
        if(!file.getCanonicalFile().getParentFile().equals(directory.getCanonicalFile()))throw new IOException("LUT outside user directory");
        return file;
    }
    static List<Entry> scan(File directory)throws IOException{
        List<Entry> result=new ArrayList<Entry>();result.add(bundled());
        if(!directory.exists()&&!directory.mkdirs())throw new IOException("Cannot create "+directory);
        File[] files=directory.listFiles();if(files==null)throw new IOException("Cannot read "+directory);
        Arrays.sort(files,new Comparator<File>(){public int compare(File a,File b){int c=a.getName().compareToIgnoreCase(b.getName());return c!=0?c:a.getName().compareTo(b.getName());}});
        for(File file:files)if(file.isFile()&&name(file.getName())){
            try{result.add(metadata(source(directory,file.getName())));}
            catch(IOException e){result.add(new Entry(file.getName(),file,"","",e.getMessage()));}
        }
        return result;
    }
    static Entry metadata(File file)throws IOException{
        if(file.length()>MAX_BYTES)throw new IOException("LUT exceeds 64 MiB");
        String title="",comment="";boolean haveComment=false;
        BufferedReader reader=new BufferedReader(new InputStreamReader(new FileInputStream(file),"UTF-8"));
        try{String line;while((line=reader.readLine())!=null){
            if(line.length()>16384)throw new IOException("LUT line too long");
            line=line.trim();
            if(line.startsWith("#")&&!haveComment){comment=line.substring(1).trim();haveComment=true;}
            if(title.length()==0&&line.matches("TITLE\\s+.*")){
                title=line.substring(5).trim();if(title.length()>=2&&title.startsWith("\"")&&title.endsWith("\""))title=title.substring(1,title.length()-1);
            }
            if(title.length()>0&&haveComment)break;
        }}finally{reader.close();}
        return new Entry(file.getName(),file,title,comment,"");
    }
    static String digest(File file)throws IOException{
        if(file.length()>MAX_BYTES)throw new IOException("LUT exceeds 64 MiB");
        try{
            MessageDigest hash=MessageDigest.getInstance("SHA-256");InputStream in=new FileInputStream(file);
            try{byte[] buffer=new byte[8192];int n;long total=0;while((n=in.read(buffer))!=-1){
                total+=n;if(total>MAX_BYTES)throw new IOException("LUT exceeds 64 MiB");hash.update(buffer,0,n);
            }}finally{in.close();}
            StringBuilder value=new StringBuilder();for(byte b:hash.digest())value.append(String.format(Locale.US,"%02x",b&255));return value.toString();
        }catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    static File binary(File directory,String digest){
        // The full SHA-256 is verified inside the binary. A prefix collision is a
        // cache miss/rebuild, never the wrong look. All generated names are 8.3.
        return new File(directory,digest.substring(0,8).toUpperCase(Locale.US)+".BIN");
    }
}
