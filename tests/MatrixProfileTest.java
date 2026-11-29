package org.paulyang.pmcalutlite;
import java.io.*;
public final class MatrixProfileTest {
    public static void main(String[] args)throws Exception{
        String digest="aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        InputStream in=new FileInputStream(args[0]);NativePreviewProfile p;try{p=NativePreviewProfile.read(in,digest);}finally{in.close();}
        if(p.fitVersion!=1||p.matrix.length!=9||p.gamma.length!=2048||p.mae>=p.identityMae||p.mae<0||p.p95<0)throw new AssertionError();
        in=new FileInputStream(args[0]);try{NativePreviewProfile.read(in,digest.replace('a','b'));throw new AssertionError();}catch(IOException expected){}finally{in.close();}
        System.out.println("PASS production C++ fit / Java profile interoperability and digest binding");
    }
}
