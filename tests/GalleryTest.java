package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.*;

public final class GalleryTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void close(float actual,float expected){if(Math.abs(actual-expected)>0.01f)throw new AssertionError(actual+" != "+expected);}
    static File file(File root,String path)throws IOException{File f=new File(root,path);f.getParentFile().mkdirs();new FileOutputStream(f).close();return f;}
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]);check(GalleryFiles.scan(root).isEmpty());
        File first=file(root,"DCIM/100MSDCF/DSC00001.JPG"),second=file(root,"DCIM/100MSDCF/_DSC0002.jpg"),third=file(root,"DCIM/101MSDCF/DSC00001.JPG");
        file(root,"DCIM/100MSDCF/DSC00003.ARW");file(root,"DCIM/100MSDCF/DSC00004.JPG/nested");file(root,"DCIM/misc/DSC00005.JPG");file(root,"LUTLITE/SAMPLE.JPG");
        File outside=file(root,"outside/DSC00099.JPG");
        java.nio.file.Files.createSymbolicLink(new File(root,"DCIM/100MSDCF/DSC00099.JPG").toPath(),outside.getCanonicalFile().toPath());
        List<File> found=GalleryFiles.scan(root);check(found.equals(Arrays.asList(third.getCanonicalFile(),second.getCanonicalFile(),first.getCanonicalFile())));
        GalleryTransform transform=new GalleryTransform();float[] b=new float[4];
        transform.into(1616,1080,640,400,1,b);close(b[1],0);close(b[3],400);close((b[0]+b[2])/2,320);
        transform.zoom(12);transform.zoom(12);check(transform.zoom==32);transform.pan(100,100);transform.into(1616,1080,640,400,1,b);
        close(b[2],640);close(b[3],400);check(b[0]<0&&b[1]<0);
        transform.pan(-200,-200);transform.into(1616,1080,640,400,1,b);close(b[0],0);close(b[1],0);
        transform.reset();transform.into(1080,1616,640,400,4f/3,b);close((b[2]-b[0])*4f/3/(b[3]-b[1]),1080f/1616);
        transform.pan(20,20);transform.into(1080,1616,640,400,4f/3,b);close((b[0]+b[2])/2,320);close(b[1],0);
        transform.zoom(-12);transform.zoom(-12);check(transform.zoom==1&&transform.x==0&&transform.y==0);
        MenuKeys keys=new MenuKeys();keys.blockShutter();
        check(keys.route(518,0,0,0,false)==MenuKeys.EAT);check(keys.route(516,0,1,0,false)==MenuKeys.EAT);
        check(keys.route(518,0,1,0,false)==MenuKeys.EAT);check(keys.route(518,0,0,0,false)==MenuKeys.PASS);
        System.out.println("PASS gallery: DCF order/filter/link boundaries, fit/zoom/pan clamps, portrait physical aspect, cross-Activity shutter isolation");
    }
}
