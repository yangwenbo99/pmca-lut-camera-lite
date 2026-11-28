package org.paulyang.pmcalutlite;

import android.content.Context;
import android.database.Cursor;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.SystemClock;
import java.io.*;
import java.lang.reflect.Method;

/** Worker-only previews and bounded full-JPEG detail. Sony fit has no fallback. */
final class GalleryLoader {
    interface Events {void event(String name,String detail);}
    static final class Image {
        final Bitmap bitmap;final String source;
        Image(Bitmap bitmap,String source){this.bitmap=bitmap;this.source=source;}
    }
    static final class Detail {
        final Bitmap bitmap;final GalleryRegion region;final int width,height;
        Detail(Bitmap bitmap,GalleryRegion region,int width,int height){this.bitmap=bitmap;this.region=region;this.width=width;this.height=height;}
    }
    private final Context context;private final boolean sony;private final Events events;
    GalleryLoader(Context context,boolean sony,Events events){this.context=context;this.sony=sony;this.events=events;}
    Image load(File file,String indexedUri)throws Exception{
        return load(file,indexedUri,1920,2073600);
    }
    Image thumbnail(File file,String indexedUri)throws Exception{
        long start=SystemClock.elapsedRealtime();
        try{
            ExifInterface exif=new ExifInterface(file.getPath());byte[] jpeg=exif.getThumbnail();
            events.event("gallery_exif_thumbnail","file="+file.getName()+" bytes="+(jpeg==null?0:jpeg.length)+" read_ms="+(SystemClock.elapsedRealtime()-start));
            if(jpeg!=null&&jpeg.length>0){
                int orientation=exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,1);if(orientation<1||orientation>8)orientation=1;
                return decode(file,jpeg,"EXIF thumbnail",orientation,256,49152);
            }
        }catch(Exception e){events.event("gallery_exif_fallback",file.getName()+" "+e);}
        catch(LinkageError e){events.event("gallery_exif_fallback",file.getName()+" "+e);}
        return load(file,indexedUri,256,49152);
    }
    private Image load(File file,String indexedUri,int edge,int pixels)throws Exception{
        if(!file.isFile())throw new IOException("Photo is no longer available");
        byte[] jpeg=null;String source;int orientation=1;
        if(sony){
            String uri=indexedUri;
            if(uri==null){
                Class<?> media=Class.forName("com.sony.scalar.provider.AvindexStore$Images$Media");
                Uri external=(Uri)media.getField("EXTERNAL_CONTENT_URI").get(null);
                String selection="dcf_folder_number="+Integer.parseInt(file.getParentFile().getName().substring(0,3))+" AND dcf_file_number="+Integer.parseInt(file.getName().substring(4,8));
                Cursor cursor=context.getContentResolver().query(external,new String[]{"_data"},selection,null,null);
                if(cursor==null)throw new IOException("Sony photo index unavailable");
                try{if(!cursor.moveToFirst())throw new IOException("Photo not yet in Sony index; press Retry");uri=cursor.getString(0);if(cursor.moveToNext())throw new IOException("Ambiguous Sony photo index entry");}
                finally{cursor.close();}
            }
            Method get=Class.forName("com.sony.scalar.graphics.AvindexGraphics").getMethod("getScreenNail",String.class);
            jpeg=(byte[])get.invoke(null,uri);
            if(jpeg==null||jpeg.length==0)throw new IOException("Sony screen-nail API returned no preview");
            orientation=JpegPreview.orientation(file);source="Sony screen nail";
        }else{
            JpegPreview.Found found;
            try{found=JpegPreview.read(file);jpeg=found.jpeg;orientation=found.orientation;}
            catch(IOException e){events.event("gallery_embedded_error",file.getName()+" "+e);orientation=JpegPreview.orientation(file);}
            source=jpeg==null?"Sampled full JPEG":"Embedded MPF preview";
        }
        return decode(file,jpeg,source,orientation,edge,pixels);
    }
    private Image decode(File file,byte[] jpeg,String source,int orientation,int edge,int pixels)throws IOException{
        BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
        if(jpeg==null)BitmapFactory.decodeFile(file.getPath(),options);else BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,options);
        if(options.outWidth<=0||options.outHeight<=0)throw new IOException("Invalid preview dimensions");
        int sourceWidth=options.outWidth,sourceHeight=options.outHeight,sample=1;
        while((Math.max(sourceWidth,sourceHeight)+sample-1)/sample>edge||(long)((sourceWidth+sample-1)/sample)*((sourceHeight+sample-1)/sample)>pixels)sample*=2;
        options.inSampleSize=sample;options.inJustDecodeBounds=false;options.inPreferredConfig=Bitmap.Config.ARGB_8888;
        Bitmap bitmap=jpeg==null?BitmapFactory.decodeFile(file.getPath(),options):BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,options);
        if(bitmap==null)throw new IOException("Cannot decode photograph");
        try{
            bitmap=orient(bitmap,orientation);
            events.event("gallery_source",file.getName()+" source="+source+" stored="+sourceWidth+"x"+sourceHeight+" decoded="+bitmap.getWidth()+"x"+bitmap.getHeight()+" sample="+sample+" orientation="+orientation);
            Image result=new Image(bitmap,source);bitmap=null;return result;
        }finally{if(bitmap!=null)bitmap.recycle();}
    }
    Detail detail(File file,float[] visible,int screenWidth,int screenHeight)throws IOException{
        int orientation=JpegPreview.orientation(file);
        BitmapRegionDecoder decoder=BitmapRegionDecoder.newInstance(file.getPath(),false);Bitmap bitmap=null;
        if(decoder==null)throw new IOException("JPEG region decoder unavailable");
        try{
            int width=decoder.getWidth(),height=decoder.getHeight();
            GalleryRegion region=new GalleryRegion(width,height,orientation,visible,screenWidth,screenHeight);
            BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=region.sample;options.inPreferredConfig=Bitmap.Config.ARGB_8888;
            bitmap=decoder.decodeRegion(new Rect(region.left,region.top,region.right,region.bottom),options);
            if(bitmap==null)throw new IOException("Cannot decode JPEG detail");
            bitmap=orient(bitmap,orientation);
            events.event("gallery_region","file="+file.getName()+" full="+width+"x"+height+" rect="+region.left+","+region.top+","+region.right+","+region.bottom+" sample="+region.sample+" orientation="+orientation);
            Detail result=new Detail(bitmap,region,width,height);bitmap=null;return result;
        }finally{if(bitmap!=null)bitmap.recycle();decoder.recycle();}
    }
    private static Bitmap orient(Bitmap bitmap,int orientation){
        Matrix matrix=new Matrix();
        switch(orientation){
            case 2:matrix.setScale(-1,1);break;case 3:matrix.setRotate(180);break;case 4:matrix.setScale(1,-1);break;
            case 5:matrix.setRotate(90);matrix.postScale(-1,1);break;case 6:matrix.setRotate(90);break;
            case 7:matrix.setRotate(-90);matrix.postScale(-1,1);break;case 8:matrix.setRotate(-90);break;
        }
        if(orientation<=1)return bitmap;
        Bitmap rotated=Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),matrix,true);
        if(rotated!=bitmap)bitmap.recycle();return rotated;
    }
}
