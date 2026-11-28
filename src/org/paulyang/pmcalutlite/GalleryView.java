package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;

/** Single-photo/detail or a bounded thumbnail grid, sharing one coalesced worker. */
final class GalleryView extends LinearLayout {
    interface Host extends GalleryLoader.Events {void close(boolean shutter);void image();}
    private final Host host;
    private final Handler ui=new Handler();
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final GalleryLoader loader;
    private final TextView title,message;
    private final Picture picture;
    private final Button zoomButton,gridButton;
    private final GalleryTransform transform=new GalleryTransform();
    private List<GalleryIndex.Entry> files=Collections.emptyList();
    private final LinkedHashMap<Integer,Bitmap> thumbnails=new LinkedHashMap<Integer,Bitmap>(GalleryGrid.CACHE,0.75f,true);
    private Bitmap image;
    private GalleryLoader.Detail detail;
    private int selected,request,shortcutHeld,gridLoggedPage=-1;
    private long gridAt;
    private boolean reading,closed,zooming,started,detailPending,grid;
    private float pixelAspect=1;
    private String source="",indexSource="";
    private String detailStatus="";
    GalleryView(Context context,boolean sony,int percent,final Host host){
        super(context);this.host=host;loader=new GalleryLoader(context,sony,host);setOrientation(VERTICAL);setBackgroundColor(Color.BLACK);
        title=text(18);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);addView(title,new LayoutParams(-1,34));
        picture=new Picture(context,percent);addView(picture,new LayoutParams(-1,0,1));
        message=text(14);message.setMaxLines(2);addView(message,new LayoutParams(-1,42));
        LinearLayout buttons=new LinearLayout(context);addView(buttons,new LayoutParams(-1,44));
        button(buttons,"Previous",new OnClickListener(){public void onClick(View v){browse(grid?-GalleryGrid.PAGE:1);}});
        zoomButton=button(buttons,"Zoom",new OnClickListener(){public void onClick(View v){if(grid)toggleGrid();else toggleZoom();}});
        gridButton=button(buttons,"Grid",new OnClickListener(){public void onClick(View v){toggleGrid();}});
        button(buttons,"Next",new OnClickListener(){public void onClick(View v){browse(grid?GalleryGrid.PAGE:-1);}});
        button(buttons,"Retry",new OnClickListener(){public void onClick(View v){
            if(grid){Bitmap old=thumbnails.remove(selected);if(old!=null)old.recycle();gridLoggedPage=-1;gridAt=SystemClock.elapsedRealtime();picture.invalidate();schedule();}
            else if(zooming&&image!=null)changed();else request();
        }});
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
    boolean key(int physical,int action,int repeat,boolean legacy){
        int bit=physical==659?1:physical==638?2:physical==532?4:physical==533?8:physical==514||physical==82?16:physical==108?32:0;
        if((shortcutHeld&bit)!=0){if(action==1)shortcutHeld&=~bit;return true;}
        boolean c3=!legacy&&physical==659,menu=physical==514||physical==82;
        if(!(menu&&zooming)&&!c3&&!GalleryGrid.shortcut(physical,legacy,grid,zooming))return false;
        if(action==0&&repeat==0){
            shortcutHeld|=bit;
            if(menu)toggleZoom();
            else if(zooming){transform.zoom(-1);if(transform.zoom==1)toggleZoom();else changed();}
            else if(c3){if(grid)toggleGrid();else toggleZoom();}
            else toggleGrid();
        }
        return true;
    }
    private void toggleGrid(){
        if(closed||files.isEmpty())return;
        grid=!grid;gridButton.setText(grid?"Photo":"Grid");
        if(grid){request++;clear();zooming=false;transform.reset();gridLoggedPage=-1;gridAt=SystemClock.elapsedRealtime();gridHelp();schedule();}
        else request();
        host.event("gallery_grid","open="+grid+" selected="+selected);
    }
    void action(int action,int count,boolean rotary){
        if(closed)return;count=Math.max(1,Math.min(12,count));
        if(action==MenuKeys.BACK||action==MenuKeys.CLOSE){host.close(action==MenuKeys.CLOSE);return;}
        if(action==MenuKeys.OK){if(grid)toggleGrid();else toggleZoom();return;}
        if(grid){int next=GalleryGrid.move(selected,files.size(),action,count,rotary);browse(next-selected);return;}
        if(zooming){
            if(rotary)transform.zoom(action==MenuKeys.UP?-count:count);
            else if(action==MenuKeys.LEFT)transform.pan(-count,0);else if(action==MenuKeys.RIGHT)transform.pan(count,0);
            else if(action==MenuKeys.UP)transform.pan(0,-count);else if(action==MenuKeys.DOWN)transform.pan(0,count);
            changed();
        }else if(action==MenuKeys.LEFT||action==MenuKeys.UP)browse(count);else if(action==MenuKeys.RIGHT||action==MenuKeys.DOWN)browse(-count);
    }
    private void toggleZoom(){
        if(image==null||closed)return;zooming=!zooming;transform.reset();if(zooming)transform.zoom(3);changed();
    }
    private void browse(int delta){
        if(closed||files.isEmpty())return;int next=Math.max(0,Math.min(files.size()-1,selected+delta));
        if(next!=selected){
            int page=GalleryGrid.first(selected);selected=next;
            if(grid){if(page!=GalleryGrid.first(selected)){request++;gridLoggedPage=-1;gridAt=SystemClock.elapsedRealtime();}gridHelp();schedule();}
            else request();
        }
    }
    private void clearDetail(){if(detail!=null){detail.bitmap.recycle();detail=null;}}
    private void clear(){clearDetail();detailPending=false;picture.invalidate();if(image!=null){image.recycle();image=null;}}
    private void changed(){
        if(closed)return;picture.invalidate();if(grid){gridHelp();return;}if(image==null)return;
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
        if(grid){scheduleThumbnail();return;}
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
    private void gridHelp(){
        title.setText("Grid "+(selected+1)+" / "+files.size()+"  "+files.get(selected).label());zoomButton.setText("Open");
        message.setText("Page "+(selected/GalleryGrid.PAGE+1)+" / "+((files.size()+GalleryGrid.PAGE-1)/GalleryGrid.PAGE)+" / wheel/arrows: select / OK: photo\nPrevious/Next: page / half-press: capture");
        picture.invalidate();
    }
    private void scheduleThumbnail(){
        int first=GalleryGrid.first(selected),end=Math.min(files.size(),first+GalleryGrid.PAGE),wanted=-1;
        if(!thumbnails.containsKey(selected))wanted=selected;
        else for(int i=first;i<end;i++)if(!thumbnails.containsKey(i)){wanted=i;break;}
        if(wanted<0){
            if(gridLoggedPage!=first){gridLoggedPage=first;host.event("gallery_grid_ready","first="+first+" cells="+(end-first)+" ms="+(SystemClock.elapsedRealtime()-gridAt));}
            return;
        }
        final int index=wanted,token=request;final GalleryIndex.Entry entry=files.get(index);reading=true;
        io.execute(new Runnable(){public void run(){
            GalleryLoader.Image result=null;String failure=null;long start=SystemClock.elapsedRealtime();
            try{File file=GalleryIndex.file(entry,Environment.getExternalStorageDirectory());result=loader.thumbnail(file,entry.uri);}
            catch(Exception e){failure=CameraSession.cause(e).toString();}catch(OutOfMemoryError e){failure="Not enough memory for thumbnail";}
            final GalleryLoader.Image loaded=result;final String error=failure;
            host.event("gallery_thumbnail","index="+index+" file="+entry.label()+" ms="+(SystemClock.elapsedRealtime()-start)+" error="+error);
            ui.post(new Runnable(){public void run(){
                reading=false;
                if(closed||token!=request){if(loaded!=null)loaded.bitmap.recycle();if(!closed)schedule();return;}
                thumbnails.put(index,loaded==null?null:loaded.bitmap);
                while(thumbnails.size()>GalleryGrid.CACHE){
                    int first=GalleryGrid.first(selected);Iterator<Map.Entry<Integer,Bitmap>> it=thumbnails.entrySet().iterator();
                    while(it.hasNext()){
                        Map.Entry<Integer,Bitmap> item=it.next();if(item.getKey()>=first&&item.getKey()<first+GalleryGrid.PAGE)continue;
                        Bitmap old=item.getValue();it.remove();if(old!=null)old.recycle();break;
                    }
                }
                if(loaded!=null)host.image();gridHelp();schedule();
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
            (zooming?"Wheel: zoom / arrows: pan / MENU or OK: fit":"Left: older / Right: newer / OK: zoom / half-press: capture"));
    }
    /** Drains the active native read before a Sony-mode return can reopen CameraEx. */
    void dispose(final Runnable done){
        if(closed)return;closed=true;request++;clear();message.setText("Closing gallery / waiting for preview read...");
        for(Bitmap bitmap:thumbnails.values())if(bitmap!=null)bitmap.recycle();thumbnails.clear();
        io.execute(new Runnable(){public void run(){ui.post(new Runnable(){public void run(){if(done!=null)done.run();}});}});io.shutdown();
    }
    private final class Picture extends View {
        private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.DITHER_FLAG);
        private final float[] bounds=new float[4];private final RectF destination=new RectF();
        private final Paint frame=new Paint(Paint.ANTI_ALIAS_FLAG),labels=new Paint(Paint.ANTI_ALIAS_FLAG);
        private float touchX,touchY;
        Picture(Context context,int percent){super(context);frame.setStyle(Paint.Style.STROKE);labels.setColor(Color.WHITE);labels.setTypeface(Typeface.DEFAULT_BOLD);labels.setTextSize(14*percent/100f);}
        @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);changed();}
        @Override protected void onDraw(Canvas canvas){
            canvas.drawColor(Color.BLACK);if(grid){drawGrid(canvas);return;}if(image==null)return;
            transform.into(image.getWidth(),image.getHeight(),getWidth(),getHeight(),pixelAspect,bounds);
            destination.set(bounds[0],bounds[1],bounds[2],bounds[3]);canvas.drawBitmap(image,null,destination,paint);
            if(detail!=null){
                float[] region=detail.region.bounds;float w=bounds[2]-bounds[0],h=bounds[3]-bounds[1];
                destination.set(bounds[0]+region[0]*w,bounds[1]+region[1]*h,bounds[0]+region[2]*w,bounds[1]+region[3]*h);
                canvas.drawBitmap(detail.bitmap,null,destination,paint);
            }
        }
        private void drawGrid(Canvas canvas){
            float cw=(float)getWidth()/GalleryGrid.COLUMNS,ch=(float)getHeight()/GalleryGrid.ROWS;
            int first=GalleryGrid.first(selected),end=Math.min(files.size(),first+GalleryGrid.PAGE);
            for(int index=first;index<end;index++){
                int cell=index-first;float left=cell%GalleryGrid.COLUMNS*cw,top=cell/GalleryGrid.COLUMNS*ch;
                frame.setColor(index==selected?Color.YELLOW:Color.GRAY);frame.setStrokeWidth(index==selected?3:1);
                canvas.drawRect(left+2,top+2,left+cw-2,top+ch-2,frame);
                Bitmap thumb=thumbnails.get(index);
                if(thumb!=null){
                    ReviewFit.into(thumb.getWidth(),thumb.getHeight(),Math.max(1,(int)cw-12),Math.max(1,(int)(ch-labels.getTextSize()-14)),pixelAspect,bounds);
                    destination.set(left+6+bounds[0],top+6+bounds[1],left+6+bounds[2],top+6+bounds[3]);canvas.drawBitmap(thumb,null,destination,paint);
                }else canvas.drawText(thumbnails.containsKey(index)?"Unavailable / Retry":"Loading...",left+8,top+ch/2,labels);
                canvas.drawText(Integer.toString(index+1),left+8,top+ch-7,labels);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent event){
            if(event.getAction()==MotionEvent.ACTION_DOWN){touchX=event.getX();touchY=event.getY();return true;}
            if(event.getAction()==MotionEvent.ACTION_UP){
                float dx=event.getX()-touchX,dy=event.getY()-touchY;
                if(grid){
                    if(Math.abs(dx)<12&&Math.abs(dy)<12){int index=GalleryGrid.hit(selected,files.size(),getWidth(),getHeight(),event.getX(),event.getY());if(index>=0){selected=index;toggleGrid();}}
                    else if(Math.abs(dx)>24)browse(dx>0?-GalleryGrid.PAGE:GalleryGrid.PAGE);
                }
                else if(Math.abs(dx)<12&&Math.abs(dy)<12)toggleZoom();
                else if(zooming){transform.pan(dx>12?-1:dx< -12?1:0,dy>12?-1:dy< -12?1:0);changed();}
                else if(Math.abs(dx)>24)browse(dx>0?1:-1);
                return true;
            }
            return true;
        }
    }
}
