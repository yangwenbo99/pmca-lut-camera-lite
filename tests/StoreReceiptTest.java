package org.paulyang.pmcalutlite;
import java.io.*;
public final class StoreReceiptTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]),dir=new File(root,"DCIM/100MSDCF");check(dir.mkdirs());
        File jpg=new File(dir,"DSC00001.JPG");byte[] photograph=java.nio.file.Files.readAllBytes(new File("android-assets/SAMPLE.JPG").toPath());
        FileOutputStream out=new FileOutputStream(jpg);out.write(photograph);out.close();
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
        completeness(dir,photograph);
        System.out.println("PASS store receipts: advertised capability, JPEG boundary checks, DCIM containment, duplicate/late rejection, timeout disables ambiguous attribution");
    }
    static void completeness(File dir,final byte[] photograph)throws Exception{
        File padded=new File(dir,"PADDED.JPG");FileOutputStream out=new FileOutputStream(padded);
        out.write(photograph);out.write(new byte[4096]);out.close();
        if(!StoreReceipt.jpeg(padded))throw new AssertionError("Complete primary JPEG with trailing padding was rejected");
        // An embedded thumbnail's end marker must not stand in for a truncated main image.
        out=new FileOutputStream(padded);out.write(new byte[]{-1,-40,-1,-31,0,10,-1,-40,-1,-39,1,2,3,4});
        out.write(photograph,2,photograph.length-4);out.close();check(!StoreReceipt.jpeg(padded));
        // Truncated marker lengths and a bare SOI/EOI pair are not complete photographs.
        for(byte[] invalid:new byte[][]{{-1,-40,-1,-39},{-1,-40,-1,-31,0,1,-1,-39},{-1,-40,-1,-31,127,-1,-1,-39}}){
            out=new FileOutputStream(padded);out.write(invalid);out.close();check(!StoreReceipt.jpeg(padded));
        }
        // Entropy stuffing/restarts and markers split across the scanner's buffer boundary.
        byte[] header={-1,-40,-1,-64,0,11,8,0,1,0,1,1,1,17,0,-1,-38,0,8,1,1,0,0,63,0};
        out=new FileOutputStream(padded);out.write(header);out.write(new byte[32767]);
        out.write(new byte[]{-1,0,-39,-1,-48,0});out.close();check(!StoreReceipt.jpeg(padded));
        out=new FileOutputStream(padded,true);out.write(new byte[]{-1,-1,-39,0,0});out.close();check(StoreReceipt.jpeg(padded));
        // A real progressive JPEG exercises transitions between multiple entropy scans.
        javax.imageio.ImageWriter encoder=javax.imageio.ImageIO.getImageWritersByFormatName("jpeg").next();
        javax.imageio.stream.ImageOutputStream encoded=javax.imageio.ImageIO.createImageOutputStream(padded);
        try{
            encoder.setOutput(encoded);javax.imageio.ImageWriteParam options=encoder.getDefaultWriteParam();
            options.setProgressiveMode(javax.imageio.ImageWriteParam.MODE_DEFAULT);
            encoder.write(null,new javax.imageio.IIOImage(javax.imageio.ImageIO.read(new ByteArrayInputStream(photograph)),null,null),options);
        }finally{encoded.close();encoder.dispose();}
        check(StoreReceipt.jpeg(padded));
        final File delayed=new File(dir,"DSC00003.JPG");final Throwable[] error={null};
        Thread writer=new Thread(new Runnable(){public void run(){try{
            Thread.sleep(250);FileOutputStream out=new FileOutputStream(delayed);try{out.write(photograph);out.write(new byte[512]);}finally{out.close();}
        }catch(Throwable e){error[0]=e;}}});
        StoreReceipt receipt=new StoreReceipt(dir.getParentFile().getParentFile());receipt.supported(true);receipt.begin();receipt.named("100MSDCF","DSC00003");
        writer.start();String result=receipt.confirm(2000);writer.join();check(error[0]==null);
        check(result.startsWith("JPEG present")&&receipt.confirmed().equals(delayed.getCanonicalFile()));
        receipt.begin();receipt.named("100MSDCF","DSC09999");result=receipt.confirm(0);
        check(result.contains("exists=false")&&result.contains("DSC09999.JPG")&&receipt.confirmed()==null);
        System.out.println("PASS JPEG confirmation: padding, embedded-thumbnail EOI exclusion, truncated markers, stuffed/restart/split markers, progressive scans, delayed visibility and failure diagnostics");
    }
}
