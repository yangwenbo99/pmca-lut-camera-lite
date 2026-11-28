package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.*;

/** Read-only DCF JPEG discovery, newest folder/file number first. */
final class GalleryFiles {
    static List<File> scan(File root)throws IOException{
        File dcim=new File(root,"DCIM").getCanonicalFile();List<File> files=new ArrayList<File>();
        if(!dcim.exists())return files;
        File[] folders=dcim.listFiles();if(folders==null)throw new IOException("Cannot read DCIM");
        for(File folder:folders){
            if(!folder.isDirectory()||!folder.getName().matches("[0-9]{3}[A-Za-z0-9_]{5}")||!folder.getCanonicalFile().getParentFile().equals(dcim))continue;
            File[] entries=folder.listFiles();if(entries==null)throw new IOException("Cannot read "+folder.getName());
            for(File file:entries)if(file.isFile()&&file.getName().matches("[A-Za-z0-9_]{4}[0-9]{4}\\.[Jj][Pp][Gg]")&&file.getCanonicalFile().getParentFile().equals(folder.getCanonicalFile()))files.add(file);
        }
        Collections.sort(files,new Comparator<File>(){public int compare(File a,File b){
            int folder=b.getParentFile().getName().compareTo(a.getParentFile().getName());
            if(folder!=0)return folder;
            int number=b.getName().substring(4,8).compareTo(a.getName().substring(4,8));
            return number!=0?number:b.getName().compareTo(a.getName());
        }});return files;
    }
}
