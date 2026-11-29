package org.paulyang.pmcalutlite;

import java.io.*;
import java.util.*;

/** Per-style exhaustive integer fitting on 24 measured colours, encoded sRGB. */
final class StylePreview {
    static final String PATH="LUTLITE/CONFIG/CAMERA.CAL";
    static final String[] AXES={"contrast","saturation","light-balance-for-white-balance","color-compensation-for-white-balance"};
    final String digest,camera,review;
    final float[] baseline;
    final Map<String,Style> styles=new LinkedHashMap<String,Style>();
    final float[][] ab=new float[15][],gm=new float[15][];
    static final class Style {
        boolean saturationActive=true;float[] centre,wbBase;
        float[][] contrast=new float[7][],saturation=new float[7][],ab,gm,interactions;
    }
    static final class Fit {
        final String style;final int[] values;final double mae,p95;final boolean saturationActive;
        Fit(String s,int[] v,double m,double p){this(s,v,m,p,!tonal(s));}
        Fit(String s,int[] v,double m,double p,boolean active){style=s;values=v;mae=m;p95=p;saturationActive=active;}
    }
    StylePreview(InputStream input)throws IOException{
        DataInputStream in=new DataInputStream(new BufferedInputStream(input));
        byte[] magic=new byte[8];in.readFully(magic);
        String format=new String(magic,"US-ASCII");boolean fitted="LTCAL002".equals(format);
        if(!fitted&&!"LTCAL001".equals(format))throw new IOException("Unknown calibration format");
        digest=text(in);camera=text(in);review=text(in);
        if(!digest.matches("[0-9a-f]{64}"))throw new IOException("Invalid calibration digest");
        baseline=patches(in);int count=in.readInt();
        if(count<1||count>13)throw new IOException("Invalid style count");
        for(int i=0;i<count;i++){
            String name=text(in);if(!name.matches("[a-z-]+")||styles.containsKey(name))throw new IOException("Invalid style name");
            Style s=new Style();if(fitted)s.saturationActive=flag(in);s.centre=patches(in);
            for(int j=0;j<7;j++)s.contrast[j]=patches(in);
            if(s.saturationActive)for(int j=0;j<7;j++)s.saturation[j]=patches(in);else s.saturation[3]=patches(in);
            if(fitted){
                s.wbBase=patches(in);s.ab=new float[15][];s.gm=new float[15][];
                for(int j=0;j<15;j++)s.ab[j]=patches(in);
                for(int j=0;j<15;j++)s.gm[j]=patches(in);
                if(flag(in)){s.interactions=new float[6][];for(int j=0;j<6;j++)s.interactions[j]=numbers(in,true);}
            }else{s.wbBase=baseline;s.ab=ab;s.gm=gm;}
            styles.put(name,s);
        }
        if(!fitted){for(int i=0;i<15;i++)ab[i]=patches(in);for(int i=0;i<15;i++)gm[i]=patches(in);}
        if(!styles.containsKey("standard")||in.read()!=-1)throw new IOException("Incomplete or trailing calibration data");
    }
    private static String text(DataInputStream in)throws IOException{int n=in.readUnsignedShort();if(n>2048)throw new IOException("Oversized metadata");byte[] b=new byte[n];in.readFully(b);return new String(b,"US-ASCII");}
    private static boolean flag(DataInputStream in)throws IOException{int v=in.readUnsignedByte();if(v>1)throw new IOException("Invalid calibration flag");return v==1;}
    private static float[] patches(DataInputStream in)throws IOException{return numbers(in,false);}
    private static float[] numbers(DataInputStream in,boolean signed)throws IOException{
        float[] v=new float[72];for(int i=0;i<v.length;i++){v[i]=in.readFloat();if(Float.isNaN(v[i])||Float.isInfinite(v[i])||!signed&&(v[i]<0||v[i]>1))throw new IOException("Invalid calibration value");}return v;
    }
    static boolean tonal(String name){return "mono".equals(name)||"sepia".equals(name);}
    private static float clip(float f){return Math.max(0,Math.min(1,f));}
    static int number(Map<String,String> p,String key,int fallback){try{return Integer.parseInt(p.get(key));}catch(Exception e){return fallback;}}
    float[] predict(String name,int c,int s,int a,int g){
        Style st=styles.get(name);if(st==null||Math.abs(c)>3||Math.abs(s)>3||Math.abs(a)>7||Math.abs(g)>7)throw new IllegalArgumentException("Outside calibration range");
        if(!st.saturationActive&&s!=0)throw new IllegalArgumentException("Saturation is inactive for "+name);
        float[] out=new float[72],cs=new float[72],features=new float[6];contrastSaturation(st,c,s,cs);features(c,s,a,g,features);
        for(int k=0;k<72;k++)out[k]=value(st,cs,k,a,g,features);return out;
    }
    private static void contrastSaturation(Style st,int c,int s,float[] out){
        for(int k=0;k<72;k++)out[k]=st.contrast[c+3][k]+st.saturation[s+3][k]-st.centre[k]-2*st.wbBase[k];
    }
    private static void features(int c,int s,int a,int g,float[] out){
        out[0]=c*s/9f;out[1]=c*a/21f;out[2]=c*g/21f;out[3]=s*a/21f;out[4]=s*g/21f;out[5]=a*g/49f;
    }
    private static float value(Style st,float[] cs,int k,int a,int g,float[] features){
        float v=clip(cs[k]+st.ab[a+7][k]+st.gm[g+7][k]);
        if(st.interactions!=null){for(int i=0;i<6;i++)v+=features[i]*st.interactions[i][k];v=clip(v);}return v;
    }
    int[] baselineColours(Map<String,String> p){
        String name=p.get("color-mode");if(!styles.containsKey(name))throw new IllegalArgumentException("Current Creative Style is not calibrated");
        int[] v=new int[4];for(int i=0;i<4;i++){v[i]=i==1&&!styles.get(name).saturationActive?0:number(p,AXES[i],99);if(Math.abs(v[i])>(i<2?3:7))throw new IllegalArgumentException("Current "+AXES[i]+" is outside calibration");}
        float[] samples=predict(name,v[0],v[1],v[2],v[3]);int[] rgb=new int[24];
        for(int i=0;i<24;i++)rgb[i]=0xff000000|(Math.round(samples[i*3]*255)<<16)|(Math.round(samples[i*3+1]*255)<<8)|Math.round(samples[i*3+2]*255);return rgb;
    }
    List<Fit> fit(int[] target,Map<String,String> capabilities){
        if(target.length!=24)throw new IllegalArgumentException("Expected 24 target colours");
        List<Fit> fits=new ArrayList<Fit>();Set<String> supported=new HashSet<String>(Arrays.asList(value(capabilities,"color-mode-values").split(",")));
        float[] goal=new float[72];for(int i=0;i<24;i++)for(int j=0;j<3;j++)goal[3*i+j]=((target[i]>>(16-8*j))&255)/255f;
        for(Map.Entry<String,Style> entry:styles.entrySet()){
            if(!supported.contains(entry.getKey()))continue;Style st=entry.getValue();
            int[] low=new int[4],high=new int[4];boolean available=true;
            for(int i=0;i<4;i++){
                if(i==1&&!st.saturationActive){low[i]=high[i]=0;continue;}
                int limit=i<2?3:7;String key=AXES[i];int current=number(capabilities,key,0);
                // Missing bounds mean keep the control fixed, not assume a writable range.
                low[i]=Math.max(-limit,number(capabilities,"min-"+key,current));high[i]=Math.min(limit,number(capabilities,"max-"+key,current));
                if(capabilities.get(key)==null){available=false;break;}
            }
            if(!available)continue;
            double best=Double.POSITIVE_INFINITY;int[] selected=null;float[] cs=new float[72],features=new float[6];
            for(int c=low[0];c<=high[0];c++)for(int s=low[1];s<=high[1];s++){
                contrastSaturation(st,c,s,cs);
                for(int a=low[2];a<=high[2];a++)for(int g=low[3];g<=high[3];g++){
                    features(c,s,a,g,features);double error=0;for(int k=0;k<72;k++){error+=Math.abs(value(st,cs,k,a,g,features)-goal[k]);if(error>=best)break;}
                    if(error<best){best=error;selected=new int[]{c,s,a,g};}
                }
            }
            if(selected!=null){float[] actual=predict(entry.getKey(),selected[0],selected[1],selected[2],selected[3]);double[] errors=new double[72];
                for(int k=0;k<72;k++)errors[k]=Math.abs(actual[k]-goal[k])*255;Arrays.sort(errors);
                fits.add(new Fit(entry.getKey(),selected,best*255/72,errors[67]+.45*(errors[68]-errors[67]),st.saturationActive));}
        }
        return fits;
    }
    static String value(Map<String,String> p,String key){String v=p.get(key);return v==null?"":v;}
}
