package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;

/** Fit preview plus one detail region and one coalesced read, all decoding off UI. */
final class GalleryView extends LinearLayout {
    interface Host extends GalleryLoader.Events {void close(boolean shutter);void image();}
    private final Host host;
    private final Handler ui=new Handler();
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final GalleryLoader loader;
    private final TextView title,message;
    private final Picture picture;
    private final Button zoomButton;
    private final GalleryTransform transform=new GalleryTransform();
    private List<GalleryIndex.Entry> files=Collections.emptyList();
    private Bitmap image;
    private GalleryLoader.Detail detail;
    private int selected,request;
    private boolean reading,closed,zooming,started,detailPending;
    private float pixelAspect=1;
    private String source="",indexSource="";
    private String detailStatus="";
    GalleryView(Context context,boolean sony,int percent,final Host host){
        super(context);this.host=host;loader=new GalleryLoader(context,sony,host);setOrientation(VERTICAL);setBackgroundColor(Color.BLACK);
        title=text(18);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);addView(title,new LayoutParams(-1,34));
        picture=new Picture(context);addView(picture,new LayoutParams(-1,0,1));
        message=text(14);message.setMaxLines(2);addView(message,new LayoutParams(-1,42));
        LinearLayout buttons=new LinearLayout(context);addView(buttons,new LayoutParams(-1,44));
        button(buttons,"Previous",new OnClickListener(){public void onClick(View v){browse(-1);}});
        zoomButton=button(buttons,"Zoom",new OnClickListener(){public void onClick(View v){toggleZoom();}});
        button(buttons,"Next",new OnClickListener(){public void onClick(View v){browse(1);}});
        button(buttons,"Retry",new OnClickListener(){public void onClick(View v){if(zooming&&image!=null)changed();else request();}});
        button(buttons,"Back",new OnClickListener(){public void onClick(View v){host.close(false);}});
        UiText.scale(this,percent);title.setText("Gallery / "+(sony?"Sony API / camera closed":"Embedded preview / camera open"));message.setText("Reading Sony image database...");
    }
    private TextView text(int size){TextView text=new TextView(getContext());UiText.style(text,size);text.setTextColor(Color.WHITE);text.setPadding(6,0,6,0);text.setGravity(Gravity.CENTER_VERTICAL);text.setIncludeFontPadding(false);return text;}
    private Button button(LinearLayout row,String label,OnClickListener click){Button b=new Button(getContext());UiText.style(b,16);b.setText(label);b.setFocusable(false);b.setOnClickListener(click);row.addView(b,new LayoutParams(0,-1,1));return b;}
    void start(){
        if(started||closed)return;started=true;
        io.execute(new Runnable(){public void run(){
            GalleryIndex.Listing found=null;String failure=null;long start=SystemClock.elapsedRealtime();
            try{found=GalleryIndex.list(getContext(),Environment.getExternalStorageDirectory(),host);}catch(Exception e){failure=e.toString();}
            final GalleryIndex.Listing listing=found;final String error=failure;
            host.event("gallery_index","source="+(found==null?"failed":found.source)+" count="+(found==null?0:found.entries.size())+" ms="+(SystemClock.elapsedRealtime()-start)+" error="+error);
            ui.post(new Runnable(){public void run(){if(closed)return;if(listing!=null){files=listing.entries;indexSource=listing.source;}
                host.event("gallery_list","count="+files.size()+" error="+error);
                if(error!=null)message.setText(error);else if(files.isEmpty())message.setText("No JPEG photos in "+indexSource+" / reopen to refresh");else request();
            }});
        }});
    }
    void geometry(float value){pixelAspect=value;changed();}
    void action(int action,int count,boolean rotary){
        if(closed)return;count=Math.max(1,Math.min(12,count));
        if(action==MenuKeys.BACK||action==MenuKeys.CLOSE){host.close(action==MenuKeys.CLOSE);return;}
        if(action==MenuKeys.OK){toggleZoom();return;}
        if(zooming){
            if(rotary)transform.zoom(action==MenuKeys.UP?-count:count);
            else if(action==MenuKeys.LEFT)transform.pan(-count,0);else if(action==MenuKeys.RIGHT)transform.pan(count,0);
            else if(action==MenuKeys.UP)transform.pan(0,-count);else if(action==MenuKeys.DOWN)transform.pan(0,count);
            changed();
        }else if(action==MenuKeys.LEFT||action==MenuKeys.UP)browse(-count);else if(action==MenuKeys.RIGHT||action==MenuKeys.DOWN)browse(count);
    }
    private void toggleZoom(){
        if(image==null||closed)return;zooming=!zooming;transform.reset();if(zooming)transform.zoom(3);changed();
    }
    private void browse(int delta){
        if(closed||files.isEmpty())return;int next=Math.max(0,Math.min(files.size()-1,selected+delta));
        if(next!=selected){selected=next;request();}
    }
    private void clearDetail(){if(detail!=null){detail.bitmap.recycle();detail=null;}}
    private void clear(){clearDetail();detailPending=false;picture.invalidate();if(image!=null){image.recycle();image=null;}}
    private void changed(){
        if(closed)return;picture.invalidate();if(image==null)return;
        request++;clearDetail();detailPending=zooming&&transform.zoom>1&&picture.getWidth()>0&&picture.getHeight()>0;
        detailStatus=detailPending?"JPEG detail loading...":"";help();schedule();
    }
    private void request(){
        if(closed||files.isEmpty())return;request++;clear();detailStatus="";zooming=false;transform.reset();zoomButton.setText("Zoom");
        title.setText((selected+1)+" / "+files.size()+"  "+files.get(selected).label());
        message.setText("Loading preview... / MENU or half-press: capture");schedule();
    }
    private void schedule(){
        if(closed||reading||files.isEmpty())return;
        if(image!=null){if(detailPending)scheduleDetail();return;}reading=true;
        final GalleryIndex.Entry entry=files.get(selected);final int token=request;
        io.execute(new Runnable(){public void run(){
            GalleryLoader.Image result=null;String failure=null;long start=SystemClock.elapsedRealtime();
            try{File file=GalleryIndex.file(entry,Environment.getExternalStorageDirectory());result=loader.load(file,entry.uri);}catch(Exception e){failure=CameraSession.cause(e).toString();}catch(OutOfMemoryError e){failure="Not enough memory for this preview";}
            final GalleryLoader.Image loaded=result;final String error=failure;
            host.event("gallery_load","file="+entry.label()+" ms="+(SystemClock.elapsedRealtime()-start)+" error="+error);
            ui.post(new Runnable(){public void run(){
                reading=false;
                if(closed||token!=request){if(loaded!=null)loaded.bitmap.recycle();if(!closed)schedule();return;}
                title.setText((selected+1)+" / "+files.size()+"  "+entry.label());
                if(error!=null){message.setText(error+" / Retry or browse another photo");return;}
                image=loaded.bitmap;source=loaded.source;host.image();help();picture.invalidate();
            }});
        }});
    }
    private void scheduleDetail(){
        float[] bounds=new float[4];
        transform.into(image.getWidth(),image.getHeight(),picture.getWidth(),picture.getHeight(),pixelAspect,bounds);
        float w=bounds[2]-bounds[0],h=bounds[3]-bounds[1];
        final float[] visible={Math.max(0,-bounds[0]/w),Math.max(0,-bounds[1]/h),Math.min(1,(picture.getWidth()-bounds[0])/w),Math.min(1,(picture.getHeight()-bounds[1])/h)};
        final int width=Math.max(1,(int)Math.ceil((visible[2]-visible[0])*w)),height=Math.max(1,(int)Math.ceil((visible[3]-visible[1])*h));
        final File file=files.get(selected).file;final int token=request;reading=true;detailPending=false;
        io.execute(new Runnable(){public void run(){
            GalleryLoader.Detail result=null;String failure=null;long start=SystemClock.elapsedRealtime();
            try{result=loader.detail(file,visible,width,height);}catch(Exception e){failure=CameraSession.cause(e).toString();}
            catch(OutOfMemoryError e){failure="Not enough memory";}catch(LinkageError e){failure="JPEG region decoder unavailable";}
            final GalleryLoader.Detail loaded=result;final String error=failure;
            host.event("gallery_detail","file="+file.getName()+" ms="+(SystemClock.elapsedRealtime()-start)+" error="+error);
            ui.post(new Runnable(){public void run(){
                reading=false;
                if(closed||token!=request){if(loaded!=null)loaded.bitmap.recycle();if(!closed)schedule();return;}
                if(error!=null)detailStatus="Preview only / detail failed: "+error;
                else{detail=loaded;detailStatus="JPEG "+loaded.width+"x"+loaded.height+" / detail 1:"+loaded.region.sample;host.image();}
                help();picture.invalidate();
            }});
        }});
    }
    private void help(){
        zoomButton.setText(zooming?"Fit":"Zoom");
        message.setText((detailStatus.length()>0?detailStatus:source+" / "+(image==null?"":image.getWidth()+"x"+image.getHeight()))+" / "+String.format(Locale.US,"%.2fx",transform.zoom)+" fit\n"+
            (zooming?"Wheel: zoom / arrows: pan / OK: fit / half-press: capture":"Wheel/arrows: browse / OK: zoom / half-press: capture"));
    }
    /** Drains the active native read before a Sony-mode return can reopen CameraEx. */
    void dispose(final Runnable done){
        if(closed)return;closed=true;request++;clear();message.setText("Closing gallery / waiting for preview read...");
        io.execute(new Runnable(){public void run(){ui.post(new Runnable(){public void run(){if(done!=null)done.run();}});}});io.shutdown();
    }
    private final class Picture extends View {
        private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.DITHER_FLAG);
        private final float[] bounds=new float[4];private final RectF destination=new RectF();
        private float touchX,touchY;
        Picture(Context context){super(context);}
        @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);changed();}
        @Override protected void onDraw(Canvas canvas){
            canvas.drawColor(Color.BLACK);if(image==null)return;
            transform.into(image.getWidth(),image.getHeight(),getWidth(),getHeight(),pixelAspect,bounds);
            destination.set(bounds[0],bounds[1],bounds[2],bounds[3]);canvas.drawBitmap(image,null,destination,paint);
            if(detail!=null){
                float[] region=detail.region.bounds;float w=bounds[2]-bounds[0],h=bounds[3]-bounds[1];
                destination.set(bounds[0]+region[0]*w,bounds[1]+region[1]*h,bounds[0]+region[2]*w,bounds[1]+region[3]*h);
                canvas.drawBitmap(detail.bitmap,null,destination,paint);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent event){
            if(event.getAction()==MotionEvent.ACTION_DOWN){touchX=event.getX();touchY=event.getY();return true;}
            if(event.getAction()==MotionEvent.ACTION_UP){
                float dx=event.getX()-touchX,dy=event.getY()-touchY;
                if(Math.abs(dx)<12&&Math.abs(dy)<12)toggleZoom();
                else if(zooming){transform.pan(dx>12?-1:dx< -12?1:0,dy>12?-1:dy< -12?1:0);changed();}
                else if(Math.abs(dx)>24)browse(dx>0?-1:1);
                return true;
            }
            return true;
        }
    }
}
