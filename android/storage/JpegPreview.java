package io.github.englandlobster.lutcamera;

import java.io.*;

/** Adapted from the GPL original LUT Camera's JpegPreview: bounded MPF preview
 * and EXIF orientation reads. Error messages translated to English. */
final class JpegPreview {
    static final class Found {
        final byte[] jpeg;final int orientation;final long offset;
        Found(byte[] jpeg,int orientation,long offset){this.jpeg=jpeg;this.orientation=orientation;this.offset=offset;}
    }
    static final int HEADER_BYTES=128*1024,MAX_PREVIEW_BYTES=4*1024*1024;
    private static final int LARGE_THUMBNAIL_VGA=0x010001,LARGE_THUMBNAIL_HD=0x010002,LARGE_THUMBNAIL_4K=0x010003;
    static Found read(File file)throws IOException{return read(file,true);}
    static int orientation(File file)throws IOException{return read(file,false).orientation;}
    private static Found read(File file,boolean preview)throws IOException{
        RandomAccessFile in=new RandomAccessFile(file,"r");
        try{
            long length=in.length();byte[] head=new byte[(int)Math.min(HEADER_BYTES,length)];in.readFully(head);
            if(head.length<4||(head[0]&255)!=255||(head[1]&255)!=216)throw new IOException("Not a JPEG photograph");
            int orientation=1;long previewAt=-1;int previewSize=0,at=2;
            while(at+4<=head.length&&(head[at]&255)==255){
                int marker=head[at+1]&255;
                if(marker==216||(marker>=208&&marker<=215)||marker==1){at+=2;continue;}
                if(marker==218||marker==217)break;
                int size=u16(head,at+2,false);if(size<2)break;
                int data=at+4,end=at+2+size;if(end>head.length)break;
                if(marker==225&&starts(head,data,end,"Exif\0\0"))orientation=orientation(head,data+6,end,orientation);
                else if(marker==226&&starts(head,data,end,"MPF\0")){
                    long[] found=largeThumbnail(head,data+4,end);
                    if(found!=null){previewAt=found[0];previewSize=(int)found[1];}
                }
                at=end;
            }
            if(previewAt<0||!preview)return new Found(null,orientation,-1);
            if(previewSize<4||previewSize>MAX_PREVIEW_BYTES||previewAt+previewSize>length)throw new IOException("Invalid embedded preview bounds");
            byte[] jpeg=new byte[previewSize];in.seek(previewAt);in.readFully(jpeg);
            if((jpeg[0]&255)!=255||(jpeg[1]&255)!=216)throw new IOException("Invalid embedded JPEG preview");
            return new Found(jpeg,orientation,previewAt);
        }finally{in.close();}
    }
    private static long[] largeThumbnail(byte[] b,int tiff,int end){
        if(tiff+8>end)return null;
        boolean little;
        if(b[tiff]=='I'&&b[tiff+1]=='I')little=true;else if(b[tiff]=='M'&&b[tiff+1]=='M')little=false;else return null;
        long ifd=u32(b,tiff+4,little);if(ifd<8||tiff+ifd+2>end)return null;
        int count=u16(b,tiff+(int)ifd,little);long best=-1,bestSize=0;int bestRank=0;
        for(int i=0;i<count;i++){
            int entry=tiff+(int)ifd+2+12*i;if(entry+12>end)return null;
            if(u16(b,entry,little)!=0xb002)continue;
            long bytes=u32(b,entry+4,little),values=u32(b,entry+8,little);
            if(bytes%16!=0||tiff+values+bytes>end)return null;
            for(int j=0;j<bytes/16;j++){
                int e=tiff+(int)values+16*j,type=(int)(u32(b,e,little)&0xffffff);
                long size=u32(b,e+4,little),offset=u32(b,e+8,little);
                int rank=type==LARGE_THUMBNAIL_HD?3:type==LARGE_THUMBNAIL_4K?2:type==LARGE_THUMBNAIL_VGA?1:0;
                if(j==0||offset==0||rank==0||rank<=bestRank)continue;
                best=tiff+offset;bestSize=size;bestRank=rank;
            }
        }
        return best<0?null:new long[]{best,bestSize};
    }
    private static int orientation(byte[] b,int tiff,int end,int fallback){
        if(tiff+8>end)return fallback;
        boolean little;
        if(b[tiff]=='I'&&b[tiff+1]=='I')little=true;else if(b[tiff]=='M'&&b[tiff+1]=='M')little=false;else return fallback;
        long ifd=u32(b,tiff+4,little);if(ifd<8||tiff+ifd+2>end)return fallback;
        int count=u16(b,tiff+(int)ifd,little);
        for(int i=0;i<count;i++){
            int entry=tiff+(int)ifd+2+12*i;if(entry+12>end)return fallback;
            if(u16(b,entry,little)==0x0112&&u16(b,entry+2,little)==3){int value=u16(b,entry+8,little);return value>=1&&value<=8?value:fallback;}
        }
        return fallback;
    }
    private static boolean starts(byte[] b,int at,int end,String text){
        if(at+text.length()>end)return false;
        for(int i=0;i<text.length();i++)if(b[at+i]!=(byte)text.charAt(i))return false;return true;
    }
    private static int u16(byte[] b,int at,boolean little){int x=b[at]&255,y=b[at+1]&255;return little?(y<<8)|x:(x<<8)|y;}
    private static long u32(byte[] b,int at,boolean little){long v=0;for(int i=0;i<4;i++)v|=(long)(b[at+(little?i:3-i)]&255)<<(8*i);return v;}
}
