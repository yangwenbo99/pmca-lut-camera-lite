package org.paulyang.pmcalutlite;

import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

/** Explicit readable widget weight and absolute (never compounded) menu scaling. */
final class UiText {
    static void style(TextView view,int pixels){
        view.setTypeface(Typeface.DEFAULT,Typeface.BOLD);view.setTag(Integer.valueOf(pixels));
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX,pixels);
        if(view instanceof Button){
            view.setPadding(4,0,4,0);view.setIncludeFontPadding(false);
            view.setMinHeight(0);view.setMinimumHeight(0);view.setMinWidth(0);view.setMinimumWidth(0);
            view.setGravity(Gravity.CENTER);view.setSingleLine(true);view.setEllipsize(TextUtils.TruncateAt.END);
        }
    }
    static void scale(View view,int percent){
        if(view instanceof TextView&&view.getTag() instanceof Integer)
            ((TextView)view).setTextSize(TypedValue.COMPLEX_UNIT_PX,AppConfig.pixels((Integer)view.getTag(),percent));
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)scale(group.getChildAt(i),percent);}
    }
}
