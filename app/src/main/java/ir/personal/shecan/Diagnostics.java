package ir.personal.shecan;

import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import org.json.JSONArray;
import org.json.JSONObject;

/** Explicit export only. Allowlisted fields, never raw errors, URLs, credentials or IPs. */
final class Diagnostics {
    private Diagnostics() {}
    static String create(Context c) {
        StateHub h=StateHub.get(c);
        PowerManager p=c.getSystemService(PowerManager.class);
        try {
            JSONObject j=new JSONObject();
            j.put("schema",1); j.put("app_version",BuildConfig.VERSION_NAME);
            j.put("package",c.getPackageName()); j.put("api",Build.VERSION.SDK_INT);
            j.put("target_sdk",c.getApplicationInfo().targetSdkVersion);
            j.put("export_wall_ms",System.currentTimeMillis());
            j.put("configured",Store.configured(c)); j.put("requested_enabled",Store.enabled(c));
            j.put("work_managed",true); j.put("phase",h.phase.name());
            j.put("last_success_wall_ms",h.lastSuccessWall); j.put("next_attempt_wall_ms",h.nextAttemptWall);
            j.put("session_attempts",h.attempts); j.put("session_successes",h.successes);
            j.put("session_network_changes",h.changes); j.put("session_discarded_replies",h.discarded);
            j.put("consecutive_failures",h.failures); j.put("last_http_code",h.httpCode);
            j.put("network_kind",h.transport); j.put("pause_on_vpn",Store.pauseVpn(c));
            j.put("resume_after_boot",Store.autoStart(c)); j.put("refresh_on_unlock",Store.unlockRefresh(c));
            j.put("periodic_network_polling",false); j.put("wake_lock_used",false); j.put("permanent_foreground_service",false); j.put("workmanager_one_shot",true);
            j.put("device_idle",p.isDeviceIdleMode()); j.put("light_idle",p.isDeviceLightIdleMode());
            j.put("power_save",p.isPowerSaveMode());
            j.put("battery_optimization_exempt",p.isIgnoringBatteryOptimizations(c.getPackageName()));
            JSONArray events=new JSONArray(); for(String e:h.safeEvents()) events.put(e);
            j.put("safe_state_events",events);
            j.put("privacy","No credential, update URL, IP address, SSID, response body or exception text is exported.");
            return j.toString(2);
        } catch(Exception ignored) { return "{\"schema\":1,\"error\":\"diagnostics_unavailable\"}"; }
    }
}
