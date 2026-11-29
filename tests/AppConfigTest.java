package org.paulyang.pmcalutlite;

import java.io.*;

public final class AppConfigTest {
    private static final class NoOverwrite implements AppConfig.Rename {
        int refused;String failFrom;boolean failRestore;
        public boolean move(File from,File to){
            if(to.exists()){refused++;return false;}
            return !from.getName().equals(failFrom)&&!(failRestore&&from.getName().equals(AppConfig.BACKUP))&&from.renameTo(to);
        }
    }
    private static void check(boolean value){if(!value)throw new AssertionError();}
    private static void write(File file,String text)throws IOException{
        FileOutputStream output=new FileOutputStream(file);try{output.write(text.getBytes("ISO-8859-1"));}finally{output.close();}
    }
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]),file=new File(root,AppConfig.PATH);
        for(String part:(AppConfig.PATH+"/"+AppConfig.TEMP+"/"+AppConfig.BACKUP).split("/"))check(part.matches("[A-Z0-9]{1,8}(\\.[A-Z0-9]{1,3})?"));
        check(AppConfig.load(file)==100&&!file.exists());
        check(AppConfig.galleryGrid(file)==4&&AppConfig.galleryOverview(file));
        NoOverwrite card=new NoOverwrite();
        for(int percent:new int[]{80,100,120,140,170,200,100}){
            AppConfig.save(file,percent,card);check(AppConfig.load(file)==percent);
            check(!new File(file.getParentFile(),AppConfig.TEMP).exists());
        }
        check(AppConfig.pixels(18,120)==22&&AppConfig.pixels(20,120)==24&&AppConfig.pixels(22,120)==26);
        for(String value:new String[]{"","wrong","-20","0","79","81","141","99999999999999999"}){
            write(file,"text_scale_percent="+value+"\n");check(AppConfig.load(file)==100);
        }
        write(file,"text_scale_percent= 120 \n");check(AppConfig.load(file)==120);
        // A partial temporary file from an interrupted save cannot override the published config.
        File temporary=new File(file.getParentFile(),AppConfig.TEMP);write(temporary,"text_scale_percent=140\n");
        check(AppConfig.load(file)==120);check(temporary.delete());
        // Unwritable staging path leaves the previously published choice intact.
        check(temporary.mkdir());File blocker=new File(temporary,"blocker");write(blocker,"keep");
        try{AppConfig.save(file,80);throw new AssertionError();}catch(IOException expected){}
        check(AppConfig.load(file)==120&&blocker.isFile());check(blocker.delete()&&temporary.delete());
        try{AppConfig.save(file,900);throw new AssertionError();}catch(IllegalArgumentException expected){}
        check(AppConfig.load(file)==120);
        // Read corruption is reported and never silently rewritten during startup.
        write(file,"text_scale_percent=\\uZZZZ\n");long length=file.length();
        try{AppConfig.load(file);throw new AssertionError();}catch(IOException expected){}
        check(file.length()==length);
        AppConfig.save(file,140);check(AppConfig.load(file)==140);
        File blockedParent=new File(root,"not-a-directory");write(blockedParent,"keep");
        try{AppConfig.save(new File(blockedParent,"APP.CFG"),120);throw new AssertionError();}catch(IOException expected){}
        check(blockedParent.isFile());
        // Only named app preferences are consumed or saved, even if native keys are present.
        write(file,"text_scale_percent=120\naperture=560\niso-sensitivity=800\nfocus-mode=manual\n");
        check(AppConfig.load(file)==120);AppConfig.save(file,140);
        java.util.Properties persisted=new java.util.Properties();FileInputStream input=new FileInputStream(file);
        try{persisted.load(input);}finally{input.close();}
        check(persisted.size()==10&&"140".equals(persisted.getProperty("text_scale_percent")));
        check(AppConfig.preview(file)[0]==0&&AppConfig.preview(file)[1]==0);
        AppConfig.savePreview(file,2,622);
        AppConfig.saveGallery(file,5,false);
        AppConfig.saveScale(file,1,170);AppConfig.saveScale(file,2,200);
        AppConfig.saveLut(file,"SLFADE.CUB");check(AppConfig.load(file)==140&&AppConfig.lut(file).equals("SLFADE.CUB"));
        check(AppConfig.scale(file,1)==170&&AppConfig.scale(file,2)==200);
        check(AppConfig.galleryGrid(file)==5&&!AppConfig.galleryOverview(file));
        check(AppConfig.preview(file)[0]==2&&AppConfig.preview(file)[1]==622);
        try{AppConfig.savePreview(file,1,518);throw new AssertionError();}catch(IllegalArgumentException expected){}
        check(!AppConfig.outputs(file)[0]&&!AppConfig.outputs(file)[1]);
        AppConfig.saveOutputs(file,true,false);AppConfig.saveLut(file,"SLFADE.CUB");AppConfig.saveScale(file,1,170);
        check(AppConfig.outputs(file)[0]&&!AppConfig.outputs(file)[1]&&AppConfig.scale(file,2)==200);
        AppConfig.saveOutputs(file,false,true);check(!AppConfig.outputs(file)[0]&&AppConfig.outputs(file)[1]);
        try{AppConfig.saveOutputs(file,true,true);throw new AssertionError();}catch(IllegalArgumentException expected){}
        check(AppConfig.outputs(file)[1]);
        AppConfig.save(file,120);check(AppConfig.lut(file).equals("SLFADE.CUB"));AppConfig.save(file,140);
        check(AppConfig.scale(file,1)==170&&AppConfig.scale(file,2)==200);
        File backup=new File(file.getParentFile(),AppConfig.BACKUP);
        // Failed publication restores the previous config without rename-over-existing.
        card.failFrom=AppConfig.TEMP;
        try{AppConfig.save(file,80,card);throw new AssertionError();}catch(IOException expected){check(expected.getMessage().contains("restored"));}
        check(file.isFile()&&AppConfig.load(file)==140&&!backup.exists());
        // If restoring also fails, a fresh launch can still load the backup.
        card.failRestore=true;
        try{AppConfig.save(file,80,card);throw new AssertionError();}catch(IOException expected){check(expected.getMessage().contains("retained"));}
        check(!file.exists()&&backup.isFile()&&AppConfig.load(file)==140&&!temporary.exists());
        card.failFrom=null;card.failRestore=false;AppConfig.save(file,120,card);
        check(AppConfig.load(file)==120&&!backup.exists());
        // Interrupted between backup and publication: ignore TMP and use the previous value.
        check(file.renameTo(backup));write(temporary,"text_scale_percent=80\n");
        check(AppConfig.load(file)==120);AppConfig.save(file,140,card);
        check(AppConfig.load(file)==140&&!backup.exists()&&!temporary.exists());
        // Interrupted after publication: CFG wins over the leftover older backup.
        write(backup,"text_scale_percent=80\n");check(AppConfig.load(file)==140);
        AppConfig.save(file,100,card);check(AppConfig.load(file)==100&&!backup.exists());
        // Failure to move the current config does not delete or overwrite it.
        card.failFrom=file.getName();
        try{AppConfig.save(file,80,card);throw new AssertionError();}catch(IOException expected){check(expected.getMessage().contains("back up"));}
        check(AppConfig.load(file)==100&&file.isFile()&&!temporary.exists());
        check(card.refused==0);
        check(AppConfig.galleryGrid(file)==5&&!AppConfig.galleryOverview(file));
        for(int size=2;size<=5;size++){AppConfig.saveGallery(file,size,true);check(AppConfig.galleryGrid(file)==size&&AppConfig.galleryOverview(file));}
        try{AppConfig.saveGallery(file,6,true);throw new AssertionError();}catch(IllegalArgumentException expected){}
        write(file,"gallery_grid=99\n");check(AppConfig.galleryGrid(file)==4&&AppConfig.galleryOverview(file));
        System.out.println("PASS SD app config: no-overwrite filesystem repeated saves, failed-publication rollback, backup recovery after interruption, CFG priority, explicit app-only keys, 8.3 paths, invalid values, failed-write preservation");
    }
}
