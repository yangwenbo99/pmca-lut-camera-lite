package android.widget;
import android.content.Context;
import android.view.View;
public class LinearLayout extends View {
    public final java.util.List<View> children=new java.util.ArrayList<View>();
    public static final int VERTICAL=1;
    public static final class LayoutParams {
        public LayoutParams(int w,int h){}
        public LayoutParams(int w,int h,float weight){}
    }
    public LinearLayout(Context context){super(context);}
    public void setOrientation(int orientation){}
    public void addView(View view,LayoutParams params){children.add(view);}
}
