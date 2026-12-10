package ir.personal.shecan;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;
import ir.personal.shecan.core.Reply;
import ir.personal.shecan.core.UpdateEngine;

/** Private preferences contain flags, encrypted credential, and timing only; never raw IPs. */
final class Store {
    private Store() {}
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static boolean enabled(Context c) { return prefs(c).getBoolean("enabled",false); }
    static synchronized boolean setEnabled(Context c, boolean v) {
        return prefs(c).edit().putBoolean("enabled",v)
            .putLong("worker_generation",generation(c)+1).commit();
    }
    static long generation(Context c) { return prefs(c).getLong("worker_generation",0); }
    static synchronized boolean saveCredential(Context c, String encrypted) {
        return prefs(c).edit().putString("encrypted_url_v1",encrypted)
            .putLong("worker_generation",generation(c)+1).remove("last_success_wall")
            .putString("worker_phase","STARTING").commit();
    }
    static synchronized boolean clearCredential(Context c) {
        return prefs(c).edit().remove("encrypted_url_v1").remove("last_success_wall")
            .putLong("worker_generation",generation(c)+1).commit();
    }
    static boolean configured(Context c) { return prefs(c).contains("encrypted_url_v1"); }
    static boolean autoStart(Context c) { return prefs(c).getBoolean("auto_start",true); }
    static boolean pauseVpn(Context c) { return prefs(c).getBoolean("pause_vpn",true); }
    static boolean unlockRefresh(Context c) { return prefs(c).getBoolean("unlock_refresh",true); }
    static boolean options(Context c, boolean boot, boolean vpn, boolean unlock) {
        return prefs(c).edit().putBoolean("auto_start",boot).putBoolean("pause_vpn",vpn)
                .putBoolean("unlock_refresh",unlock).commit();
    }
    private static int boot(Context c) {
        return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
    }
    private static long remaining(Context c, String prefix) {
        SharedPreferences p=prefs(c);
        int currentBoot=boot(c);
        long until;
        long now;
        if (currentBoot >= 0 && p.getInt(prefix+"_boot",-2)==currentBoot) {
            until=p.getLong(prefix+"_elapsed",0); now=SystemClock.elapsedRealtime();
        } else {
            until=p.getLong(prefix+"_wall",0); now=System.currentTimeMillis();
        }
        return until > now ? until-now : 0;
    }
    static synchronized long delayRemaining(Context c) {
        return Math.max(remaining(c,"server_limit"), remaining(c,"request_limit"));
    }
    private static void setLimit(Context c, String prefix, long delay) {
        boolean ok=prefs(c).edit()
            .putLong(prefix+"_elapsed",Reply.addSaturated(SystemClock.elapsedRealtime(),delay))
            .putLong(prefix+"_wall",Reply.addSaturated(System.currentTimeMillis(),delay))
            .putInt(prefix+"_boot",boot(c)).commit();
        if (!ok) throw new IllegalStateException("Could not persist request limit");
    }
    /** Run on the network worker, atomically before opening any authenticated connection. */
    static synchronized long reserveRequest(Context c) {
        long delay=delayRemaining(c);
        if (delay > 0) return delay;
        setLimit(c,"request_limit",UpdateEngine.MIN_GAP_MS);
        return 0;
    }
    static synchronized void serverLimit(Context c, long delay) {
        if (delay > remaining(c,"server_limit")) setLimit(c,"server_limit",delay);
    }
    static void recordSuccess(Context c, long wall) {
        prefs(c).edit().putLong("last_success_wall",wall).apply();
    }
    static long historicalSuccess(Context c) { return prefs(c).getLong("last_success_wall",0); }
}
