package ir.personal.shecan;

import android.content.Context;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import ir.personal.shecan.core.UpdateEngine;

/** One process, one state source. UI, tile and notification subscribe, never poll. */
final class StateHub {
    interface Listener { void changed(); }
    private static StateHub instance;
    static StateHub get(Context c) {
        if(instance==null) instance=new StateHub(c.getApplicationContext());
        return instance;
    }
    final Context app;
    private final List<Listener> listeners=new ArrayList<>();
    private final ArrayDeque<String> events=new ArrayDeque<>();
    boolean alive, starting;
    UpdateEngine.Phase phase;
    long lastSuccessWall, nextAttemptWall, attempts, successes, changes, discarded;
    int httpCode, failures;
    String transport="نامشخص";
    private StateHub(Context c) {
        app=c; phase=Store.enabled(c)?phaseFromStored(c):UpdateEngine.Phase.DISABLED;
        alive=Store.enabled(c); starting=false;
        lastSuccessWall=Store.historicalSuccess(c);
    }
    private static UpdateEngine.Phase phaseFromStored(Context c) {
        String p=Store.prefs(c).getString("worker_phase", "STOPPED");
        if ("RETRYING".equals(p)) return UpdateEngine.Phase.RETRY_WAIT;
        try { return UpdateEngine.Phase.valueOf(p); } catch(Exception ignored) { return UpdateEngine.Phase.STOPPED; }
    }
    private static void main() {
        if(Looper.myLooper()!=Looper.getMainLooper()) throw new IllegalStateException("State must change on main looper");
    }
    void add(Listener l) { main(); if(!listeners.contains(l)) listeners.add(l); }
    void remove(Listener l) { main(); listeners.remove(l); }
    boolean toggleOn() { return Store.enabled(app); }
    void requestStart() {
        main();
        if(!alive) { starting=true; external(UpdateEngine.Phase.STARTING); }
    }
    void begin() {
        main(); starting=false; alive=true; attempts=successes=changes=discarded=0; httpCode=failures=0;
        nextAttemptWall=0; external(UpdateEngine.Phase.STARTING);
    }
    void publish(UpdateEngine.Snapshot s) {
        main();
        if(s.successes>successes && s.lastSuccess>=0) {
            lastSuccessWall=System.currentTimeMillis(); Store.recordSuccess(app,lastSuccessWall);
        }
        attempts=s.attempts; successes=s.successes; changes=s.changes; discarded=s.discarded;
        failures=s.failures; httpCode=s.httpCode;
        nextAttemptWall=s.nextAttempt>0 ? ir.personal.shecan.core.Reply.addSaturated(
            System.currentTimeMillis(),Math.max(0,s.nextAttempt-SystemClock.elapsedRealtime())) : 0;
        external(s.phase);
    }
    void external(UpdateEngine.Phase p) {
        main();
        if(phase!=p) {
            events.addLast(System.currentTimeMillis()+" "+p.name());
            while(events.size()>60) events.removeFirst();
        }
        phase=p; notifyListeners();
    }
    void end(UpdateEngine.Phase reason) {
        main(); starting=false; alive=false; nextAttemptWall=0;
        external(!Store.enabled(app)?UpdateEngine.Phase.DISABLED:reason);
    }
    void refresh() {
        main();
        android.content.SharedPreferences p=Store.prefs(app);
        lastSuccessWall=Store.historicalSuccess(app);
        attempts=p.getLong("worker_attempts",0); successes=p.getLong("worker_successes",0);
        httpCode=p.getInt("worker_http",0); failures=p.getInt("worker_failures",0);
        discarded=p.getLong("worker_discarded",0);
        nextAttemptWall=Store.enabled(app)?p.getLong("worker_next_wall",0):0;
        transport=p.getString("worker_network","نامشخص");
        alive=Store.enabled(app); starting=false;
        external(alive?phaseFromStored(app):UpdateEngine.Phase.DISABLED);
    }
    void setTransport(String value) {
        main(); if(!transport.equals(value)) { transport=value; notifyListeners(); }
    }
    private void notifyListeners() { for(Listener l: new ArrayList<>(listeners)) l.changed(); }
    String[] safeEvents() { return events.toArray(new String[0]); }
}
