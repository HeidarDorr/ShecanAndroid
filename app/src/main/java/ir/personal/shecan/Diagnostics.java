package ir.personal.shecan;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;
import org.json.JSONArray;
import org.json.JSONObject;

/** Explicit export only. Fixed categories, no raw response, URL, credential or address. */
final class Diagnostics {
    private Diagnostics() {}
    static String create(Context c) {
        StateHub h=StateHub.get(c);
        h.refresh();
        SharedPreferences s=Store.prefs(c);
        PowerManager p=c.getSystemService(PowerManager.class);
        try {
            JSONObject j=new JSONObject();
            j.put("schema",2); j.put("app_version",BuildConfig.VERSION_NAME);
            j.put("package",c.getPackageName()); j.put("api",Build.VERSION.SDK_INT);
            j.put("target_sdk",c.getApplicationInfo().targetSdkVersion);
            j.put("export_wall_ms",System.currentTimeMillis());
            j.put("configured",Store.configured(c)); j.put("requested_enabled",Store.enabled(c));
            j.put("work_managed",true); j.put("phase",h.phase.name());
            // Disable changes current phase, but must not erase the last request's diagnosis.
            j.put("last_worker_phase",s.getString("worker_phase","NOT_INSPECTED"));
            j.put("last_attempt_wall_ms",s.getLong("worker_attempt_wall",0));
            j.put("last_result_wall_ms",s.getLong("worker_updated_wall",0));
            j.put("last_success_wall_ms",h.lastSuccessWall); j.put("next_attempt_wall_ms",h.nextAttemptWall);
            j.put("counter_scope","since_install_or_data_clear");
            j.put("total_attempts",h.attempts); j.put("total_successes",h.successes);
            j.put("total_discarded_replies",h.discarded);
            j.put("consecutive_failures",h.failures); j.put("last_http_code",h.httpCode);
            j.put("last_result",s.getString("worker_result","NOT_INSPECTED"));
            j.put("last_error_category",s.getString("worker_error","NOT_INSPECTED"));
            j.put("last_response_shape",s.getString("worker_response_shape","NOT_INSPECTED"));
            j.put("last_content_type_category",s.getString("worker_media","UNSPECIFIED"));
            j.put("last_response_bytes",s.getInt("worker_body_bytes",-1));
            j.put("network_kind_at_last_worker",h.transport);
            j.put("pause_on_vpn",Store.pauseVpn(c)); j.put("resume_after_boot",Store.autoStart(c));
            j.put("refresh_on_unlock",Store.unlockRefresh(c));
            j.put("periodic_network_polling",false); j.put("application_managed_wake_lock",false);
            j.put("scheduler_may_use_bounded_wake_locks",true);
            j.put("permanent_foreground_service",false); j.put("workmanager_one_shot",true);
            j.put("device_idle",p.isDeviceIdleMode()); j.put("light_idle",p.isDeviceLightIdleMode());
            j.put("power_save",p.isPowerSaveMode());
            j.put("battery_optimization_exempt",p.isIgnoringBatteryOptimizations(c.getPackageName()));
            JSONArray events=new JSONArray(); for(String e:h.safeEvents()) events.put(e);
            j.put("safe_state_events",events);
            JSONArray workerEvents=new JSONArray();
            for(String e:s.getString("worker_safe_events","").split("\n")) if(!e.isEmpty()) workerEvents.put(e);
            j.put("worker_result_history",workerEvents);
            j.put("privacy","No credential, update URL, IP address, SSID, raw response/header or exception text is exported.");
            return j.toString(2);
        } catch(Exception ignored) { return "{\"schema\":2,\"error\":\"diagnostics_unavailable\"}"; }
    }
}
