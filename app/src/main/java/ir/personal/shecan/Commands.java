package ir.personal.shecan;

import android.content.Context;
import ir.personal.shecan.core.UpdateEngine;

/** User commands persist desired state and enqueue one unique, bounded job. */
final class Commands {
    private Commands() {}
    private static long revision;
    static long revision() { return revision; }
    static boolean enable(Context c) {
        if(!Store.configured(c) || !Store.setEnabled(c,true)) return false;
        revision++; StateHub h=StateHub.get(c); h.requestStart();
        NetworkEvents.INSTANCE.enqueue(c,"enable",true); return true;
    }
    static boolean reload(Context c) { return enable(c); }
    static boolean update(Context c) {
        if(!Store.enabled(c) || !Store.configured(c)) return false;
        NetworkEvents.INSTANCE.enqueue(c,"manual",true); return true;
    }
    static boolean disable(Context c) {
        if(!Store.setEnabled(c,false)) return false;
        revision++; NetworkEvents.INSTANCE.cancel(c);
        StateHub.get(c).external(UpdateEngine.Phase.DISABLED);
        StateHub.get(c).alive=false; StateHub.get(c).starting=false; StateHub.get(c).refresh();
        return true;
    }
}
