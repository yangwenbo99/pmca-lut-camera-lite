package android.view;
import android.content.Context;
import android.graphics.Canvas;
public class View {
    public interface OnClickListener {void onClick(View view);}
    private final Context context;
    public View(Context context){this.context=context;}
    public Context getContext(){return context;}
    public int getWidth(){return 640;}
    public int getHeight(){return 360;}
    public void invalidate(){}
    public void setBackgroundColor(int colour){}
    public void setFocusable(boolean value){}
    public void setOnClickListener(OnClickListener listener){}
    protected void onDraw(Canvas canvas){}
    protected void onSizeChanged(int w,int h,int oldw,int oldh){}
    public boolean onTouchEvent(MotionEvent event){return true;}
}
