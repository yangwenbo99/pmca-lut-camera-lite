package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.*;

/** Host-only command-line adapter; cache formats and style fitting are app classes. */
public final class CacheBuilder {
    private static byte[] nativeCall(String helper,byte[] input,String... arguments)throws Exception{
        List<String> command=new ArrayList<String>();command.add(helper);command.addAll(Arrays.asList(arguments));
        Process process=new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try{
            OutputStream stdin=process.getOutputStream();try{stdin.write(input);}finally{stdin.close();}
            byte[] result=CameraCacheInfo.bytes(process.getInputStream(),16384);
            if(process.waitFor()!=0)throw new IOException("Native cache operation failed: "+arguments[0]);return result;
        }finally{process.destroy();}
    }
    private static void inspect(CameraCacheInfo info){
        System.out.println("Camera: "+info.identity);
        System.out.println("Capability context: "+info.context);
        System.out.println("Calibration SHA-256: "+(info.calibration.length==0?"unavailable":PreviewCache.hash(info.calibration)));
        System.out.println("Matrix/gamma supported: "+info.matrixSupported);
        System.out.println("Style baseline: Standard / contrast 0 / saturation 0 / WB A-B 0 / WB G-M 0");
        System.out.println("Styles: "+info.capabilities.size());
        for(Map.Entry<String,Map<String,String>> entry:info.capabilities.entrySet())System.out.println("  "+entry.getKey()+": "+entry.getValue());
        System.out.println("Formats: "+CameraCacheInfo.BINARY_VERSION+" / "+PreviewCache.STYLE_VERSION+" / "+PreviewCache.MATRIX_VERSION);
    }
    private static void style(File directory,String digest,CameraCacheInfo info,StylePreview model,String helper,File binary)throws Exception{
        String key=PreviewCache.styleKey(digest,PreviewCache.hash(info.calibration),info.capabilities);
        try{byte[] saved=PreviewCache.read(directory,"STYLES",key);if(saved!=null){PreviewCache.styles(saved,model);System.out.println("  styles reused");return;}}
        catch(IOException invalid){System.out.println("  rebuilding style cache: "+invalid.getMessage());}
        int[] target=model.baselineColours(PreviewCache.baseline());byte[] input=new byte[72];
        for(int i=0;i<24;i++)for(int c=0;c<3;c++)input[i*3+c]=(byte)(target[i]>>(16-8*c));
        byte[] output=nativeCall(helper,input,"apply",binary.getPath(),digest);
        if(output.length!=72)throw new IOException("Invalid native chart result");
        for(int i=0;i<24;i++)target[i]=0xff000000|((output[i*3]&255)<<16)|((output[i*3+1]&255)<<8)|(output[i*3+2]&255);
        List<StylePreview.Fit> fits=new ArrayList<StylePreview.Fit>();
        for(Map<String,String> capability:info.capabilities.values())fits.addAll(model.fit(target,capability));
        Collections.sort(fits,new Comparator<StylePreview.Fit>(){public int compare(StylePreview.Fit a,StylePreview.Fit b){return Double.compare(a.mae,b.mae);}});
        if(fits.isEmpty())throw new IOException("No applicable calibrated styles in camera info");
        PreviewCache.write(directory,"STYLES",key,PreviewCache.styles(fits));
        System.out.println("  styles generated: "+fits.size()+" / best "+fits.get(0).style+" / MAE "+fits.get(0).mae);
    }
    private static void matrix(File directory,String digest,String helper,File binary)throws Exception{
        String key=PreviewCache.matrixKey(digest);
        try{
            byte[] saved=PreviewCache.read(directory,"MATRIX",key);
            if(saved!=null&&NativePreviewProfile.read(new ByteArrayInputStream(saved),digest).fitVersion==1){System.out.println("  matrix reused");return;}
        }catch(IOException invalid){System.out.println("  rebuilding matrix cache: "+invalid.getMessage());}
        byte[] fitted=nativeCall(helper,new byte[0],"matrix",binary.getPath(),digest);
        NativePreviewProfile.read(new ByteArrayInputStream(fitted),digest);PreviewCache.write(directory,"MATRIX",key,fitted);
        System.out.println("  matrix generated");
    }
    public static void main(String[] args)throws Exception{
        if(args.length==2&&"inspect".equals(args[0])){inspect(CameraCacheInfo.read(new File(args[1])));return;}
        if(args.length<5||!"build".equals(args[0]))throw new IllegalArgumentException("build INFO-or-- NATIVE OUTPUT LUT...");
        CameraCacheInfo info="-".equals(args[1])?null:CameraCacheInfo.read(new File(args[1]));
        StylePreview model=info==null||info.calibration.length==0?null:new StylePreview(new ByteArrayInputStream(info.calibration));
        if(info!=null){inspect(info);if(model==null||info.capabilities.isEmpty())System.out.println("Style cache skipped: no calibrated capabilities exported.");}
        File directory=new File(args[3]);if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Cannot create output directory");
        int failed=0;
        for(int i=4;i<args.length;i++){
            File cube=new File(args[i]);System.out.println("["+(i-3)+"/"+(args.length-4)+"] "+cube);
            try{
                String digest=LutFiles.digest(cube);File binary=LutFiles.binary(directory,digest);
                System.out.print("  "+new String(nativeCall(args[2],new byte[0],"prepare",cube.getPath(),binary.getPath(),digest),"US-ASCII"));
                if(!digest.equals(LutFiles.digest(cube))){binary.delete();throw new IOException("LUT changed during compilation; retry");}
                if(info!=null){
                    if(info.matrixSupported)matrix(directory,digest,args[2],binary);
                    if(model!=null&&!info.capabilities.isEmpty())style(directory,digest,info,model,args[2],binary);
                }
            }catch(Exception e){failed++;System.err.println("FAILED "+cube+": "+e.getMessage());}
        }
        System.out.println("Completed: "+(args.length-4-failed)+" / failed: "+failed+" / output: "+directory);
        if(failed>0)System.exit(1);
    }
}
