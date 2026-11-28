package org.paulyang.pmcalutlite;

import android.os.Handler;
import java.lang.reflect.*;

/** Plain firmware-managed output on legacy bodies; UI-owned Sony graphics on modern bodies. */
final class DisplaySession {
    interface Listener {void output(float aspect,boolean finder);void event(String name,String detail);}
    private final Handler ui;
    private final Listener listener;
    private Object display;
    private SonyGraphicsPrecision precision;
    private boolean opened,images;
    DisplaySession(Handler ui,Listener listener){this.ui=ui;this.listener=listener;}
    void open(boolean sonyGraphics)throws Exception{
        // Capture Test's working 5R UI leaves framebuffer format and output
        // routing to the firmware. Plain Android widgets need neither override.
        if(!sonyGraphics){opened=true;listener.event("display_mode","plain_android sony_graphics=false");return;}
        if(display!=null)return;
        try{
            listener.event("display_open_begin","thread="+Thread.currentThread().getName());
            display=Class.forName("com.sony.scalar.hardware.avio.DisplayManager").newInstance();
            precision=new SonyGraphicsPrecision();precision.acquire();
            Class<?> type=Class.forName("com.sony.scalar.hardware.avio.DisplayManager$DisplayEventListener");
            final Object owner=display;
            Object callback=Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},new InvocationHandler(){
                public Object invoke(Object proxy,Method method,Object[] args){
                    if(method.getDeclaringClass()==Object.class)return CameraSession.objectMethod(proxy,method,args);
                    ui.post(new Runnable(){public void run(){if(display!=owner)return;try{read();show();}
                        catch(Exception e){listener.output(0,false);listener.event("display_read_error",CameraSession.cause(e).toString());}}});return null;
                }
            });
            display.getClass().getMethod("setDisplayStatusListener",type).invoke(display,callback);
            opened=true;read();show();listener.event("display_open_done","");
        }catch(Exception e){close();throw e;}
    }
    private void read()throws Exception{
        Class<?> type=display.getClass();Object id=type.getMethod("getActiveDevice").invoke(display);
        if(id==null||"DEVICE_ID_NONE".equals(id)){listener.output(0,false);return;}
        boolean finder="DEVICE_ID_FINDER".equals(id);
        Object info=type.getMethod("getDeviceInfo",String.class).invoke(display,id);
        int aspect=info.getClass().getField("aspect").getInt(info);
        String[] names={"ASPECT_RATIO_3_2","ASPECT_RATIO_4_3","ASPECT_RATIO_5_3","ASPECT_RATIO_11_9","ASPECT_RATIO_16_9"};
        float[] values={3f/2,4f/3,5f/3,11f/9,16f/9};
        for(int i=0;i<names.length;i++)if(type.getField(names[i]).getInt(null)==aspect){listener.output(values[i],finder);listener.event("display","device="+id+" physical_aspect="+values[i]);return;}
        listener.output(0,finder);listener.event("display_unknown","device="+id+" aspect="+aspect);
    }
    void image(boolean visible){
        if(!opened)return;images=visible;
        if(visible)imagePrecision();
        else if(display==null&&precision!=null)try{precision.release();precision=null;}
        catch(Exception e){listener.event("precision_restore_error",CameraSession.cause(e).toString());}
    }
    private void imagePrecision(){
        try{
            if(precision==null)precision=new SonyGraphicsPrecision();precision.refresh();
            listener.event("image_precision","requested=ABGR8888");
        }catch(Exception e){listener.event("image_precision_unavailable",CameraSession.cause(e).toString());}
    }
    void show(){
        if(display!=null)try{display.getClass().getMethod("controlGraphicsOutputAll",boolean.class).invoke(display,true);}
        catch(Exception e){listener.event("graphics_error",CameraSession.cause(e).toString());}
        if(opened&&images)imagePrecision();
    }
    void close(){
        opened=images=false;
        Object owner=display;display=null;
        if(precision!=null)try{precision.release();precision=null;}catch(Exception e){listener.event("precision_restore_error",CameraSession.cause(e).toString());}
        if(owner==null)return;
        try{owner.getClass().getMethod("releaseDisplayStatusListener").invoke(owner);}catch(Exception e){listener.event("display_release_error",CameraSession.cause(e).toString());}
        try{owner.getClass().getMethod("finish").invoke(owner);}catch(Exception e){listener.event("display_finish_error",CameraSession.cause(e).toString());}
        listener.event("display_closed","thread="+Thread.currentThread().getName());
    }
}
