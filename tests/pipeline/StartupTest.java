package org.paulyang.pmcalutlite;

import android.content.Context;
import android.hardware.Camera;
import android.os.Environment;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.hardware.CameraSequence;
import com.sony.scalar.sysutil.ScalarProperties;
import java.io.*;
import java.lang.reflect.*;
import java.security.MessageDigest;
import java.util.*;

/** Numerical/configuration fixtures only; no user photos, LUTs or firmware maps. */
public final class StartupTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void write(File file,byte[] data)throws IOException{
        file.getParentFile().mkdirs();FileOutputStream out=new FileOutputStream(file);try{out.write(data);}finally{out.close();}
    }
    static String hash(byte[] data)throws Exception{
        StringBuilder s=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(data))s.append(String.format(Locale.US,"%02x",b&255));return s.toString();
    }
    static String row(String memory,int pixels,int revision,String asset,byte[] data)throws Exception{
        return memory+"\t"+pixels+"\t"+revision+"\tlib"+memory+pixels+"m_PictureEffectPlus_00_0"+revision+".so\t"+asset+"\t"+data.length+"\t"+hash(data)+"\n";
    }
    static Object invoke(LutCapture capture,String method,Class<?>[] types,Object... args)throws Exception{
        Method m=LutCapture.class.getDeclaredMethod(method,types);m.setAccessible(true);
        try{return m.invoke(capture,args);}catch(InvocationTargetException e){throw (Exception)e.getCause();}
    }
    static File extract(LutCapture capture)throws Exception{
        return (File)invoke(capture,"extract",new Class<?>[]{String.class},"ILDEL400.CUB");
    }
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]);final Context context=new Context();context.cache=new File(root,"private-cache");
        context.assets.directory=new File(root,"assets");context.info.nativeLibraryDir=new File(root,"lib").getAbsolutePath();
        // Installed library directories can be aliases inside Android. Sony's AV
        // service needs the resolved path before the /android prefix is added.
        File realLibraries=new File(root,"installed-libraries").getCanonicalFile();realLibraries.mkdirs();
        java.nio.file.Files.createSymbolicLink(new File(context.info.nativeLibraryDir).toPath(),realLibraries.toPath());
        Environment.external=new File(root,"card");Environment.external.mkdirs();
        final List<String> events=new ArrayList<String>();CameraEx ex=new CameraEx();Camera camera=ex.camera;
        final List<Integer> rawShots=new ArrayList<Integer>();
        LutCapture capture=new LutCapture(context,new LutCapture.Host(){
            public void event(String n,String d){events.add(n+" "+d);}public void stage(String n,String d){}public void raw(Object r,int shot){rawShots.add(shot);}
        });
        byte[] map6={0,0,0,0,-1,-1,0,0,-1,-1,-1,-1,0,0,0,0,0,0,0,6};byte[] map24=map6.clone();map24[19]=24;
        String rows=row("unknown",16,0,"MAP6.BIN",map6)+row("ILDCSC_MUSASHI8Gb",24,1,"MAP24R1.BIN",map24);
        write(new File(context.assets.directory,"CAPMAP.TXT"),rows.getBytes("UTF-8"));
        write(new File(context.info.nativeLibraryDir,"libMAP6.so"),map6);write(new File(context.info.nativeLibraryDir,"libMAP24R1.so"),map24);
        CaptureMemoryMap.Selection selected=null;
        for(String[] pair:new String[][]{{"unknown","16","libMAP6.so"},{"ILDCSC_MUSASHI8Gb","24","libMAP24R1.so"}}){
            ScalarProperties.memory=pair[0];ScalarProperties.pixels=pair[1];
            selected=(CaptureMemoryMap.Selection)invoke(capture,"selectMap",new Class<?>[0]);
            check(selected.file.getName().equals(pair[2])&&!selected.firmware&&selected.avPath().startsWith("/android/"));
            check(selected.avPath().equals("/android"+new File(realLibraries,pair[2]).getCanonicalPath()));
        }
        final File lib=new File(context.info.nativeLibraryDir);File firmware=new File(root,"firmware");
        CaptureMemoryMap.Bundled bundled=new CaptureMemoryMap.Bundled(){public File extract(String n){return new File(lib,"lib"+n.substring(0,n.length()-4)+".so");}};
        List<CaptureMemoryMap.Entry> entries=CaptureMemoryMap.read(new ByteArrayInputStream(rows.getBytes("UTF-8")));
        write(new File(firmware,"libILDCSC_MUSASHI8Gb24m_PictureEffectPlus_00_00.so"),map6);
        check(!CaptureMemoryMap.select(entries,"ILDCSC_MUSASHI8Gb","24",firmware,bundled).firmware);
        write(new File(firmware,"libILDCSC_MUSASHI8Gb24m_PictureEffectPlus_00_02.so"),map24);
        check(CaptureMemoryMap.select(entries,"ILDCSC_MUSASHI8Gb","24",firmware,bundled).entry.revision==2);
        ScalarProperties.pixels="42";
        try{invoke(capture,"selectMap",new Class<?>[0]);throw new AssertionError();}catch(IOException expected){}
        ScalarProperties.pixels="24";write(new File(lib,"libMAP24R1.so"),map6);
        check(!((CaptureMemoryMap.Selection)invoke(capture,"selectMap",new Class<?>[0])).reviewed);
        write(new File(lib,"libMAP24R1.so"),new byte[3]);
        try{invoke(capture,"selectMap",new Class<?>[0]);throw new AssertionError();}catch(IOException expected){}

        byte[] cube="LUT_3D_SIZE 2\n0 0 0\n1 0 0\n0 1 0\n1 1 0\n0 0 1\n1 0 1\n0 1 1\n1 1 1\n".getBytes("UTF-8");
        write(new File(context.assets.directory,"ILDEL400.CUB"),cube);
        File old=new File(context.cache,"ILDEL400.CUB"),other=new File(context.cache,"keep.txt");write(old,new byte[3]);write(other,new byte[1]);
        File cached=extract(capture);check(cached.equals(new File(Environment.external,"LUTLITE/CACHE/ILDEL400.CUB"))&&!old.exists()&&other.exists());
        byte[] changed=(new String(cube,"UTF-8")+"# modified asset\n").getBytes("UTF-8");
        write(new File(context.assets.directory,"ILDEL400.CUB"),changed);extract(capture);
        check(Arrays.equals(changed,java.nio.file.Files.readAllBytes(cached.toPath())));
        context.assets.failRead=true;
        try{extract(capture);throw new AssertionError();}catch(IOException expected){check(expected.getMessage().contains(cached.getPath()));}
        check(!cached.exists());context.assets.failRead=false;extract(capture);
        Environment.external=new File(root,"blocked-card");write(new File(Environment.external,"LUTLITE"),new byte[1]);
        try{extract(capture);throw new AssertionError();}catch(IOException expected){check(expected.getMessage().contains("LUTLITE/CACHE"));}

        // Startup failure after settings changed and sequence opened must restore both.
        camera.actual.set("drive-mode","burst");camera.actual.set("storage-fmt","rawjpeg");CameraSequence.failRegister=true;
        capture.configure(ex,camera,true);
        LutCaptureTest.field(capture,"map",selected);camera.startPreview();
        try{capture.register(true);throw new AssertionError();}
        catch(InvocationTargetException expected){}
        check(CameraSequence.latest.registrations==2&&events.toString().contains("default_register_done")&&!events.toString().contains("map_register_done"));
        capture.close();check(CameraSequence.latest.releases==1&&"burst".equals(camera.actual.get("drive-mode"))&&"rawjpeg".equals(camera.actual.get("storage-fmt")));
        check(events.toString().contains("map_selected")&&events.toString().contains("free_bytes="));
        CameraSequence.failRegister=false;events.clear();
        capture.configure(ex,camera,true);capture.register(true);
        check(CameraSequence.latest.defaults==null);
        check(CameraSequence.latest.mapped.values.get("MEMORY_MAP_FILE").equals(selected.avPath()));
        check(Boolean.FALSE.equals(CameraSequence.latest.mapped.values.get("AUTO_RELEASE_LOCK_ENABLED"))&&Boolean.TRUE.equals(CameraSequence.latest.mapped.values.get("INTERIM_PRE_REVIEW_ENABLED")));
        check(CameraSequence.latest.registrations==2&&events.toString().contains("configured_unlock_done"));
        CameraSequence.ShutterSequenceCallback oldCallback=CameraSequence.latest.callback;CameraSequence.Options mapped=CameraSequence.latest.mapped;
        capture.rearm(2);check(CameraSequence.latest.registrations==3&&CameraSequence.latest.unlocks==3&&CameraSequence.latest.mapped==mapped);
        oldCallback.onShutterSequence(new CameraSequence.RawData());CameraSequence.latest.callback.onShutterSequence(new CameraSequence.RawData());
        check(rawShots.equals(Arrays.asList(1,2)));
        capture.setOutputs(true,false);capture.armOutputs();check(mapped.values.get("RECORD_COUNT").equals(2));
        CameraSequence.ShutterSequenceCallback pairedCallback=CameraSequence.latest.callback;
        capture.armOutputs();check(CameraSequence.latest.callback==pairedCallback);
        capture.setOutputs(false,true);capture.armOutputs();check(mapped.values.get("RECORD_COUNT").equals(1));
        capture.rearm(3);check(CameraSequence.latest.mapped.values.get("RECORD_COUNT").equals(1));
        capture.setOutputs(false,false);capture.close();
        capture.configure(ex,camera,false);capture.register(false);
        check(Boolean.TRUE.equals(CameraSequence.latest.defaults.values.get("AUTO_RELEASE_LOCK_ENABLED")));
        check(CameraSequence.latest.defaults.values.size()==1);capture.close();
        camera.actual.set("scene-mode","manual-exposure");camera.actual.set("iso-sensitivity","800");
        Camera.Parameters lastWrite=camera.last;CameraSettingsReader reader=new CameraSettingsReader();
        CameraSettings snapshot=reader.read(camera,true,525);
        check(snapshot.mode().equals("M")&&snapshot.iso().equals("ISO 800")&&camera.last==lastWrite);
        check(snapshot.binding(0).contains("unavailable")); // Missing Scalar APIs do not fabricate defaults.
        System.out.println("PASS startup: 5R/A7II map paths, firmware revisions, modified bundled maps/LUTs, map size rejection, SD extraction refresh/failure, scoped cleanup, settings/sequence restoration");
    }
}
