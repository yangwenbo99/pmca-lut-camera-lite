package org.paulyang.pmcalutlite;

import java.io.*;
import java.security.MessageDigest;
import java.util.*;

/** Versioned, content-addressed preview fits. All generated paths use DOS 8.3 names. */
final class PreviewCache {
    // Bump these when the corresponding fitting algorithm or LUT evaluation changes.
    static final String STYLE_VERSION="style-standard-zero-1",MATRIX_VERSION="matrix-gamma-1";
    static Map<String,String> baseline(){
        Map<String,String> p=new TreeMap<String,String>();p.put("color-mode","standard");
        for(String axis:StylePreview.AXES)p.put(axis,"0");return p;
    }
    static boolean mismatch(Map<String,String> p){
        if(!"standard".equals(p.get("color-mode")))return true;
        for(String axis:StylePreview.AXES)if(StylePreview.number(p,axis,99)!=0)return true;return false;
    }
    static String capabilities(Map<String,Map<String,String>> capabilities){
        StringBuilder s=new StringBuilder();
        for(Map.Entry<String,Map<String,String>> entry:new TreeMap<String,Map<String,String>>(capabilities).entrySet()){
            Map<String,String> p=entry.getValue(),used=new TreeMap<String,String>();
            used.put("color-mode-values",p.get("color-mode-values"));
            for(String axis:StylePreview.AXES){
                used.put(axis,p.containsKey(axis)?"present":"absent");
                for(String bound:new String[]{"min-","max-"})used.put(bound+axis,String.valueOf(StylePreview.number(p,bound+axis,StylePreview.number(p,axis,0))));
            }
            s.append(entry.getKey()).append(':').append(used).append('\n');
        }
        return s.toString();
    }
    static String styleKey(String lut,String calibration,Map<String,Map<String,String>> capabilities)throws IOException{
        return hash((STYLE_VERSION+"\n"+lut+"\n"+calibration+"\n"+capabilities(capabilities)).getBytes("UTF-8"));
    }
    static String matrixKey(String lut)throws IOException{return hash((MATRIX_VERSION+"\n"+lut).getBytes("US-ASCII"));}
    static String hash(byte[] bytes){
        try{return hex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.US,"%02x",b&255));return s.toString();}
    static File file(File root,String kind,String key){return new File(new File(root,kind),key.substring(0,8).toUpperCase(Locale.US)+".FIT");}
    static byte[] read(File root,String kind,String key)throws IOException{
        File file=file(root,kind,key);if(!file.exists())return null;
        DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(file)));
        try{
            if(!"LTPVC001".equals(in.readUTF())||!key.equals(in.readUTF()))throw new IOException("Stale preview cache");
            String digest=in.readUTF();int length=in.readInt();if(length<1||length>16384)throw new IOException("Invalid preview cache size");
            byte[] data=new byte[length];in.readFully(data);
            if(in.read()!=-1||!hash(data).equals(digest))throw new IOException("Damaged preview cache");return data;
        }finally{in.close();}
    }
    static void write(File root,String kind,String key,byte[] data)throws IOException{
        if(data.length<1||data.length>16384)throw new IOException("Invalid preview cache size");
        File file=file(root,kind,key),parent=file.getParentFile();
        if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Cannot create preview cache directory");
        File temp=new File(parent,key.substring(0,8).toUpperCase(Locale.US)+".TMP");
        try{
            FileOutputStream stream=new FileOutputStream(temp);DataOutputStream out=new DataOutputStream(stream);
            try{out.writeUTF("LTPVC001");out.writeUTF(key);out.writeUTF(hash(data));out.writeInt(data.length);out.write(data);out.flush();stream.getFD().sync();}
            finally{out.close();}
            // Camera SD filesystems may refuse rename-over-existing. Cache entries
            // are disposable: an interruption here simply leaves a cache miss.
            if(file.exists()&&!file.delete())throw new IOException("Cannot replace preview cache");
            if(!temp.renameTo(file))throw new IOException("Cannot publish preview cache");
        }finally{if(temp.exists())temp.delete();}
    }
    static byte[] styles(List<StylePreview.Fit> fits)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(bytes);out.writeInt(fits.size());
        for(StylePreview.Fit fit:fits){out.writeUTF(fit.style);out.writeBoolean(fit.saturationActive);for(int v:fit.values)out.writeInt(v);out.writeDouble(fit.mae);out.writeDouble(fit.p95);}
        out.close();return bytes.toByteArray();
    }
    static List<StylePreview.Fit> styles(byte[] bytes,StylePreview model)throws IOException{
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes));int count=in.readInt();
        if(count<1||count>model.styles.size())throw new IOException("Invalid cached style count");
        List<StylePreview.Fit> result=new ArrayList<StylePreview.Fit>();Set<String> seen=new HashSet<String>();double previous=-1;
        for(int i=0;i<count;i++){
            String name=in.readUTF();StylePreview.Style style=model.styles.get(name);int active=in.readUnsignedByte();
            if(style==null||!seen.add(name)||active!=(style.saturationActive?1:0))throw new IOException("Invalid cached style");
            int[] values=new int[4];for(int j=0;j<4;j++){values[j]=in.readInt();int limit=j<2?3:7;if(values[j]<-limit||values[j]>limit)throw new IOException("Invalid cached setting");}
            if(active==0&&values[1]!=0)throw new IOException("Inactive cached saturation");
            double mae=in.readDouble(),p95=in.readDouble();
            if(Double.isNaN(mae)||Double.isNaN(p95)||mae<previous||mae<0||mae>255||p95<0||p95>255)throw new IOException("Invalid cached error");
            result.add(new StylePreview.Fit(name,values,mae,p95,active==1));previous=mae;
        }
        if(in.read()!=-1)throw new IOException("Trailing cached styles");return result;
    }
}
