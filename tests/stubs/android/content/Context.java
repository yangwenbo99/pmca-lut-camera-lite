package android.content;
import java.io.*;
public class Context {
    public static final class Info {public String nativeLibraryDir="unused";}
    public static final class Assets {
        public File directory=new File("unused");public boolean failRead;
        public InputStream open(String name)throws IOException{
            if(failRead)return new InputStream(){public int read()throws IOException{throw new IOException("simulated read failure");}};
            return new FileInputStream(new File(directory,name));
        }
    }
    public final Info info=new Info();public final Assets assets=new Assets();public File cache=new File("unused");
    public Info getApplicationInfo(){return info;}
    public File getCacheDir(){return cache;}
    public Assets getAssets(){return assets;}
}
