package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Bottom exposure values; all camera access belongs to CameraSession. */
final class CameraReadoutView extends LinearLayout {
    private final TextView[] cells=new TextView[4];
    private int textSize;
    private int highlight;
    private boolean ready;
    private final Runnable clearHighlight=new Runnable(){public void run(){highlight=0;colours();}};
    CameraReadoutView(Context context){
        super(context);
        for(int i=0;i<cells.length;i++){
            TextView text=new TextView(context);text.setTextColor(Color.WHITE);text.setTextSize(TypedValue.COMPLEX_UNIT_PX,20);
            text.setSingleLine(true);text.setEllipsize(TextUtils.TruncateAt.END);text.setGravity(Gravity.CENTER);
            text.setIncludeFontPadding(false);text.setPadding(0,2,0,2);text.setShadowLayer(2,0,0,Color.BLACK);
            cells[i]=text;addView(text,new LayoutParams(0,-1,1));
        }
        snapshot(null);idle(false);
    }
    int layoutHeight(boolean wide,int percent){
        int size=AppConfig.pixels(wide?20:22,percent);
        if(textSize!=size){textSize=size;for(TextView cell:cells){cell.setTextSize(TypedValue.COMPLEX_UNIT_PX,size);cell.setPadding(0,wide?2:1,0,wide?2:1);}}
        int fit=(int)Math.ceil(cells[0].getPaint().descent()-cells[0].getPaint().ascent())+(wide?4:2);
        return wide?Math.max(AppConfig.pixels(32,percent),fit):fit;
    }
    void snapshot(CameraSettings value){
        String[] values=value==null?new String[]{"--","F--","ISO --","EV --"}:
            new String[]{value.shutter(),value.aperture(),value.iso(),value.ev()};
        for(int i=0;i<values.length;i++)if(!values[i].contentEquals(cells[i].getText()))cells[i].setText(values[i]);
    }
    void adjustment(String key){
        highlight="shutter".equals(key)?1:"aperture".equals(key)?2:"iso-sensitivity".equals(key)?4:"ev".equals(key)?8:"program".equals(key)?3:0;
        removeCallbacks(clearHighlight);colours();postDelayed(clearHighlight,1200);
    }
    private void colours(){
        for(int i=0;i<cells.length;i++){
            boolean selected=ready&&(highlight&(1<<i))!=0;
            cells[i].setTextColor(!ready?0xffaaaaaa:selected?0xffffff40:Color.WHITE);
            cells[i].setBackgroundColor(selected?0x66444400:Color.TRANSPARENT);
        }
    }
    void idle(boolean ready){this.ready=ready;if(!ready){highlight=0;removeCallbacks(clearHighlight);}colours();}
}
