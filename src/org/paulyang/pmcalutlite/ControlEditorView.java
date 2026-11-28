package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Plain worker-driven editor; no camera calls or SD work on the UI thread. */
final class ControlEditorView extends FrameLayout {
    interface Host {void action(int action,int count,int selection);}
    private final Host host;
    private final TextView title,detail;
    private final FrameLayout body;
    private ControlPanel panel;
    private final TextView[] listRows=new TextView[5];
    private final TextView[] gridRows=new TextView[12];
    private final Paint pointPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] bounds=new float[4];
    private float aspect,pixelAspect=1;
    private boolean finder;
    private int menuPercent=100;
    void scale(int percent){menuPercent=percent;UiText.scale(this,percent);}
    ControlEditorView(Context context,Host host){
        super(context);this.host=host;
        LinearLayout content=new LinearLayout(context);content.setOrientation(LinearLayout.VERTICAL);addView(content,new FrameLayout.LayoutParams(-1,-1));
        title=text(22);content.addView(title,new LinearLayout.LayoutParams(-1,48));
        body=new FrameLayout(context);content.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        detail=text(16);content.addView(detail,new LinearLayout.LayoutParams(-1,48));
        LinearLayout footer=new LinearLayout(context);
        addButton(footer,"Cancel / MENU",MenuKeys.BACK);addButton(footer,"Apply / OK",MenuKeys.OK);
        content.addView(footer,new LinearLayout.LayoutParams(-1,50));
    }
    private TextView text(int size){TextView v=new TextView(getContext());v.setTextColor(0xffffffff);UiText.style(v,size);UiText.scale(v,menuPercent);v.setGravity(Gravity.CENTER_VERTICAL);v.setPadding(12,0,12,0);return v;}
    private void addButton(LinearLayout row,String label,final int action){
        Button b=new Button(getContext());b.setText(label);UiText.style(b,18);UiText.scale(b,menuPercent);b.setFocusable(false);
        b.setOnClickListener(new OnClickListener(){public void onClick(View v){host.action(action,1,-1);}});
        row.addView(b,new LinearLayout.LayoutParams(0,-1,1));
    }
    void pending(){panel=null;title.setText("Reading camera setting...");detail.setText("MENU cancels");body.removeAllViews();setBackgroundColor(0xff000000);}
    boolean grid(){return panel!=null&&panel.kind==ControlPanel.GRID;}
    void navigate(int action,int count,boolean rotary){
        if(panel==null&&action!=MenuKeys.BACK)return;
        host.action(ControlPanel.navigation(panel==null?ControlPanel.CLOSED:panel.kind,action,rotary),count,-1);
    }
    void show(final ControlPanel value){
        boolean reuse=panel!=null&&panel.kind==value.kind&&panel.token==value.token;
        panel=value;title.setText(value.title+(value.kind==ControlPanel.POINT?" / preview: ":value.kind==ControlPanel.GRID?" / ":" / camera: ")+value.current);detail.setText(value.message);
        if(reuse){updateRows();invalidate();return;}
        body.removeAllViews();
        setBackgroundColor(value.kind==ControlPanel.POINT||value.kind==ControlPanel.GRID?0x22000000:0xff000000);
        title.setBackgroundColor(0xaa000000);detail.setBackgroundColor(0xaa000000);
        LinearLayout rows=new LinearLayout(getContext());rows.setOrientation(LinearLayout.VERTICAL);
        if(value.kind==ControlPanel.LIST){
            for(int i=0;i<5;i++){
                final int slot=i;TextView row=text(22);row.setSingleLine(true);listRows[i]=row;
                row.setOnClickListener(new OnClickListener(){public void onClick(View v){
                    int index=panel.selected/5*5+slot;if(index<panel.labels.length)host.action(MenuKeys.OK,1,index);
                }});
                rows.addView(row,new LinearLayout.LayoutParams(-1,0,1));
            }
            updateRows();
            body.addView(rows,new FrameLayout.LayoutParams(-1,-1));
        }else if(value.kind==ControlPanel.STEP){
            TextView help=text(20);help.setText("Wheel or arrows: preview adjustment\nOK: keep   MENU: restore");rows.addView(help,new LinearLayout.LayoutParams(-1,0,1));
            LinearLayout buttons=new LinearLayout(getContext());addButton(buttons,"Decrease",MenuKeys.LEFT);addButton(buttons,"Increase",MenuKeys.RIGHT);
            rows.addView(buttons,new LinearLayout.LayoutParams(-1,70));body.addView(rows,new FrameLayout.LayoutParams(-1,-1));
        }else if(value.kind==ControlPanel.GRID){
            java.util.Arrays.fill(gridRows,null);
            int rowCount=value.labels.length<=6?1:2;
            for(int r=0;r<rowCount;r++){
                LinearLayout row=new LinearLayout(getContext());rows.addView(row,new LinearLayout.LayoutParams(-1,0,1));
                for(int c=0;c<6;c++){
                    final int slot=r*6+c;TextView cell=text(14);cell.setPadding(3,2,3,2);cell.setGravity(Gravity.CENTER);gridRows[slot]=cell;
                    cell.setOnClickListener(new OnClickListener(){public void onClick(View view){host.action(MenuKeys.OK,1,panel.selected/12*12+slot);}});
                    row.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
                }
            }
            body.addView(rows,new FrameLayout.LayoutParams(-1,75*rowCount,Gravity.BOTTOM));updateRows();
        }else{
            LinearLayout arrows=new LinearLayout(getContext());
            addButton(arrows,"Left",MenuKeys.LEFT);addButton(arrows,"Up",MenuKeys.UP);addButton(arrows,"Down",MenuKeys.DOWN);addButton(arrows,"Right",MenuKeys.RIGHT);
            body.addView(arrows,new FrameLayout.LayoutParams(-1,50,Gravity.BOTTOM));
        }
        invalidate();
    }
    void geometry(float aspect,float pixelAspect,boolean finder){this.aspect=aspect;this.pixelAspect=pixelAspect;this.finder=finder;invalidate();}
    @Override protected void dispatchDraw(Canvas canvas){
        super.dispatchDraw(canvas);
        if(panel==null||panel.kind!=ControlPanel.POINT)return;
        LiveViewFit.into(aspect,getWidth(),getHeight(),pixelAspect,finder,bounds);
        float x=bounds[0]+(panel.x+1000)*(bounds[2]-bounds[0])/2000f,y=bounds[1]+(panel.y+1000)*(bounds[3]-bounds[1])/2000f;
        float radius="L".equals(panel.spotSize)?26:"M".equals(panel.spotSize)?20:14;
        pointPaint.setColor(0xffffff00);pointPaint.setStyle(Paint.Style.STROKE);pointPaint.setStrokeWidth(3);
        canvas.drawRect(Math.max(bounds[0]+2,x-radius/pixelAspect),Math.max(bounds[1]+2,y-radius),
            Math.min(bounds[2]-2,x+radius/pixelAspect),Math.min(bounds[3]-2,y+radius),pointPaint);
    }
    private void updateRows(){
        if(panel.kind==ControlPanel.GRID){
            int first=panel.selected/12*12;
            for(int i=0;i<12;i++){
                if(gridRows[i]==null)continue;
                int at=first+i;boolean exists=at<panel.labels.length;
                gridRows[i].setText(exists?panel.labels[at]:"");gridRows[i].setEnabled(exists&&panel.enabled[at]);
                gridRows[i].setTextColor(exists&&panel.enabled[at]?0xffffffff:0xff999999);
                gridRows[i].setBackgroundColor(at==panel.selected?0xcc666630:0xcc000000);
            }
            return;
        }
        if(panel.kind!=ControlPanel.LIST)return;
        int first=panel.selected/5*5;
        for(int i=0;i<5;i++){
            int index=first+i;listRows[i].setText(index<panel.labels.length?panel.labels[index]:"");
            listRows[i].setBackgroundColor(index==panel.selected?0xff444444:0xff000000);
        }
    }
}
