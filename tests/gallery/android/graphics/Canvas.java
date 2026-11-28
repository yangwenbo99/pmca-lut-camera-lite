package android.graphics;
public final class Canvas {
    public int rectangles,bitmaps,selected;
    public boolean gridBounds=true;
    public final java.util.List<float[]> boxes=new java.util.ArrayList<float[]>();
    public final java.util.List<String> texts=new java.util.ArrayList<String>();
    public void drawColor(int colour){}
    public void drawText(String text,float x,float y,Paint paint){texts.add(text);}
    public void drawRect(float l,float t,float r,float b,Paint paint){rectangles++;boxes.add(new float[]{l,t,r,b});if(paint.colour==0xffffff00)selected++;}
    public void drawBitmap(Bitmap bitmap,Rect source,RectF dest,Paint paint){
        if(bitmap.recycled)throw new AssertionError("drawing recycled thumbnail");
        if(gridBounds&&(dest.left<0||dest.top<0||dest.right>640||dest.bottom>360||dest.right<=dest.left||dest.bottom<=dest.top))throw new AssertionError("grid image bounds");
        bitmaps++;
    }
}
