package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Transparent, non-interactive state icons; no per-frame camera access. */
final class CameraIconRail extends View {
    private final CameraIcon[] icons={new CameraIcon(CameraIcon.MODE),new CameraIcon(CameraIcon.WB),new CameraIcon(CameraIcon.FOCUS)};
    private boolean ready=true;
    private boolean held;
    private boolean previewWarning;
    private final CameraIcon warning=new CameraIcon(CameraIcon.WARNING);
    private final Paint holdPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float pixelAspect=1;
    private float scale=1;
    void scale(int percent){scale=percent/100f;invalidate();}
    CameraIconRail(Context context){super(context);snapshot(null);idle(false);}
    void snapshot(CameraSettings value){
        String[] states=value==null?new String[]{"?","?","?"}:new String[]{value.modeBadge(),value.wbBadge(),value.focusBadge()};
        boolean changed=false;for(int i=0;i<icons.length;i++)changed=icons[i].state(states[i])||changed;
        if(changed)invalidate();
    }
    void idle(boolean value){if(ready==value)return;ready=value;for(CameraIcon icon:icons)icon.setAlpha(ready?255:170);invalidate();}
    void focusHold(boolean value){if(held!=value){held=value;invalidate();}}
    void previewWarning(boolean value){if(previewWarning!=value){previewWarning=value;invalidate();}}
    void pixelAspect(float value){
        if(pixelAspect==value)return;pixelAspect=value;
        for(CameraIcon icon:icons)icon.pixelAspect(value);warning.pixelAspect(value);invalidate();
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        canvas.save();canvas.scale(scale,scale);
        for(int i=0;i<icons.length;i++){icons[i].setBounds(6,6+i*48,42,42+i*48);icons[i].draw(canvas);}
        if(held){
            holdPaint.setColor(0xffffff40);canvas.drawRect(1,146,47,166,holdPaint);
            holdPaint.setColor(0xff000000);holdPaint.setTextSize(14);holdPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("HOLD",24,161,holdPaint);
        }
        if(previewWarning){warning.setBounds(10,170,38,198);warning.draw(canvas);}
        canvas.restore();
    }
}
