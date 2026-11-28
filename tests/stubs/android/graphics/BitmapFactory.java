package android.graphics;
import java.io.InputStream;
public final class BitmapFactory {
    public static Bitmap decodeStream(InputStream input){return Bitmap.createBitmap(30,20,Bitmap.Config.ARGB_8888);}
}
