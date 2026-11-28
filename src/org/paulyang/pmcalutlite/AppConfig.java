package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.Properties;

/** SD app preferences only; never serialize camera parameters or native bindings.
 * Worker-only; serialize text-size and LUT updates across workers. */
final class AppConfig {
    static final String PATH="LUTLITE/CONFIG/APP.CFG",TEMP="APP.TMP",BACKUP="APP.BAK";
    static final int DEFAULT=100;
    static final String[] SCALES={"text_scale_percent","menu_scale_percent","icon_scale_percent"};
    static final int[] PERCENTS={80,100,120,140,170,200};
    static final String ORIGINAL="save_original_jpeg",RAW="save_raw";
    static final String GRID="gallery_grid",OVERVIEW="gallery_overview";
    private static int grid(Properties values){try{int n=Integer.parseInt(values.getProperty(GRID,"4"));return n>=2&&n<=5?n:4;}catch(NumberFormatException e){return 4;}}
    static synchronized int galleryGrid(File file)throws IOException{return grid(read(file));}
    static synchronized boolean galleryOverview(File file)throws IOException{return Boolean.parseBoolean(read(file).getProperty(OVERVIEW,"true"));}
    static synchronized void saveGallery(File file,int grid,boolean overview)throws IOException{
        if(grid<2||grid>5)throw new IllegalArgumentException("Unsupported gallery grid");
        Properties values=read(file);values.setProperty(GRID,String.valueOf(grid));values.setProperty(OVERVIEW,String.valueOf(overview));publish(file,values,RENAME);
    }
    interface Rename {boolean move(File from,File to);}
    private static final Rename RENAME=new Rename(){public boolean move(File from,File to){return from.renameTo(to);}};
    static boolean valid(int percent){for(int value:PERCENTS)if(value==percent)return true;return false;}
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
        return scale(file,0);
    }
    static synchronized int scale(File file,int kind)throws IOException{return percent(read(file),kind);}
    private static int percent(Properties values,int kind){
        try{int percent=Integer.parseInt(values.getProperty(SCALES[kind],"").trim());return valid(percent)?percent:DEFAULT;}
        catch(NumberFormatException invalid){return DEFAULT;}
    }
    static synchronized String lut(File file)throws IOException{return read(file).getProperty("selected_lut","@SLNEON");}
    static synchronized boolean[] outputs(File file)throws IOException{
        Properties values=read(file);boolean original=Boolean.parseBoolean(values.getProperty(ORIGINAL));
        return new boolean[]{original,!original&&Boolean.parseBoolean(values.getProperty(RAW))};
    }
    static synchronized void saveOutputs(File file,boolean original,boolean raw)throws IOException{
        if(original&&raw)throw new IllegalArgumentException("Choose one extra output format");
        Properties values=read(file);values.setProperty(ORIGINAL,String.valueOf(original));values.setProperty(RAW,String.valueOf(raw));publish(file,values,RENAME);
    }
    static synchronized void saveLut(File file,String id)throws IOException{
        Properties values=read(file);values.setProperty("selected_lut",id);publish(file,values,RENAME);
    }
    static void save(File file,int percent)throws IOException{
        save(file,percent,RENAME);
    }
    static synchronized void save(File file,int percent,Rename rename)throws IOException{
        saveScale(file,0,percent,rename);
    }
    static synchronized void saveScale(File file,int kind,int percent)throws IOException{saveScale(file,kind,percent,RENAME);}
    private static void saveScale(File file,int kind,int percent,Rename rename)throws IOException{
        if(!valid(percent))throw new IllegalArgumentException("Unsupported text size");
        Properties values=new Properties();
        try{values=read(file);}catch(IOException e){if(!e.getMessage().equals("Malformed app config"))throw e;}
        values.setProperty(SCALES[kind],String.valueOf(percent));publish(file,values,rename);
    }
    private static void publish(File file,Properties source,Rename rename)throws IOException{
        File directory=file.getParentFile();
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create "+directory);
        File temporary=new File(directory,TEMP),backup=new File(directory,BACKUP);
        try{
            Properties values=new Properties();
            for(int kind=0;kind<SCALES.length;kind++)values.setProperty(SCALES[kind],String.valueOf(percent(source,kind)));
            values.setProperty("selected_lut",source.getProperty("selected_lut","@SLNEON"));
            values.setProperty(GRID,String.valueOf(grid(source)));values.setProperty(OVERVIEW,source.getProperty(OVERVIEW,"true"));
            boolean original=Boolean.parseBoolean(source.getProperty(ORIGINAL));
            values.setProperty(ORIGINAL,String.valueOf(original));values.setProperty(RAW,String.valueOf(!original&&Boolean.parseBoolean(source.getProperty(RAW))));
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
