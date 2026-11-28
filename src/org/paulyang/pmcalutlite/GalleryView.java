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
    private final TextView title;
    private final Picture picture;
    interface Preferences {void overview(boolean enabled);}
    private Preferences preferences;
    interface Deletion {void transfer(GalleryDelete target);}
    private Deletion deletion;
    private GalleryDelete deleteOnStart;
    void deletion(Deletion handler){deletion=handler;}
    void deleteOnStart(GalleryDelete target){deleteOnStart=target;}
    private GalleryGrid tiles=new GalleryGrid(4);
    private boolean overview=true,confirming,deleting,deleteYes;
    private GalleryDelete deleteTarget;
    private String notice="";
    private final GalleryTransform transform=new GalleryTransform();
    private List<GalleryIndex.Entry> files=Collections.emptyList();
    private final LinkedHashMap<Integer,Bitmap> thumbnails=new LinkedHashMap<Integer,Bitmap>(32,0.75f,true);
    private Bitmap image;
    private GalleryLoader.Detail detail;
    private int selected,request,shortcutHeld,gridLoggedPage=-1;
    private long gridAt;
    private boolean reading,closed,zooming,started,detailPending,grid;
    private float pixelAspect=1;
    private String indexSource="";
    private String detailStatus="";
    GalleryView(Context context,boolean sony,int percent,final Host host){
        super(context);this.host=host;loader=new GalleryLoader(context,sony,host);setOrientation(VERTICAL);setBackgroundColor(Color.BLACK);
        title=text(18);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);addView(title,new LayoutParams(-1,34));
        picture=new Picture(context,percent);addView(picture,new LayoutParams(-1,0,1));
        UiText.scale(this,percent);title.setText("Reading Sony image database...");
    }
    private TextView text(int size){TextView text=new TextView(getContext());UiText.style(text,size);text.setTextColor(Color.WHITE);text.setPadding(6,0,6,0);text.setGravity(Gravity.CENTER_VERTICAL);text.setIncludeFontPadding(false);return text;}
    void preferences(int size,boolean enabled,Preferences listener){tiles=new GalleryGrid(size);overview=enabled;preferences=listener;}
    void start(){
        if(started||closed)return;started=true;
        io.execute(new Runnable(){public void run(){
            GalleryIndex.Listing found=null;String failure=null;long start=SystemClock.elapsedRealtime();
            try{found=GalleryIndex.list(getContext(),Environment.getExternalStorageDirectory(),host);}catch(Exception e){failure=e.toString();}
            final GalleryIndex.Listing listing=found;final String error=failure;
            host.event("gallery_index","source="+(found==null?"failed":found.source)+" count="+(found==null?0:found.entries.size())+" ms="+(SystemClock.elapsedRealtime()-start)+" error="+error);
            ui.post(new Runnable(){public void run(){if(closed)return;if(listing!=null){files=listing.entries;indexSource=listing.source;}
                host.event("gallery_list","count="+files.size()+" error="+error);
                if(deleteOnStart!=null){
                    GalleryDelete target=deleteOnStart;deleteOnStart=null;
                    for(int i=0;i<files.size();i++)if(target.matches(files.get(i))){selected=i;deleteTarget=target;delete();return;}
                    confirming=true;notice="Photo no longer listed; deletion cancelled";picture.invalidate();return;
                }
                if(error!=null)title.setText(error);else if(files.isEmpty())title.setText("No JPEG photos in "+indexSource+" / reopen to refresh");else request();
            }});
        }});
    }
    void geometry(float value){pixelAspect=value;changed();}
    boolean key(int physical,int action,int repeat,boolean legacy){
        int bit=physical==659?1:physical==638?2:physical==532?4:physical==533?8:physical==514||physical==82?16:physical==108?32:physical==622?64:physical==595||physical==513?128:0;
        if((shortcutHeld&bit)!=0){if(action==1)shortcutHeld&=~bit;return true;}
        if(physical==622||physical==595||(legacy&&physical==513)){
            if(action==0&&repeat==0){shortcutHeld|=bit;if(!confirming&&!deleting){
                if(physical==622){overview=!overview;if(preferences!=null)preferences.overview(overview);picture.invalidate();}
                else askDelete();
            }}return true;
        }
        if(confirming||deleting)return false;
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
        if(closed||files.isEmpty()||confirming||deleting)return;
        grid=!grid;
        if(grid){request++;clear();zooming=false;transform.reset();gridLoggedPage=-1;gridAt=SystemClock.elapsedRealtime();gridHelp();schedule();}
        else request();
        host.event("gallery_grid","open="+grid+" selected="+selected);
    }
    void action(int action,int count,boolean rotary){
        if(closed)return;count=Math.max(1,Math.min(12,count));
        if(deleting)return;
        if(confirming){
            if(action==MenuKeys.CLOSE){cancelDelete();host.close(true);return;}
            if(action==MenuKeys.BACK){cancelDelete();return;}
            if(action==MenuKeys.OK){if(deleteTarget!=null&&deleteYes)delete();else cancelDelete();return;}
            if(deleteTarget!=null&&(action==MenuKeys.LEFT||action==MenuKeys.RIGHT||action==MenuKeys.UP||action==MenuKeys.DOWN))deleteYes=!deleteYes;
            picture.invalidate();return;
        }
        if(action==MenuKeys.BACK||action==MenuKeys.CLOSE){host.close(action==MenuKeys.CLOSE);return;}
        if(action==MenuKeys.OK){if(grid)toggleGrid();else toggleZoom();return;}
        if(grid){int next=tiles.move(selected,files.size(),action,count,rotary);browse(next-selected);return;}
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
            int page=tiles.first(selected);selected=next;
            if(grid){if(page!=tiles.first(selected)){request++;gridLoggedPage=-1;gridAt=SystemClock.elapsedRealtime();}gridHelp();schedule();}
            else request();
        }
    }
    private void clearDetail(){if(detail!=null){detail.bitmap.recycle();detail=null;}}
    private void clear(){clearDetail();detailPending=false;picture.invalidate();if(image!=null){image.recycle();image=null;}}
    private void changed(){
        if(closed)return;picture.invalidate();if(confirming||deleting)return;if(grid){gridHelp();return;}if(image==null)return;
        request++;clearDetail();detailPending=zooming&&transform.zoom>1&&picture.getWidth()>0&&picture.getHeight()>0;
        detailStatus=detailPending?"JPEG detail loading...":"";help();schedule();
    }
    private void request(){
        if(closed||files.isEmpty())return;request++;clear();detailStatus="";zooming=false;transform.reset();
        title.setText(files.get(selected).label()+" / Loading preview...");schedule();
    }
    private void schedule(){
        if(closed||reading||files.isEmpty()||confirming||deleting)return;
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
                if(error!=null){title.setText(entry.label()+" / "+error);return;}
                 image=loaded.bitmap;host.image();help();picture.invalidate();
            }});
        }});
    }
    private void gridHelp(){
        title.setText(files.isEmpty()?"No JPEG photos":files.get(selected).label());
        picture.invalidate();
    }
    private void scheduleThumbnail(){
        int first=tiles.first(selected),end=Math.min(files.size(),first+tiles.PAGE),wanted=-1;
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
                while(thumbnails.size()>tiles.CACHE){
                    int first=tiles.first(selected);Iterator<Map.Entry<Integer,Bitmap>> it=thumbnails.entrySet().iterator();
                    while(it.hasNext()){
                        Map.Entry<Integer,Bitmap> item=it.next();if(item.getKey()>=first&&item.getKey()<first+tiles.PAGE)continue;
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
        if(files.isEmpty()){title.setText("No JPEG photos");return;}
        GalleryIndex.Entry entry=files.get(selected);
        title.setText((entry.file==null?entry.label():entry.file.getName())+" / "+String.format(Locale.US,"%.2fx",transform.zoom)+" / "+
            (detailStatus.length()>0?detailStatus:image==null?"":image.getWidth()+"x"+image.getHeight()));
    }
    private void askDelete(){
        if(closed||files.isEmpty())return;confirming=true;deleteYes=false;deleteTarget=null;request++;notice="Checking photo...";picture.invalidate();
        final GalleryIndex.Entry entry=files.get(selected);final int token=request;
        io.execute(new Runnable(){public void run(){
            GalleryDelete target=null;String failure=null;
            try{target=GalleryDelete.prepare(getContext(),entry,Environment.getExternalStorageDirectory());}catch(Exception e){failure=CameraSession.cause(e).toString();}catch(LinkageError e){failure=e.toString();}
            final GalleryDelete result=target;final String error=failure;
            ui.post(new Runnable(){public void run(){if(closed||token!=request||!confirming)return;deleteTarget=result;
                notice=error==null?"Delete "+result.jpeg.getName()+"?":error;picture.invalidate();}});
        }});
    }
    private void cancelDelete(){confirming=false;deleteTarget=null;request++;picture.invalidate();if(zooming)changed();else schedule();}
    private void delete(){
        final GalleryDelete target=deleteTarget;confirming=false;deleting=true;request++;clear();detailStatus="";zooming=false;transform.reset();notice="Deleting photo...";picture.invalidate();
        if(deletion!=null){notice="Releasing camera before deletion...";deletion.transfer(target);return;}
        io.execute(new Runnable(){public void run(){
            String failure=null;try{target.delete(getContext(),Environment.getExternalStorageDirectory());}catch(Exception e){failure=CameraSession.cause(e).toString();}catch(LinkageError e){failure=e.toString();}
            final String error=failure;host.event("gallery_delete",target.jpeg.getName()+" error="+error);
            ui.post(new Runnable(){public void run(){if(closed)return;deleting=false;deleteTarget=null;
                if(error!=null){confirming=true;deleteYes=false;notice=error;picture.invalidate();return;}
                files=new ArrayList<GalleryIndex.Entry>(files);files.remove(selected);selected=Math.max(0,Math.min(selected,files.size()-1));
                for(Bitmap bitmap:thumbnails.values())if(bitmap!=null)bitmap.recycle();thumbnails.clear();gridLoggedPage=-1;gridAt=SystemClock.elapsedRealtime();
                if(files.isEmpty()){title.setText("No JPEG photos");picture.invalidate();}
                else if(grid){gridHelp();schedule();}else request();
            }});
        }});
    }
    /** Drains the active native read before a Sony-mode return can reopen CameraEx. */
    void dispose(final Runnable done){
        if(closed)return;closed=true;request++;clear();title.setText("Closing gallery / waiting for photo operation...");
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
            canvas.drawColor(Color.BLACK);
            if(confirming||deleting){
                canvas.drawText(notice,12,48,labels);
                if(confirming){canvas.drawText(deleteTarget==null?"OK / MENU: cancel":"Also deletes associated RAW, if present.",12,84,labels);
                    canvas.drawText(deleteYes?"Cancel":"[Cancel]",12,124,labels);
                    if(deleteTarget!=null)canvas.drawText(deleteYes?"[Delete]":"Delete",getWidth()/2,124,labels);}
                return;
            }
            if(grid){drawGrid(canvas);return;}if(image==null)return;
            transform.into(image.getWidth(),image.getHeight(),getWidth(),getHeight(),pixelAspect,bounds);
            destination.set(bounds[0],bounds[1],bounds[2],bounds[3]);canvas.drawBitmap(image,null,destination,paint);
            if(detail!=null){
                float[] region=detail.region.bounds;float w=bounds[2]-bounds[0],h=bounds[3]-bounds[1];
                destination.set(bounds[0]+region[0]*w,bounds[1]+region[1]*h,bounds[0]+region[2]*w,bounds[1]+region[3]*h);
                canvas.drawBitmap(detail.bitmap,null,destination,paint);
            }
            if(zooming&&overview){
                float w=bounds[2]-bounds[0],h=bounds[3]-bounds[1];
                float mw=Math.min(120,getWidth()/4f),mh=mw*h/w;if(mh>getHeight()/3f){mw*=getHeight()/3f/mh;mh=getHeight()/3f;}
                float left=getWidth()-mw-8,top=getHeight()-mh-8;
                paint.setColor(0xcc000000);canvas.drawRect(left,top,left+mw,top+mh,paint);
                paint.setColor(Color.WHITE);
                frame.setColor(Color.WHITE);frame.setStrokeWidth(1);canvas.drawRect(left,top,left+mw,top+mh,frame);
                frame.setColor(Color.YELLOW);frame.setStrokeWidth(2);
                canvas.drawRect(left+Math.max(0,-bounds[0]/w)*mw,top+Math.max(0,-bounds[1]/h)*mh,
                    left+Math.min(1,(getWidth()-bounds[0])/w)*mw,top+Math.min(1,(getHeight()-bounds[1])/h)*mh,frame);
            }
        }
        private void drawGrid(Canvas canvas){
            float cw=(float)getWidth()/tiles.COLUMNS,ch=(float)getHeight()/tiles.ROWS;
            int first=tiles.first(selected),end=Math.min(files.size(),first+tiles.PAGE);
            for(int index=first;index<end;index++){
                int cell=index-first;float left=cell%tiles.COLUMNS*cw,top=cell/tiles.COLUMNS*ch;
                frame.setColor(index==selected?Color.YELLOW:Color.GRAY);frame.setStrokeWidth(index==selected?3:1);
                canvas.drawRect(left+2,top+2,left+cw-2,top+ch-2,frame);
                Bitmap thumb=thumbnails.get(index);
                if(thumb!=null){
                    ReviewFit.into(thumb.getWidth(),thumb.getHeight(),Math.max(1,(int)cw-12),Math.max(1,(int)ch-12),pixelAspect,bounds);
                    destination.set(left+6+bounds[0],top+6+bounds[1],left+6+bounds[2],top+6+bounds[3]);canvas.drawBitmap(thumb,null,destination,paint);
                }else canvas.drawText(thumbnails.containsKey(index)?"Unavailable":"...",left+8,top+ch/2,labels);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent event){
            if(event.getAction()==MotionEvent.ACTION_DOWN){touchX=event.getX();touchY=event.getY();return true;}
            if(event.getAction()==MotionEvent.ACTION_UP){
                if(deleting)return true;
                if(confirming){if(event.getY()>=96&&event.getY()<=144){deleteYes=deleteTarget!=null&&event.getX()>=getWidth()/2;action(MenuKeys.OK,1,false);}return true;}
                float dx=event.getX()-touchX,dy=event.getY()-touchY;
                if(grid){
                    if(Math.abs(dx)<12&&Math.abs(dy)<12){int index=tiles.hit(selected,files.size(),getWidth(),getHeight(),event.getX(),event.getY());if(index>=0){selected=index;toggleGrid();}}
                    else if(Math.abs(dx)>24)browse(dx>0?-tiles.PAGE:tiles.PAGE);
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
