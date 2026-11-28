package org.paulyang.pmcalutlite;
import java.io.*;
public final class StoreReceiptTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]),dir=new File(root,"DCIM/100MSDCF");check(dir.mkdirs());
        File jpg=new File(dir,"DSC00001.JPG");FileOutputStream out=new FileOutputStream(jpg);out.write(new byte[]{-1,-40,0,0,-1,-39});out.close();
        check(StoreReceipt.jpeg(jpg));check(StoreReceipt.resolve(root,"100MSDCF","DSC00001.JPG").equals(jpg.getCanonicalFile()));
        check(StoreReceipt.resolve(root,"DCIM/100MSDCF/","_DSC8045").equals(new File(dir,"_DSC8045.JPG").getCanonicalFile()));
        check(StoreReceipt.resolve(root,"DCIM/100MSDCF/","DSC00001").equals(jpg.getCanonicalFile()));
        StoreReceipt extensionless=new StoreReceipt(root);extensionless.supported(true);extensionless.begin();extensionless.named("DCIM/100MSDCF/","DSC00001");
        check(extensionless.confirm(1).startsWith("JPEG present"));
        for(String invalid:new String[]{"../8045","_DSC8045.ARW","_DSC8045/","_DSC8045.extra","bad"})
            try{StoreReceipt.resolve(root,"DCIM/100MSDCF/",invalid);throw new AssertionError();}catch(IOException expected){}
        for(String path:new String[]{"../../","/tmp","DCIM/../../"})try{StoreReceipt.resolve(root,path,"DSC00001.JPG");throw new AssertionError();}catch(IOException expected){}
        StoreReceipt r=new StoreReceipt(root);r.begin();check(r.confirm(1).contains("unavailable"));
        r.supported(true);r.begin();r.named("100MSDCF","DSC00001.JPG");check(r.confirm(1).startsWith("JPEG present"));
        r.begin();r.named("100MSDCF","DSC00001.JPG");check(r.confirm(1).contains("timed out"));
        r.begin();r.named("100MSDCF","DSC00002.JPG");check(r.confirm(1).contains("attribution unavailable"));
        r=new StoreReceipt(root);r.supported(true);r.begin();r.uncertain();check(r.confirm(1).contains("uncertainty"));
        out=new FileOutputStream(jpg);out.write(new byte[]{-1,-40,0,0});out.close();check(!StoreReceipt.jpeg(jpg));
        System.out.println("PASS store receipts: advertised capability, JPEG boundary checks, DCIM containment, duplicate/late rejection, timeout disables ambiguous attribution");
    }
}
