package org.paulyang.pmcalutlite;

import android.content.Context;
import android.os.Environment;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

/** Actual app export and cache loading, across separate desktop-generator processes. */
public final class OffloadCacheTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static Map<String,Map<String,String>> capabilities(){
        Map<String,Map<String,String>> caps=new LinkedHashMap<String,Map<String,String>>();
        for(String name:new String[]{"standard","mono","sepia"}){
            Map<String,String> p=new TreeMap<String,String>(PreviewCache.baseline());p.put("color-mode",name);p.put("color-mode-values",name);p.put("scene-mode","manual-exposure");
            for(int i=0;i<4;i++){String axis=StylePreview.AXES[i];p.put("min-"+axis,i<2?"-3":"-7");p.put("max-"+axis,i<2?"3":"7");}
            if(!name.equals("standard"))p.remove("saturation");
            p.put("iso-sensitivity","800");caps.put(name,p);
        }return caps;
    }
    public static void main(String[] args)throws Exception{
        String mode=args[0];File root=new File(args[1]);Environment.external=root;
        Context context=new Context();context.cache=new File(root,"private");
        byte[] calibration=Files.readAllBytes(new File("android-assets/A7II.CAL").toPath());
        final List<String> events=new ArrayList<String>();
        LutCapture capture=new LutCapture(context,new LutCapture.Host(){public void event(String n,String d){events.add(n+" "+d);}public void stage(String n,String d){}public void raw(Object r,int shot){}});
        StylePreview model=new StylePreview(new ByteArrayInputStream(calibration));
        LutCaptureTest.field(capture,"stylePreview",model);LutCaptureTest.field(capture,"calibrationBytes",calibration);LutCaptureTest.field(capture,"calibrationDigest",PreviewCache.hash(calibration));
        capture.cameraIdentity="PROP_MODEL_NAME=ILCE-7M2;firmware=fixture;";
        Map<String,Map<String,String>> caps=capabilities();File file=new File(root,CameraCacheInfo.PATH);
        Map<String,String> baseline=new TreeMap<String,String>(PreviewCache.baseline());baseline.put("scene-mode","manual-exposure");baseline.put("color-mode-values","standard,mono,sepia");baseline.put("whitebalance","auto");
        String scope=CameraCacheInfo.context(baseline);
        if(mode.equals("export")){
            capture.loadCameraInfo();check(capture.needsCameraInfo());
            capture.rememberCapabilities(scope,caps,true);
            check(capture.exportCameraInfo(caps,true).contains(CameraCacheInfo.PATH));
            check(!capture.needsCameraInfo());
            CameraCacheInfo info=CameraCacheInfo.read(file);check(info.identity.equals(capture.cameraIdentity)&&info.matrixSupported&&Arrays.equals(info.calibration,calibration));
            check(PreviewCache.capabilities(info.capabilities).equals(PreviewCache.capabilities(caps)));
            check(!info.capabilities.get("standard").containsKey("iso-sensitivity"));
            capture.exportCameraInfo(caps,true); // Repeated export is supported on SD.
            byte[] valid=Files.readAllBytes(file.toPath()),bad=valid.clone();bad[bad.length-1]^=1;StartupTest.write(file,bad);
            try{CameraCacheInfo.read(file);throw new AssertionError();}catch(IOException expected){}
            capture.loadCameraInfo();check(!capture.needsCameraInfo()); // An existing invalid file is refreshed on preview use, not every startup.
            StartupTest.write(file,Arrays.copyOf(valid,valid.length-1));
            try{CameraCacheInfo.read(file);throw new AssertionError();}catch(IOException expected){}
            // Correct checksum with a different fitter version must still fail.
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(valid));in.readUTF();int size=in.readInt();byte[] payload=new byte[size];in.readFully(payload);
            DataInputStream parts=new DataInputStream(new ByteArrayInputStream(payload));parts.readUTF();int start=payload.length-parts.available()+2;payload[start]='X';
            ByteArrayOutputStream changed=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(changed);out.writeUTF(PreviewCache.hash(payload));out.writeInt(payload.length);out.write(payload);out.close();StartupTest.write(file,changed.toByteArray());
            try{CameraCacheInfo.read(file);throw new AssertionError();}catch(IOException expected){check(expected.getMessage().contains("versions differ"));}
            StartupTest.write(file,valid);
            // A new app session can reuse a compatible snapshot without probing styles.
            LutCaptureTest.field(capture,"cameraInfo",null);capture.loadCameraInfo();check(capture.savedCapabilities(scope)!=null);
            baseline.put("iso-sensitivity","3200");baseline.put("contrast","2");baseline.put("color-mode","vivid");baseline.put("color-temperture-white-balance","7000");
            check(capture.savedCapabilities(CameraCacheInfo.context(baseline))!=null);
            baseline.put("scene-mode","aperture-priority");check(capture.savedCapabilities(CameraCacheInfo.context(baseline))==null);
            baseline.put("scene-mode","manual-exposure");baseline.put("whitebalance","daylight");check(capture.savedCapabilities(CameraCacheInfo.context(baseline))==null);
            capture.cameraIdentity="another camera";check(capture.savedCapabilities(scope)==null);capture.cameraIdentity=info.identity;
            LutCaptureTest.field(capture,"calibrationDigest","changed");check(capture.savedCapabilities(scope)==null);LutCaptureTest.field(capture,"calibrationDigest",PreviewCache.hash(calibration));
            Map<String,Map<String,String>> missing=capabilities();missing.get("standard").remove("min-contrast");
            capture.rememberCapabilities(scope,missing,true);check(capture.savedCapabilities(scope)==null);
            capture.rememberCapabilities(scope,caps,true);
            // Normal preview preparation publishes a freshly probed snapshot, without an export action.
            check(file.delete());capture.selectLut(LutFiles.metadata(new File(root,"LUTLITE/LUTS/IDENTITY.CUB")),false);
            capture.fitPreview(PreviewCache.baseline(),caps,false,2);check(file.isFile()&&CameraCacheInfo.read(file).context.equals(scope));capture.close();
            System.out.println("PASS camera info: exact calibration, filtered capabilities, repeated export, checksum/truncation/version rejection");
            System.out.println("PASS saved capabilities: session reload, camera/calibration/mode/WB invalidation, AE independence, incomplete bounds and automatic publication");
        }else if(mode.equals("verify")){
            File cube=new File(root,"LUTLITE/LUTS/IDENTITY.CUB");capture.selectLut(LutFiles.metadata(cube),false);
            PreviewFit fit=capture.fitPreview(PreviewCache.baseline(),caps,true,-1);
            check(fit.styles.size()==3&&fit.matrix!=null&&fit.matrix.mae<.01);
            check(LutNative.previewFits==0&&LutNative.colourApplications==0); // No on-camera computation on PC-cache hit.
            check(events.toString().contains("STYLES hit")&&events.toString().contains("MATRIX hit"));
            int[] target=model.baselineColours(PreviewCache.baseline());List<StylePreview.Fit> expected=new ArrayList<StylePreview.Fit>();
            for(Map<String,String> p:caps.values())expected.addAll(model.fit(target,p));
            Collections.sort(expected,new Comparator<StylePreview.Fit>(){public int compare(StylePreview.Fit a,StylePreview.Fit b){return Double.compare(a.mae,b.mae);}});
            for(int i=0;i<expected.size();i++){
                StylePreview.Fit a=expected.get(i),b=fit.styles.get(i);
                check(a.style.equals(b.style)&&Arrays.equals(a.values,b.values)&&a.mae==b.mae&&a.p95==b.p95&&a.saturationActive==b.saturationActive);
            }
            check(PreviewCache.styleKey(LutFiles.digest(cube),PreviewCache.hash(calibration),caps).equals(PreviewCache.styleKey(LutFiles.digest(cube),PreviewCache.hash(calibration),CameraCacheInfo.read(file).capabilities)));
            capture.close();check(LutNative.handles.isEmpty());
            System.out.println("PASS actual app reuses PC styles/matrix without native fitting; identity style results exactly match app computation");
        }else throw new IllegalArgumentException(mode);
    }
}
