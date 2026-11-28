package android.graphics;
public final class Matrix {
    boolean swap;
    public void setRotate(float degrees){swap=Math.abs(degrees)==90;}
    public void setScale(float x,float y){}
    public void postScale(float x,float y){}
}
