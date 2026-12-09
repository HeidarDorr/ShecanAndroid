package ir.personal.shecan;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i) {
        String a=i.getAction();
        if(!Store.enabled(c)||!Store.configured(c)) return;
        if(Intent.ACTION_BOOT_COMPLETED.equals(a)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            if(Store.autoStart(c)) Commands.enable(c);
        } else if(Intent.ACTION_USER_PRESENT.equals(a) && Store.unlockRefresh(c)) {
            long last=Store.prefs(c).getLong("worker_attempt_wall",0);
            if(last==0 || System.currentTimeMillis()-last>=15L*60*1000) Commands.update(c);
        }
    }
}
