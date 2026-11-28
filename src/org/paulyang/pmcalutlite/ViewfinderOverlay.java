package org.paulyang.pmcalutlite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Independently drawn guidelines and AF frames; never enables Sony's frame renderer. */
final class ViewfinderOverlay extends View {
    private final Paint paint=new Paint();
    private ViewfinderState state;
    private float pixelAspect=1;
    private boolean finder;
    void finder(boolean value){finder=value;invalidate();}
    private final float[] bounds=new float[4];
    ViewfinderOverlay(Context context){super(context);paint.setStyle(Paint.Style.STROKE);}
    void snapshot(ViewfinderState value){state=value;invalidate();}
    void pixelAspect(float value){pixelAspect=value;invalidate();}
    @Override protected void onDraw(Canvas canvas){
        if(state==null||!state.visible)return;
        LiveViewFit.into(state.aspect,getWidth(),getHeight(),pixelAspect,finder,bounds);
        float l=bounds[0],t=bounds[1],r=bounds[2],b=bounds[3],w=r-l,h=b-t;
        canvas.save();canvas.clipRect(l,t,r,b);paint.setStrokeWidth(1);paint.setColor(0x99ffffff);
        if(state.grid==1){
            for(int i=1;i<3;i++){canvas.drawLine(l+w*i/3,t,l+w*i/3,b,paint);canvas.drawLine(l,t+h*i/3,r,t+h*i/3,paint);}
        }else if(state.grid==2||state.grid==3){
            float cell=h/4,dx=cell/pixelAspect;
            for(int i=1;i<4;i++)canvas.drawLine(l,t+cell*i,r,t+cell*i,paint);
            if(dx>0)for(float x=(l+r)/2;x<r;x+=dx){canvas.drawLine(x,t,x,b,paint);float other=l+r-x;if(other>l&&other!=x)canvas.drawLine(other,t,other,b,paint);}
            if(state.grid==3){canvas.drawLine(l,t,r,b,paint);canvas.drawLine(l,b,r,t,paint);}
        }
        paint.setStrokeWidth(1);
        paint.setColor(state.status==3?0xffffaa40:state.status==1?0xffffff40:0x99ffffff);
        for(int[] frame:state.guides)rect(canvas,frame,l,t,w,h);
        paint.setStrokeWidth(2);paint.setColor(0xff40ff60);for(int[] frame:state.locked)rect(canvas,frame,l,t,w,h);
        if(state.status!=0){
            paint.setColor(state.status==2?0xff40ff60:state.status==3?0xffffaa40:0xffffff40);
            canvas.drawCircle(l+16/pixelAspect,b-48,5,paint);
        }
        canvas.restore();
    }
    private void rect(Canvas canvas,int[] r,float l,float t,float w,float h){
        if(ViewfinderState.valid(r))canvas.drawRect(l+(r[0]+1000)*w/2000,t+(r[1]+1000)*h/2000,l+(r[2]+1000)*w/2000,t+(r[3]+1000)*h/2000,paint);
    }
}
