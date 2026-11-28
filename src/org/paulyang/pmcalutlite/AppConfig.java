package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.Properties;

/** SD app preferences only; never serialize camera parameters or native bindings.
 * Call only from the config worker. */
final class AppConfig {
    static final String PATH="LUTLITE/CONFIG/APP.CFG",TEMP="APP.TMP",BACKUP="APP.BAK";
    static final int DEFAULT=100;
    interface Rename {boolean move(File from,File to);}
    private static final Rename RENAME=new Rename(){public boolean move(File from,File to){return from.renameTo(to);}};
    static boolean valid(int percent){return percent>=80&&percent<=140&&percent%20==0;}
    static int pixels(int normal,int percent){return Math.round(normal*percent/100f);}
    static int load(File file)throws IOException{
        if(!file.exists())file=new File(file.getParentFile(),BACKUP);
        if(!file.exists())return DEFAULT;
        Properties values=new Properties();FileInputStream input=new FileInputStream(file);
        try{values.load(input);}catch(IllegalArgumentException malformed){throw new IOException("Malformed app config",malformed);}
        finally{input.close();}
        try{int percent=Integer.parseInt(values.getProperty("text_scale_percent","").trim());return valid(percent)?percent:DEFAULT;}
        catch(NumberFormatException invalid){return DEFAULT;}
    }
    static void save(File file,int percent)throws IOException{
        save(file,percent,RENAME);
    }
    static void save(File file,int percent,Rename rename)throws IOException{
        if(!valid(percent))throw new IllegalArgumentException("Unsupported text size");
        File directory=file.getParentFile();
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create "+directory);
        File temporary=new File(directory,TEMP),backup=new File(directory,BACKUP);
        try{
            Properties values=new Properties();values.setProperty("text_scale_percent",String.valueOf(percent));
            FileOutputStream output=new FileOutputStream(temporary);
            try{values.store(output,"PMCA LUT Camera Lite app preferences");output.flush();output.getFD().sync();}
            finally{output.close();}
            // Camera SD filesystems may reject rename over an existing destination.
            // Every rename below targets an unused name; the last config stays recoverable.
            if(file.exists()){
                if(backup.exists()&&!backup.delete())throw new IOException("Cannot remove old config backup "+backup);
                if(!rename.move(file,backup))throw new IOException("Cannot back up config "+file);
            }
            if(!rename.move(temporary,file)){
                String recovery="";
                if(backup.exists())recovery=rename.move(backup,file)?"; previous config restored":"; previous config retained in "+backup;
                throw new IOException("Cannot publish config "+file+recovery);
            }
            // A leftover backup is harmless: load prefers the successfully published config.
            if(backup.exists())backup.delete();
        }finally{if(temporary.exists())temporary.delete();}
    }
}
