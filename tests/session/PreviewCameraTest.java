package org.paulyang.pmcalutlite;

import com.sony.scalar.hardware.CameraEx;

public final class PreviewCameraTest {
    static void check(boolean v){if(!v)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        CameraEx ex=new CameraEx();ex.camera.actual.set("rgb-matrix-supported","true");ex.camera.actual.set("extended-gamma-table-supported","true");
        ex.camera.actual.set("rgb-matrix-mode","false");ex.camera.actual.set("rgb-matrix","0,0,0,0,0,0,0,0,0");
        CameraEx.GammaTable borrowed=new CameraEx.GammaTable();ex.gamma=borrowed;
        CameraNativePreviewDriver d=new CameraNativePreviewDriver(ex,ex.camera);
        int[] matrix={1024,0,0,0,1024,0,0,0,1024};byte[] gamma=new byte[2048];for(int i=0;i<1024;i++){gamma[2*i]=(byte)i;gamma[2*i+1]=(byte)(i>>8);}
        d.snapshot();d.applyMatrix(matrix);d.applyGamma(gamma);d.verifyApplied(matrix,gamma);
        CameraEx.GammaTable owned=ex.createdGamma;
        try{d.releaseOwned();throw new AssertionError();}catch(IllegalStateException expected){}check(owned.releases==0);
        ex.failDetach=true;try{d.restoreGamma();throw new AssertionError();}catch(Exception expected){}check(owned.releases==0&&borrowed.releases==0);
        ex.failDetach=false;d.restoreGamma();d.restoreMatrix();d.verifyBaseline();d.releaseOwned();check(owned.releases==1&&borrowed.releases==0&&ex.gamma==borrowed);
        d.snapshot();ex.failAttach=true;d.applyMatrix(matrix);try{d.applyGamma(gamma);throw new AssertionError();}catch(Exception expected){}
        owned=ex.createdGamma;check(owned.releases==0&&ex.gamma==owned);ex.failAttach=false;
        d.restoreGamma();d.restoreMatrix();d.verifyBaseline();d.releaseOwned();check(owned.releases==1&&borrowed.releases==0);
        System.out.println("PASS actual gamma adapter: borrowed/owned lifetime, attachment verification, partial attach and detach failure");
    }
}
