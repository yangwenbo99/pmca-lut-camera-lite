package org.paulyang.capturetest;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcel;
import android.os.ResultReceiver;

/** Optional development-link cleanup before Sony's native exit protocol. */
final class Exit {
    interface Report {void event(String name,String detail);void failed(Exception error);}
    static void run(final Activity activity,Handler ui,final Report report){
        final String helper="org.hongen.sonydevconnect";
        try{
            try{activity.getPackageManager().getPackageInfo(helper,0);}
            catch(PackageManager.NameNotFoundException absent){finish(activity,report);return;}
            final boolean[] done={false};
            ResultReceiver receiver=new ResultReceiver(ui){protected void onReceiveResult(int code,Bundle data){
                if(done[0])return;done[0]=true;
                if(code!=Activity.RESULT_OK){report.failed(new IllegalStateException("Development link cleanup failed"));return;}
                try{finish(activity,report);}catch(Exception e){report.failed(e);}
            }};
            // Sony's old Parcel must carry the platform class, not this subclass.
            Parcel parcel=Parcel.obtain();ResultReceiver remote;
            try{receiver.writeToParcel(parcel,0);parcel.setDataPosition(0);remote=ResultReceiver.CREATOR.createFromParcel(parcel);}
            finally{parcel.recycle();}
            Intent prepare=new Intent("org.hongen.sonydevconnect.PREPARE_CAMERA_EXIT");
            prepare.setComponent(new ComponentName(helper,helper+".PrepareExitService"));prepare.putExtra("result",remote);
            if(activity.startService(prepare)==null)throw new IllegalStateException("Development link exit service unavailable");
            ui.postDelayed(new Runnable(){public void run(){if(!done[0]){done[0]=true;report.failed(new IllegalStateException("Development link cleanup timed out"));}}},15000);
        }catch(Exception e){report.failed(e);}
    }
    private static void finish(Activity activity,Report report)throws Exception{
        Class<?> type=Class.forName("android.app.DAConnectionManager");
        Object manager=type.getConstructor(android.content.Context.class).newInstance(activity);
        report.event("native_exit","");type.getMethod("finish").invoke(manager);
        activity.finish();
    }
}
