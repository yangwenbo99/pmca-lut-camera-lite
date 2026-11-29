package android.widget;
import android.content.Context;
import android.view.View;
import android.text.TextUtils;
public class TextView extends View {
    public TextView(Context context){super(context);}
    public void setSingleLine(boolean value){}
    public void setEllipsize(TextUtils.TruncateAt where){}
    public void setMaxLines(int count){}
    private CharSequence text="";
    public void setText(CharSequence text){this.text=text;}
    public CharSequence getText(){return text;}
    public void setTextColor(int colour){}
    public void setPadding(int l,int t,int r,int b){}
    public void setGravity(int gravity){}
    public void setIncludeFontPadding(boolean value){}
}
