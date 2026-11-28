package com.sony.scalar.provider;
import android.net.Uri;
import java.util.*;
public final class AvindexStore {
    public static final class Images {
        public static final class Media {
            public static final Uri EXTERNAL_CONTENT_URI=null;
            public static int metadataCalls;
            public static int deletes;public static boolean deleteResult=true;public static Runnable deletion;
            public static boolean deleteImage(android.content.ContentResolver resolver,Uri uri,long id){deletes++;if(deletion!=null)deletion.run();return deleteResult;}
            public static final Map<String,Info> metadata=new HashMap<String,Info>();
            public static Info getImageInfo(String uri){metadataCalls++;return metadata.get(uri);}
        }
    }
    public static final class Info {
        public final String folder,name;public boolean recycled,fail;
        public Info(String folder,String name){this.folder=folder;this.name=name;}
        public String getAttribute(String key){if(fail)throw new IllegalStateException("metadata fixture");return "DCF_TBLDirName".equals(key)?folder:name;}
        public void recycle(){if(recycled)throw new AssertionError("double recycle");recycled=true;}
    }
}
