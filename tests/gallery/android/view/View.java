package android.view;
import android.content.Context;
import android.graphics.Canvas;
public class View {
    public interface OnClickListener {void onClick(View view);}
    private final Context context;
    private OnClickListener click;
    private static final java.util.Map<Runnable,Long> delayed=new java.util.LinkedHashMap<Runnable,Long>();
    public boolean postDelayed(Runnable action,long delay){delayed.put(action,android.os.SystemClock.elapsedRealtime()+delay);return true;}
    public boolean removeCallbacks(Runnable action){return delayed.remove(action)!=null;}
    public static void runDue(){
        for(java.util.Map.Entry<Runnable,Long> entry:new java.util.LinkedHashMap<Runnable,Long>(delayed).entrySet())
            if(entry.getValue()<=android.os.SystemClock.elapsedRealtime()){delayed.remove(entry.getKey());entry.getKey().run();}
    }
    public View(Context context){this.context=context;}
    public Context getContext(){return context;}
    public int getWidth(){return 640;}
    public int getHeight(){return 360;}
    public void invalidate(){}
    public void setBackgroundColor(int colour){}
    public void setFocusable(boolean value){}
    public void setOnClickListener(OnClickListener listener){click=listener;}
    public boolean performClick(){click.onClick(this);return true;}
    protected void onDraw(Canvas canvas){}
    protected void onSizeChanged(int w,int h,int oldw,int oldh){}
    protected void onDetachedFromWindow(){}
    public boolean dispatchTouchEvent(MotionEvent event){return onTouchEvent(event);}
    public boolean onTouchEvent(MotionEvent event){return true;}
}
