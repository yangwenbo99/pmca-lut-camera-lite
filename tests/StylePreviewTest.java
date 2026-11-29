package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.*;

public final class StylePreviewTest {
    static void check(boolean v){if(!v)throw new AssertionError();}
    static Map<String,String> parameters(){
        Map<String,String> p=new TreeMap<String,String>();p.put("color-mode","standard");p.put("color-mode-values","standard,neutral,vivid,portrait,landscape,sunset");
        for(int i=0;i<4;i++){String k=StylePreview.AXES[i];p.put(k,"0");p.put("min-"+k,i<2?"-3":"-7");p.put("max-"+k,i<2?"3":"7");}return p;
    }
    public static void main(String[] args)throws Exception{
        InputStream in=new FileInputStream(args[0]);StylePreview model;try{model=new StylePreview(in);}finally{in.close();}
        check(model.digest.equals("515eeacea76da555efd1b1a24616da6f9d45eb38e608d464fa3b4ba716f5a759"));
        check(model.camera.contains("ILCE-7M2")&&model.review.equals("provisional_development_use")&&model.styles.size()==6);
        Map<String,String> p=parameters();int[] target=model.baselineColours(p);
        List<StylePreview.Fit> fits=model.fit(target,p);check(fits.size()==6);
        StylePreview.Fit standard=fits.get(0);check(standard.style.equals("standard")&&standard.mae<.5);
        check(Arrays.equals(standard.values,new int[]{0,0,0,0}));
        p.put("color-mode-values","neutral,vivid,unsupported");fits=model.fit(target,p);check(fits.size()==2);
        for(StylePreview.Fit f:fits){check(!f.style.equals("standard")&&f.mae>=0&&f.p95>=f.mae);}
        // Missing bounds fix the control at its current value. Bounds are intersected, never post-fit clamped.
        for(String key:StylePreview.AXES){p.remove("min-"+key);p.remove("max-"+key);p.put(key,"1");}
        for(StylePreview.Fit f:model.fit(target,p))check(Arrays.equals(f.values,new int[]{1,1,1,1}));
        p.put("min-contrast","2");p.put("max-contrast","2");
        for(StylePreview.Fit f:model.fit(target,p))check(f.values[0]==2);
        p.remove("saturation");check(model.fit(target,p).isEmpty());
        p=parameters();p.put("color-mode","unsupported");try{model.baselineColours(p);throw new AssertionError();}catch(IllegalArgumentException expected){}
        p.put("color-mode","standard");p.put("contrast","4");try{model.baselineColours(p);throw new AssertionError();}catch(IllegalArgumentException expected){}
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();in=new FileInputStream(args[0]);byte[] block=new byte[4096];int n;
        try{while((n=in.read(block))!=-1)bytes.write(block,0,n);}finally{in.close();}
        byte[] data=bytes.toByteArray();
        for(int length:new int[]{0,8,100,data.length-1})try{new StylePreview(new ByteArrayInputStream(data,0,length));throw new AssertionError();}catch(IOException expected){}
        bytes.write(1);try{new StylePreview(new ByteArrayInputStream(bytes.toByteArray()));throw new AssertionError();}catch(IOException expected){}
        fitted(args[1],args[2]);
        System.out.println("PASS legacy and 13-style calibration: Python/Java prediction parity, interaction clipping, tonal WB/inactive saturation, per-style constrained fits, scores and malformed input");
    }
    static void fitted(String file,String fixture)throws Exception{
        InputStream in=new FileInputStream(file);StylePreview model;try{model=new StylePreview(in);}finally{in.close();}
        check(model.styles.size()==13&&model.review.equals("candidate_for_camera_test"));
        check(model.styles.get("standard").interactions!=null&&model.styles.get("neutral").interactions==null);
        DataInputStream expected=new DataInputStream(new FileInputStream(fixture));
        try{
            byte[] magic=new byte[8];expected.readFully(magic);check("LTPRED01".equals(new String(magic,"US-ASCII")));
            check(model.digest.equals(expected.readUTF()));int count=expected.readInt();check(count>900);
            for(int i=0;i<count;i++){
                String style=expected.readUTF();float[] actual=model.predict(style,expected.readInt(),expected.readInt(),expected.readInt(),expected.readInt());
                for(float v:actual)check(Math.abs(v-expected.readFloat())<.000002f);
            }check(expected.read()==-1);
        }finally{expected.close();}
        Map<String,String> p=parameters();p.put("color-mode-values","standard,neutral,vivid,portrait,landscape,sunset,mono,sepia,clear,deep,light,night,red-leaves");
        int[] target=model.baselineColours(p);List<StylePreview.Fit> fits=model.fit(target,p);check(fits.size()==13);
        for(StylePreview.Fit fit:fits){
            float[] actual=model.predict(fit.style,fit.values[0],fit.values[1],fit.values[2],fit.values[3]);double sum=0;double[] errors=new double[72];
            for(int i=0;i<72;i++){errors[i]=Math.abs(actual[i]-((target[i/3]>>(16-8*(i%3)))&255)/255f)*255;sum+=errors[i];}
            Arrays.sort(errors);check(Math.abs(fit.mae-sum/72)<.0001&&Math.abs(fit.p95-(errors[67]+.45*(errors[68]-errors[67])))<.0001);
            if(StylePreview.tonal(fit.style))check(!fit.saturationActive&&fit.values[1]==0);
        }
        for(String style:new String[]{"mono","sepia"}){
            p=parameters();p.put("color-mode",style);p.put("color-mode-values",style);p.remove("saturation");
            p.put("min-saturation","3");p.put("max-saturation","3");target=model.baselineColours(p);
            fits=model.fit(target,p);check(fits.size()==1&&fits.get(0).mae<.51&&!fits.get(0).saturationActive&&fits.get(0).values[1]==0);
            try{model.predict(style,0,1,0,0);throw new AssertionError();}catch(IllegalArgumentException correct){}
            p.put("saturation","99");check(Arrays.equals(target,model.baselineColours(p)));
        }
        byte[] bytes=java.nio.file.Files.readAllBytes(new File(file).toPath());
        for(int length:new int[]{0,8,100,bytes.length-1})reject(Arrays.copyOf(bytes,length));
        reject(Arrays.copyOf(bytes,bytes.length+1));
        DataInputStream layout=new DataInputStream(new ByteArrayInputStream(bytes));layout.skipBytes(8);layout.readUTF();layout.readUTF();layout.readUTF();layout.skipBytes(288);layout.readInt();layout.readUTF();
        int flag=bytes.length-layout.available();byte[] bad=bytes.clone();bad[flag]=2;reject(bad);
        check(layout.readUnsignedByte()==1);layout.skipBytes(288*(1+7+7+1+15+15));check(layout.readUnsignedByte()==1);
        int coefficient=bytes.length-layout.available();
        for(float value:new float[]{Float.NaN,Float.POSITIVE_INFINITY}){bad=bytes.clone();int bits=Float.floatToIntBits(value);for(int i=0;i<4;i++)bad[coefficient+i]=(byte)(bits>>>(24-8*i));reject(bad);}
    }
    static void reject(byte[] bytes)throws Exception{try{new StylePreview(new ByteArrayInputStream(bytes));throw new AssertionError();}catch(IOException correct){}}
}
