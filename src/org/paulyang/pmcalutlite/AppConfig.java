package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.Properties;

/** SD app preferences only; never serialize camera parameters or native bindings.
 * Worker-only; serialize text-size and LUT updates across workers. */
final class AppConfig {
    static final String PATH="LUTLITE/CONFIG/APP.CFG",TEMP="APP.TMP",BACKUP="APP.BAK";
    static final int DEFAULT=100;
    interface Rename {boolean move(File from,File to);}
    private static final Rename RENAME=new Rename(){public boolean move(File from,File to){return from.renameTo(to);}};
    static boolean valid(int percent){return percent>=80&&percent<=140&&percent%20==0;}
    static int pixels(int normal,int percent){return Math.round(normal*percent/100f);}
    private static Properties read(File file)throws IOException{
        if(!file.exists())file=new File(file.getParentFile(),BACKUP);
        if(!file.exists())return new Properties();
        Properties values=new Properties();FileInputStream input=new FileInputStream(file);
        try{values.load(input);}catch(IllegalArgumentException malformed){throw new IOException("Malformed app config",malformed);}
        finally{input.close();}
        return values;
    }
    static synchronized int load(File file)throws IOException{
        return percent(read(file));
    }
    private static int percent(Properties values){
        try{int percent=Integer.parseInt(values.getProperty("text_scale_percent","").trim());return valid(percent)?percent:DEFAULT;}
        catch(NumberFormatException invalid){return DEFAULT;}
    }
    static synchronized String lut(File file)throws IOException{return read(file).getProperty("selected_lut","@SLNEON");}
    static synchronized void saveLut(File file,String id)throws IOException{
        Properties values=read(file);values.setProperty("selected_lut",id);publish(file,percent(values),id,RENAME);
    }
    static void save(File file,int percent)throws IOException{
        save(file,percent,RENAME);
    }
    static synchronized void save(File file,int percent,Rename rename)throws IOException{
        String lut="@SLNEON";
        try{lut=lut(file);}catch(IOException e){if(!e.getMessage().equals("Malformed app config"))throw e;}
        publish(file,percent,lut,rename);
    }
    private static void publish(File file,int percent,String lut,Rename rename)throws IOException{
        if(!valid(percent))throw new IllegalArgumentException("Unsupported text size");
        File directory=file.getParentFile();
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create "+directory);
        File temporary=new File(directory,TEMP),backup=new File(directory,BACKUP);
        try{
            Properties values=new Properties();values.setProperty("text_scale_percent",String.valueOf(percent));
            values.setProperty("selected_lut",lut);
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
