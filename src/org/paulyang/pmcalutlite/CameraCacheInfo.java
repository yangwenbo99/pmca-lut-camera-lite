package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.*;

/** Portable camera snapshot for the desktop cache builder; no Android dependencies. */
final class CameraCacheInfo {
    static final String PATH="LUTLITE/CONFIG/CAMERA.INF",BINARY_VERSION="SLUTB001";
    private static final int LIMIT=512*1024;
    final String identity,context;
    final byte[] calibration;
    final Map<String,Map<String,String>> capabilities=new LinkedHashMap<String,Map<String,String>>();
    final boolean matrixSupported;
    CameraCacheInfo(String identity,String context,byte[] calibration,Map<String,Map<String,String>> capabilities,boolean matrixSupported){
        this.identity=identity;this.context=context;this.calibration=calibration.clone();this.matrixSupported=matrixSupported;
        for(Map.Entry<String,Map<String,String>> entry:capabilities.entrySet()){
            Map<String,String> source=entry.getValue(),used=new TreeMap<String,String>();
            for(String key:new String[]{"color-mode","color-mode-values","scene-mode"})if(source.get(key)!=null)used.put(key,source.get(key));
            for(String axis:StylePreview.AXES)for(String prefix:new String[]{"","min-","max-"}){
                String key=prefix+axis;if(source.get(key)!=null)used.put(key,source.get(key));
            }
            this.capabilities.put(entry.getKey(),used);
        }
    }
    static String context(Map<String,String> baseline){
        if(baseline.get("scene-mode")==null||baseline.get("color-mode-values")==null)return "";
        Map<String,String> relevant=new TreeMap<String,String>();
        for(String key:new String[]{"scene-mode","color-mode-values","whitebalance","dro-mode","picture-effect","rgb-matrix-mode"})
            relevant.put(key,baseline.get(key));
        if("color-temp".equals(baseline.get("whitebalance")))relevant.put("color-temperture-white-balance",baseline.get("color-temperture-white-balance"));
        return relevant.toString();
    }
    boolean reusable(String camera,String calibrationDigest,String current,StylePreview model){
        if(camera.length()==0||current.length()==0||!identity.equals(camera)||!context.equals(current)||
            model==null||capabilities.isEmpty()||!PreviewCache.hash(calibration).equals(calibrationDigest))return false;
        // Without explicit bounds the fitter fixes a control at its current value.
        // Such a snapshot must be refreshed rather than assuming it is still current.
        for(Map.Entry<String,Map<String,String>> entry:capabilities.entrySet()){
            StylePreview.Style style=model.styles.get(entry.getKey());if(style==null)return false;
            for(int i=0;i<4;i++){
                if(i==1&&!style.saturationActive)continue;
                Map<String,String> p=entry.getValue();String axis=StylePreview.AXES[i];
                if(p.get(axis)==null)return false;
                try{if(Integer.parseInt(p.get("min-"+axis))>Integer.parseInt(p.get("max-"+axis)))return false;}
                catch(NumberFormatException e){return false;}
            }
        }return true;
    }
    static byte[] bytes(InputStream in,int limit)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] block=new byte[4096];int n;
        while((n=in.read(block))!=-1){if(out.size()+n>limit)throw new IOException("Camera info exceeds size limit");out.write(block,0,n);}return out.toByteArray();
    }
    void write(File file)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream data=new DataOutputStream(bytes);
        data.writeUTF("LTCAM002");data.writeUTF(PreviewCache.STYLE_VERSION);data.writeUTF(PreviewCache.MATRIX_VERSION);data.writeUTF(BINARY_VERSION);
        data.writeUTF(identity);data.writeUTF(context);data.writeBoolean(matrixSupported);data.writeInt(calibration.length);data.write(calibration);data.writeInt(capabilities.size());
        for(Map.Entry<String,Map<String,String>> entry:capabilities.entrySet()){
            data.writeUTF(entry.getKey());data.writeInt(entry.getValue().size());
            for(Map.Entry<String,String> value:entry.getValue().entrySet()){data.writeUTF(value.getKey());data.writeUTF(value.getValue());}
        }
        data.close();byte[] payload=bytes.toByteArray();
        // Check the complete snapshot before replacing an older export.
        parse(payload);
        File parent=file.getAbsoluteFile().getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Cannot create camera info directory");
        File temp=new File(parent,"CAMERA.TMP");
        try{
            FileOutputStream stream=new FileOutputStream(temp);DataOutputStream out=new DataOutputStream(stream);
            try{out.writeUTF(PreviewCache.hash(payload));out.writeInt(payload.length);out.write(payload);out.flush();stream.getFD().sync();}finally{out.close();}
            if(file.exists()&&!file.delete())throw new IOException("Cannot replace camera info");
            if(!temp.renameTo(file))throw new IOException("Cannot publish camera info");
        }finally{if(temp.exists())temp.delete();}
    }
    static CameraCacheInfo read(File file)throws IOException{
        DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)));
        try{
            String digest=in.readUTF();int length=in.readInt();if(length<1||length>LIMIT)throw new IOException("Invalid camera info size");
            byte[] payload=new byte[length];in.readFully(payload);
            if(in.read()!=-1||!PreviewCache.hash(payload).equals(digest))throw new IOException("Damaged camera info");return parse(payload);
        }finally{in.close();}
    }
    private static CameraCacheInfo parse(byte[] payload)throws IOException{
        if(payload.length>LIMIT)throw new IOException("Camera info exceeds size limit");
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(payload));
        if(!"LTCAM002".equals(in.readUTF()))throw new IOException("Unsupported camera info format; export again");
        if(!PreviewCache.STYLE_VERSION.equals(in.readUTF())||!PreviewCache.MATRIX_VERSION.equals(in.readUTF())||!BINARY_VERSION.equals(in.readUTF()))
            throw new IOException("Camera/PC fitter versions differ; use the matching utility and export again");
        String identity=in.readUTF(),context=in.readUTF();int flag=in.readUnsignedByte();if(flag>1)throw new IOException("Invalid matrix capability");
        int length=in.readInt();if(length<0||length>LIMIT||length>in.available())throw new IOException("Invalid calibration size");
        byte[] calibration=new byte[length];in.readFully(calibration);
        StylePreview model=length==0?null:new StylePreview(new ByteArrayInputStream(calibration));
        int count=in.readInt();if(count<0||count>13||model==null&&count!=0)throw new IOException("Invalid style capabilities");
        Map<String,Map<String,String>> capabilities=new LinkedHashMap<String,Map<String,String>>();
        for(int i=0;i<count;i++){
            String name=in.readUTF();if(!model.styles.containsKey(name)||capabilities.containsKey(name))throw new IOException("Unknown/duplicate style capability");
            int fields=in.readInt();if(fields<1||fields>15)throw new IOException("Invalid capability fields");
            Map<String,String> values=new TreeMap<String,String>();
            for(int j=0;j<fields;j++){String key=in.readUTF();if(values.put(key,in.readUTF())!=null)throw new IOException("Duplicate capability field");}
            if(!name.equals(values.get("color-mode-values")))throw new IOException("Invalid style capability name");capabilities.put(name,values);
        }
        if(in.read()!=-1)throw new IOException("Trailing camera info");
        CameraCacheInfo result=new CameraCacheInfo(identity,context,calibration,capabilities,flag==1);
        if(!result.capabilities.equals(capabilities))throw new IOException("Unknown capability fields");return result;
    }
}
