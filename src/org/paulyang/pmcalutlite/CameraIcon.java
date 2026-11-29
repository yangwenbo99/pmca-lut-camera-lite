package org.paulyang.pmcalutlite;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** Independently drawn camera symbols; no firmware/application artwork. */
final class CameraIcon extends Drawable {
    static final int MODE=0,APERTURE=1,SHUTTER=2,ISO=3,WB=4,EV=5,FOCUS=6,SETTINGS=7,LUT=8,SAVE=9,FLASH=10,WARNING=11;
    private final int kind;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private String state;
    private float pixelAspect=1;
    CameraIcon(int kind){
        this.kind=kind;paint.setColor(0xffeeeeee);paint.setStrokeWidth(1.6f);paint.setTextAlign(Paint.Align.CENTER);
        if(kind==WARNING){paint.setColor(0xffffff40);path.moveTo(16,2);path.lineTo(30,29);path.lineTo(2,29);path.close();}
        if(kind==FLASH){path.moveTo(18,2);path.lineTo(6,17);path.lineTo(13,17);path.lineTo(10,30);path.lineTo(26,12);path.lineTo(18,12);path.close();}
        if(kind==SETTINGS){for(int i=0;i<24;i++){double angle=i*Math.PI/12;float r=i%3==0?14:11;
            float x=16+(float)Math.cos(angle)*r,y=16+(float)Math.sin(angle)*r;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}path.close();}
        setBounds(0,0,24,24);
    }
    static int menu(int index){
        if(index==4||index==5||index==6||index==SettingsMenu.LUT_CATEGORY)return LUT;if(index==7||index==17||index==SettingsMenu.SAVE_ORIGINAL||index==SettingsMenu.SAVE_RAW)return SAVE;
        if(index==SettingsMenu.CAPTURE_CATEGORY)return APERTURE;
        if(index==SettingsMenu.MODE)return MODE;if(index==SettingsMenu.EXPOSURE)return APERTURE;
        if(index==SettingsMenu.ISO)return ISO;if(index==SettingsMenu.WB)return WB;
        if(index==SettingsMenu.FOCUS||index==13)return FOCUS;if(index==SettingsMenu.METERING)return FLASH;return SETTINGS;
    }
    boolean state(String value){
        if(value.equals(state))return false;state=value;paint.setShadowLayer(2,0,0,0xff000000);return true;
    }
    void pixelAspect(float value){if(pixelAspect!=value){pixelAspect=value;invalidateSelf();}}
    void size(int pixels){setBounds(0,0,pixels,pixels);invalidateSelf();}
    @Override public void draw(Canvas canvas){
        int saved=canvas.save();canvas.translate(getBounds().left,getBounds().top);canvas.scale(getBounds().width()/32f,getBounds().height()/32f);
        canvas.scale(ScreenGeometry.iconX(pixelAspect),ScreenGeometry.iconY(pixelAspect),16,16);
        paint.setStyle(Paint.Style.STROKE);
        switch(kind){
            case WARNING:canvas.drawPath(path,paint);text(canvas,"!",20);break;
            case MODE:canvas.drawCircle(16,16,13,paint);canvas.drawLine(16,1,16,5,paint);text(canvas,state==null?"PASM":state,state==null||state.length()>1?8:18);break;
            case ISO:canvas.drawRect(2,6,30,26,paint);text(canvas,"ISO",11);break;
            case EV:canvas.drawRect(2,3,30,29,paint);canvas.drawLine(8,10,16,10,paint);canvas.drawLine(12,6,12,14,paint);canvas.drawLine(18,22,26,22,paint);canvas.drawLine(7,25,25,7,paint);break;
            case SHUTTER:canvas.drawCircle(16,16,13,paint);canvas.drawLine(16,16,16,6,paint);canvas.drawLine(16,16,24,20,paint);break;
            case APERTURE:
                canvas.drawCircle(16,16,13,paint);for(int i=0;i<6;i++){canvas.save();canvas.rotate(i*60,16,16);canvas.drawLine(13,10,27,10,paint);canvas.drawLine(13,10,10,16,paint);canvas.restore();}break;
            case WB:
                whiteBalance(canvas);break;
            case FOCUS:
                for(int i=0;i<4;i++){canvas.save();canvas.rotate(i*90,16,16);canvas.drawLine(4,12,4,4,paint);canvas.drawLine(4,4,12,4,paint);canvas.restore();}
                if(state==null)canvas.drawCircle(16,16,3,paint);else text(canvas,state,state.length()>3?9:11);break;
            case LUT:for(int y=0;y<3;y++)for(int x=0;x<3;x++)canvas.drawRect(3+x*9,3+y*9,10+x*9,10+y*9,paint);break;
            case SAVE:canvas.drawRect(3,6,29,27,paint);canvas.drawCircle(21,12,3,paint);canvas.drawLine(5,24,12,15,paint);canvas.drawLine(12,15,22,25,paint);break;
            case FLASH:canvas.drawPath(path,paint);break;
            default:canvas.drawPath(path,paint);canvas.drawCircle(16,16,4,paint);break;
        }
        canvas.restoreToCount(saved);
    }
    private void whiteBalance(Canvas canvas){
        if(state==null||"daylight".equals(state)){
            canvas.drawCircle(16,16,6,paint);for(int i=0;i<8;i++){canvas.save();canvas.rotate(i*45,16,16);canvas.drawLine(16,2,16,6,paint);canvas.restore();}
        }else if("cloudy-daylight".equals(state)){
            canvas.drawCircle(9,18,6,paint);canvas.drawCircle(17,13,8,paint);canvas.drawCircle(25,19,5,paint);canvas.drawLine(7,25,27,25,paint);
        }else if("shade".equals(state)){
            canvas.drawLine(2,14,13,4,paint);canvas.drawLine(13,4,24,14,paint);canvas.drawRect(6,14,20,28,paint);
            canvas.drawLine(24,18,28,14,paint);canvas.drawLine(24,24,30,18,paint);canvas.drawLine(24,30,30,24,paint);
        }else if("incandescent".equals(state)){
            canvas.drawCircle(16,12,9,paint);canvas.drawRect(12,21,20,28,paint);canvas.drawLine(13,11,16,21,paint);canvas.drawLine(19,11,16,21,paint);
        }else if("flash".equals(state)){
            canvas.drawLine(20,2,7,18,paint);canvas.drawLine(7,18,18,18,paint);canvas.drawLine(18,18,12,30,paint);
        }else{canvas.drawRect(1,5,31,27,paint);text(canvas,state,state.length()>3?9:11);}
    }
    private void text(Canvas canvas,String text,int size){paint.setStyle(Paint.Style.FILL);paint.setTextSize(size);canvas.drawText(text,16,16-(paint.ascent()+paint.descent())/2,paint);}
    @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
