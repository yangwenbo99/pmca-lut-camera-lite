package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.util.List;

/** Bounded sample display and seven two-line rows; no SD or native work on UI thread. */
final class LutView extends LinearLayout {
    interface Host {void action(int command,LutFiles.Entry entry);void cancelPreview();void close();}
    private final Host host;
    private final LutMenu menu=new LutMenu();
    private final TextView title,message;
    private final TextView[] names=new TextView[LutMenu.ROWS],comments=new TextView[LutMenu.ROWS];
    private final LinearLayout list;
    private final View[] rows=new View[LutMenu.ROWS];
    private final Sample sample;
    private final Button generate,preview,previous,next;
    private boolean busy,legacy,showingOriginal,pendingPreview;
    private String active="",status="";
    private Bitmap[] images;
    LutView(Context context,Host host){
        super(context);this.host=host;setOrientation(VERTICAL);setBackgroundColor(Color.BLACK);
        title=text(20);addView(title,new LayoutParams(-1,36));
        FrameLayout body=new FrameLayout(context);addView(body,new LayoutParams(-1,0,1));
        list=new LinearLayout(context);list.setOrientation(VERTICAL);body.addView(list,new FrameLayout.LayoutParams(-1,-1));
        for(int i=0;i<LutMenu.ROWS;i++){
            final int row=i;LinearLayout item=new LinearLayout(context);item.setOrientation(VERTICAL);
            names[i]=text(18);comments[i]=text(15);comments[i].setTextColor(0xffbbbbbb);
            item.addView(names[i],new LayoutParams(-1,0,1));item.addView(comments[i],new LayoutParams(-1,0,1));
            item.setOnClickListener(new OnClickListener(){public void onClick(View v){int index=menu.first()+row;if(index<menu.count()){menu.selected=index;refresh();activate();}}});
            rows[i]=item;list.addView(item,new LayoutParams(-1,0,1));
        }
        sample=new Sample(context);sample.setVisibility(GONE);body.addView(sample,new FrameLayout.LayoutParams(-1,-1));
        message=text(15);message.setSingleLine(false);message.setMaxLines(2);addView(message,new LayoutParams(-1,44));
        LinearLayout buttons=new LinearLayout(context);addView(buttons,new LayoutParams(-1,44));
        previous=button(buttons,"Previous",new OnClickListener(){public void onClick(View v){browse(-1);}});
        generate=button(buttons,"Generate",new OnClickListener(){public void onClick(View v){request(LutMenu.GENERATE);}});
        preview=button(buttons,"Preview",new OnClickListener(){public void onClick(View v){request(LutMenu.PREVIEW);}});
        next=button(buttons,"Next",new OnClickListener(){public void onClick(View v){browse(1);}});
        button(buttons,"Back",new OnClickListener(){public void onClick(View v){back();}});
    }
    private TextView text(int size){
        TextView view=new TextView(getContext());view.setTextColor(Color.WHITE);view.setTextSize(TypedValue.COMPLEX_UNIT_PX,size);
        view.setPadding(8,0,8,0);view.setGravity(Gravity.CENTER_VERTICAL);view.setSingleLine(true);view.setEllipsize(android.text.TextUtils.TruncateAt.END);return view;
    }
    private Button button(LinearLayout parent,String label,OnClickListener action){
        Button b=new Button(getContext());b.setText(label);b.setTextSize(TypedValue.COMPLEX_UNIT_PX,16);b.setFocusable(false);b.setOnClickListener(action);parent.addView(b,new LayoutParams(0,-1,1));return b;
    }
    void open(boolean old,float pixel){legacy=old;sample.pixelAspect=pixel;clearPreview();setVisibility(VISIBLE);refresh();}
    void scanned(List<LutFiles.Entry> entries,String id){active=id;menu.scanned(entries);refresh();}
    void active(String id){active=id;refresh();}
    void status(String value,boolean running){busy=running;status=value;if(!running)pendingPreview=false;refresh();}
    void geometry(float pixel){sample.pixelAspect=pixel;sample.invalidate();}
    boolean hasPreview(){return images!=null;}
    void preview(Bitmap[] value,LutFiles.Entry entry){clearPreview();images=value;menu.previewed(entry);status="";showingOriginal=false;list.setVisibility(GONE);sample.setVisibility(VISIBLE);refresh();}
    void clearPreview(){
        if(images!=null){for(Bitmap image:images)image.recycle();images=null;}
        menu.previewed(null);pendingPreview=false;
        sample.setVisibility(GONE);list.setVisibility(VISIBLE);sample.invalidate();
    }
    void hide(){clearPreview();setVisibility(GONE);}
    void back(){if(images!=null||pendingPreview){clearPreview();busy=false;status="OK: select / MENU: back";host.cancelPreview();refresh();}else host.close();}
    private void browse(int steps){
        if(busy||images==null)return;
        int old=menu.selected;menu.moveLut(steps);
        if(menu.selected!=old){pendingPreview=true;host.action(LutMenu.PREVIEW,menu.entry());}
    }
    void action(int key,int count){
        if(key==MenuKeys.BACK){back();return;}
        if(images!=null){
            if(key==MenuKeys.OK)request(LutMenu.SELECT);
            else if(key==MenuKeys.LEFT||key==MenuKeys.UP)browse(-Math.max(1,count));
            else if(key==MenuKeys.RIGHT||key==MenuKeys.DOWN)browse(Math.max(1,count));
            return;
        }
        if(key==MenuKeys.OK){activate();return;}
        if(key==MenuKeys.UP)menu.move(-Math.max(1,count));if(key==MenuKeys.DOWN)menu.move(Math.max(1,count));
        if(key==MenuKeys.LEFT)menu.move(-LutMenu.ROWS);if(key==MenuKeys.RIGHT)menu.move(LutMenu.ROWS);refresh();
    }
    void request(int command){
        if(busy)return;
        if(images!=null){
            if(command==LutMenu.PREVIEW){showingOriginal=!showingOriginal;status="";refresh();}
            else if(command==LutMenu.SELECT||command==LutMenu.GENERATE)host.action(LutMenu.SELECT,menu.previewed);
            return;
        }
        if((command==LutMenu.GENERATE||command==LutMenu.PREVIEW)&&menu.entry()==null)return;
        pendingPreview=command==LutMenu.PREVIEW;
        host.action(command,menu.entry());
    }
    private void activate(){request(menu.command());}
    private void refresh(){
        previous.setVisibility(images!=null?VISIBLE:GONE);next.setVisibility(images!=null?VISIBLE:GONE);
        previous.setEnabled(!busy&&menu.selected>0);next.setEnabled(!busy&&menu.selected<menu.entries.size()-1);
        generate.setEnabled(!busy&&(images!=null||menu.entry()!=null));preview.setEnabled(!busy&&(images!=null||menu.entry()!=null));
        generate.setText(images!=null?"Select":legacy?"Soft B: Generate":"C1: Generate");preview.setText(images!=null?"Compare":legacy?"Play: Preview":"C2: Preview");
        if(images!=null){
            title.setText((menu.previewed.id.equals(active)?"* ":"")+(showingOriginal?"Original / ":"Preview / ")+menu.previewed.label());
            String help=legacy?"Arrows/wheel: browse  OK/Soft B: select  Play: compare":"Arrows/wheel: browse  OK/C1: select  C2: compare";
            message.setText("Photo: Paul Yang / CC BY-NC-SA 4.0\n"+(status.length()>0?status:help));sample.invalidate();return;
        }
        message.setText(status);
        title.setText("LUT selection / "+(menu.first()/LutMenu.ROWS+1)+" of "+((menu.count()+LutMenu.ROWS-1)/LutMenu.ROWS));
        for(int row=0;row<LutMenu.ROWS;row++){
            int index=menu.first()+row;String name="",title="",comment="";
            if(index<menu.entries.size()){
                LutFiles.Entry entry=menu.entries.get(index);name=(entry.id.equals(active)?"* ":"")+entry.name+(entry.id.equals(LutFiles.DEFAULT_ID)?" [built-in]":"");
                title=entry.title;comment=entry.error.length()>0?entry.error:entry.comment;
            }else if(index<menu.count()){
                int action=index-menu.entries.size();name=new String[]{"Rescan LUTs","Cache all LUTs","Clear all caches"}[action];
                comment=new String[]{"LUTLITE/LUTS on SD / .CUB and .cube","Reuse valid binaries; generate missing or stale caches","Keeps LUT sources, preferences and the active look"}[action];
            }
            names[row].setText(name+(title.length()>0?" — "+title:""));comments[row].setText(comment);rows[row].setBackgroundColor(index==menu.selected?0xff444444:Color.BLACK);
        }
    }
    private final class Sample extends View {
        final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);final float[] bounds=new float[4];final RectF destination=new RectF();float pixelAspect=1;
        Sample(Context context){super(context);paint.setDither(true);}
        @Override protected void onDraw(Canvas canvas){
            canvas.drawColor(Color.BLACK);if(images==null)return;Bitmap image=images[showingOriginal?0:1];
            ReviewFit.into(image.getWidth(),image.getHeight(),getWidth(),getHeight(),pixelAspect,bounds);
            destination.set(bounds[0],bounds[1],bounds[2],bounds[3]);canvas.drawBitmap(image,null,destination,paint);
        }
    }
}
