package org.paulyang.pmcalutlite;
import java.io.*;
import java.util.*;
public final class LutFilesTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void write(File file,String text)throws Exception{file.getParentFile().mkdirs();FileOutputStream out=new FileOutputStream(file);try{out.write(text.getBytes("UTF-8"));}finally{out.close();}}
    public static void main(String[] args)throws Exception{
        File dir=new File(args[0],"LUTS");check(LutFiles.scan(dir).size()==1);
        write(new File(dir,"b.CuBe"),"# First comment\n# Second comment\nTITLE \"Two words\"\nLUT_3D_SIZE 2\n");
        write(new File(dir,"A.CUB"),"LUT_3D_SIZE 2\n");write(new File(dir,"IGNORE.TXT"),"ignored");
        write(new File(dir,"SUB/INNER.CUB"),"ignored");
        List<LutFiles.Entry> entries=LutFiles.scan(dir);check(entries.size()==3);
        check(entries.get(1).name.equals("A.CUB")&&entries.get(1).title.equals(""));
        check(entries.get(2).title.equals("Two words")&&entries.get(2).comment.equals("First comment"));
        String hash=LutFiles.digest(entries.get(1).file);
        check(LutFiles.binary(dir,hash).getName().matches("[A-F0-9]{8}\\.BIN"));
        write(entries.get(1).file,"changed");check(!hash.equals(LutFiles.digest(entries.get(1).file)));
        for(String invalid:new String[]{"../OTHER.CUB","/OUT.CUB","SUB/INNER.CUB","SUB\\INNER.CUB","x.BIN"}){
            try{LutFiles.source(dir,invalid);throw new AssertionError();}catch(IOException expected){}
        }
        File outside=new File(args[0],"OUT.CUB");write(outside,"LUT_3D_SIZE 2\n");
        java.nio.file.Files.createSymbolicLink(new File(dir,"LINK.CUB").toPath(),outside.getAbsoluteFile().toPath());
        entries=LutFiles.scan(dir);check(entries.size()==4&&entries.get(3).error.length()>0);
        LutMenu menu=new LutMenu();menu.scanned(entries);menu.move(1);check(menu.command()==LutMenu.SELECT);
        menu.scanned(entries);check(menu.selected==1);menu.move(100);check(menu.command()==LutMenu.CLEAR);
        menu.move(-1);check(menu.command()==LutMenu.ALL);menu.move(-1);check(menu.command()==LutMenu.RESCAN);
        menu.selected=0;menu.moveLut(1);check(menu.entry().name.equals("A.CUB"));
        menu.moveLut(100);check(menu.selected==entries.size()-1&&menu.entry()!=null); // No utility actions in preview browsing.
        menu.moveLut(-100);check(menu.selected==0&&menu.entry().id.equals(LutFiles.DEFAULT_ID));
        menu.previewed(menu.entry());menu.moveLut(2);
        check(menu.previewed.id.equals(LutFiles.DEFAULT_ID)&&menu.entry().name.equals("b.CuBe")); // Pending/failed next look cannot change what Select applies.
        menu.previewed(menu.entry());check(menu.previewed.name.equals("b.CuBe"));
        menu.moveLut(1);check(menu.entry().error.length()>0&&menu.previewed.name.equals("b.CuBe"));
        menu.previewed(null);check(menu.previewed==null);
        check(LutMenu.shortcut(622,false)==LutMenu.GENERATE&&LutMenu.shortcut(623,false)==LutMenu.PREVIEW);
        check(LutMenu.shortcut(513,true)==LutMenu.GENERATE&&LutMenu.shortcut(207,true)==LutMenu.PREVIEW);
        check(LutMenu.shortcut(513,false)==0&&LutMenu.shortcut(632,true)==0&&NativeBindings.candidate(513));
        System.out.println("PASS LUT discovery: metadata, optional fields, extensions, sorting, nonrecursive scan, path boundaries, content identity, 8.3 cache names and browser controls");
    }
}
