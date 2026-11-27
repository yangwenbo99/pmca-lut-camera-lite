package android.os;
import java.io.File;
public final class Environment {
    public static File external=new File("unused");
    public static File getExternalStorageDirectory(){return external;}
}
