package android.graphics;
public final class Paint {
    public static final int ANTI_ALIAS_FLAG=1,FILTER_BITMAP_FLAG=2,DITHER_FLAG=4;
    public enum Style {STROKE}
    private float size;
    public int colour;
    public Paint(int flags){}
    public void setStyle(Style style){}
    public void setColor(int value){colour=value;}
    public void setStrokeWidth(float width){}
    public void setTypeface(Typeface face){}
    public void setTextSize(float value){size=value;}
    public float getTextSize(){return size;}
}
