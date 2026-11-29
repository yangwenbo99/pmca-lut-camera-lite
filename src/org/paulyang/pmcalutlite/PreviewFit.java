package org.paulyang.pmcalutlite;

import java.util.*;

/** Processing-worker results; all scores are encoded RGB8 channel errors. */
final class PreviewFit {
    final List<StylePreview.Fit> styles=new ArrayList<StylePreview.Fit>();
    NativePreviewProfile matrix;
    String cacheError="";
    String styleError="No supported calibrated style",matrixError="Matrix/gamma unavailable",source="A7 II default";
    boolean supports(int mode){return mode==0||mode==1&&!styles.isEmpty()||mode==2&&matrix!=null;}
    static String error(double mae,double p95){return String.format(Locale.US,"MAE %.1f / p95 %.1f",mae,p95);}
}
