package android.media;
import java.io.IOException;
public final class ExifInterface {
    public static final String TAG_ORIENTATION="Orientation";
    public static byte[] thumbnail;
    public static int calls,orientation=1,failure;
    public ExifInterface(String path)throws IOException{
        calls++;
        if(failure==1)throw new IOException("EXIF read fixture");
        if(failure==2)throw new UnsatisfiedLinkError("EXIF API fixture");
    }
    public byte[] getThumbnail(){return thumbnail;}
    public int getAttributeInt(String tag,int fallback){return orientation;}
}
