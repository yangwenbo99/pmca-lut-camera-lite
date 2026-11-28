package android.os;
import java.io.File;
public final class Environment {
    public static File root;
    public static File getExternalStorageDirectory(){return root;}
}
