package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.Arrays;

/** Adapted GPL upstream fixture: both TIFF byte orders, orientation and MPF bounds. */
public final class JpegPreviewTest {
    public static void main(String[] args)throws Exception{
        File dir=new File(args[0]);dir.mkdirs();
        byte[] preview={(byte)0xff,(byte)0xd8,1,2,3,4,5,(byte)0xff,(byte)0xd9};
        for(boolean little:new boolean[]{true,false})for(int orientation=1;orientation<=8;orientation++){
            File f=new File(dir,(little?"II":"MM")+orientation+".JPG");write(f,photo(little,orientation,preview,0x010002,true));
            JpegPreview.Found found=JpegPreview.read(f);
            check(Arrays.equals(found.jpeg,preview));check(found.orientation==orientation&&JpegPreview.orientation(f)==orientation);
        }
        File plain=new File(dir,"PLAIN.JPG");write(plain,photo(true,8,preview,0x010002,false));
        JpegPreview.Found none=JpegPreview.read(plain);check(none.jpeg==null&&none.orientation==8);
        File other=new File(dir,"OTHER.JPG");write(other,photo(true,1,preview,0x020002,true));check(JpegPreview.read(other).jpeg==null);
        File cut=new File(dir,"CUT.JPG");byte[] whole=photo(true,1,preview,0x010002,true);write(cut,Arrays.copyOf(whole,whole.length-4));
        try{JpegPreview.read(cut);throw new AssertionError("truncated preview accepted");}catch(IOException expected){}
        System.out.println("PASS JPEG preview: exact embedded bytes, both byte orders, eight orientations, missing/foreign MPF, truncated file");
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void write(File f,byte[] data)throws IOException{FileOutputStream out=new FileOutputStream(f);try{out.write(data);}finally{out.close();}}
    static byte[] photo(boolean little,int orientation,byte[] preview,int type,boolean mpf)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(255);out.write(216);
        ByteArrayOutputStream exif=new ByteArrayOutputStream();exif.write("Exif\0\0".getBytes("ISO-8859-1"));
        exif.write(tiffHeader(little));exif.write(u16(1,little));
        exif.write(u16(0x0112,little));exif.write(u16(3,little));exif.write(u32(1,little));exif.write(u16(orientation,little));exif.write(u16(0,little));exif.write(u32(0,little));
        segment(out,225,exif.toByteArray());int mpHeaderAt=-1;ByteArrayOutputStream mp=null;
        if(mpf){
            mp=new ByteArrayOutputStream();mp.write("MPF\0".getBytes("ISO-8859-1"));mp.write(tiffHeader(little));mp.write(u16(1,little));
            mp.write(u16(0xb002,little));mp.write(u16(7,little));mp.write(u32(32,little));mp.write(u32(26,little));mp.write(u32(0,little));
            mp.write(new byte[32]);mpHeaderAt=out.size()+8;
        }
        byte[] mpBytes=mp==null?null:mp.toByteArray();int mainAt=out.size()+(mpBytes==null?0:4+mpBytes.length);
        byte[] main={(byte)255,(byte)218,0,2,9,9,9,(byte)255,(byte)217};int previewAt=mainAt+main.length;
        if(mpBytes!=null){
            int entries=30;System.arraycopy(entry(0x030000|0xa0000000,previewAt,0,little),0,mpBytes,entries,16);
            System.arraycopy(entry(type,preview.length,previewAt-mpHeaderAt,little),0,mpBytes,entries+16,16);segment(out,226,mpBytes);
        }
        out.write(main);out.write(preview);return out.toByteArray();
    }
    static byte[] entry(int attr,int size,int offset,boolean little)throws IOException{
        ByteArrayOutputStream e=new ByteArrayOutputStream();e.write(u32(attr,little));e.write(u32(size,little));e.write(u32(offset,little));e.write(new byte[4]);return e.toByteArray();
    }
    static byte[] tiffHeader(boolean little)throws IOException{
        ByteArrayOutputStream t=new ByteArrayOutputStream();t.write(little?'I':'M');t.write(little?'I':'M');t.write(u16(42,little));t.write(u32(8,little));return t.toByteArray();
    }
    static void segment(ByteArrayOutputStream out,int marker,byte[] data)throws IOException{out.write(255);out.write(marker);out.write((data.length+2)>>8);out.write((data.length+2)&255);out.write(data);}
    static byte[] u16(int v,boolean little){return little?new byte[]{(byte)v,(byte)(v>>8)}:new byte[]{(byte)(v>>8),(byte)v};}
    static byte[] u32(long v,boolean little){byte[] b=new byte[4];for(int i=0;i<4;i++)b[little?i:3-i]=(byte)(v>>(8*i));return b;}
}
