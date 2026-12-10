package ir.personal.shecan.core;

import java.util.Objects;

/** Single-threaded deterministic reducer. All times are elapsed realtime, not wall time.
 * No threads, Android calls, periodic tasks, or network access live in this class. */
public final class UpdateEngine {
    public static final long MIN_GAP_MS = 30_000;
    public static final long DEBOUNCE_MS = 1_500;
    public static final long UNLOCK_REFRESH_MS = 15 * 60_000;
    private static final long[] RETRY_MS = {30_000, 120_000, 600_000};
    public enum Gate { READY, NO_NETWORK, VPN, CAPTIVE, BLOCKED, IDLE }
    public enum Phase { DISABLED, STARTING, NO_NETWORK, VPN_PAUSED, CAPTIVE, BLOCKED,
        SLEEPING, WAITING, UPDATING, CONFIRMED, RETRY_WAIT, RETRY_EXHAUSTED, AUTH_ERROR,
        CONFIG_ERROR, MONITOR_ERROR, RESPONSE_ERROR, STOPPED }
    public interface Port {
        void publish(Snapshot snapshot);
        void scheduleAt(long elapsedDeadline);
        void cancelSchedule();
        void fetch(long ticket, String networkKey);
    }
    public static final class Snapshot {
        public final boolean enabled;
        public final Phase phase;
        public final long lastSuccess, nextAttempt, attempts, successes, changes, discarded;
        public final int failures, httpCode;
        Snapshot(boolean en, Phase p, long last, long next, long a, long ok, long c, long d, int f, int h) {
            enabled=en; phase=p; lastSuccess=last; nextAttempt=next;
            attempts=a; successes=ok; changes=c; discarded=d; failures=f; httpCode=h;
        }
    }
    private final Port port;
    private boolean enabled, dirty, inFlight, authError;
    private Gate gate = Gate.NO_NETWORK;
    private String key = "";
    private long generation, activeGeneration, nextTicket, activeTicket;
    private long settleAt, retryAt, notBefore, scheduledAt, lastStart = -1, lastSuccess = -1;
    private long attempts, successes, changes, discarded;
    private int failures, httpCode;
    private Phase lastPhase;
    private String lastPublished = "";
    public UpdateEngine(Port port, long initialNotBefore) {
        this.port = Objects.requireNonNull(port); this.notBefore = Math.max(0, initialNotBefore);
    }
    public void enable(long now) {
        if (enabled) return;
        enabled=true; dirty=true; authError=false; failures=0; generation++;
        settleAt=now; retryAt=0; plan(now);
    }
    public void disable(long now) {
        enabled=false; dirty=false; generation++; cancel(); emit(Phase.DISABLED, 0);
    }
    public void network(String newKey, Gate newGate, long now) {
        newKey = newKey == null ? "" : newKey;
        if (!newKey.equals(key)) {
            key=newKey; generation++; changes++; dirty=true; failures=0;
            retryAt=0; settleAt=Reply.addSaturated(now, DEBOUNCE_MS);
        }
        if (gate != newGate) {
            // Readiness transitions invalidate in-flight replies, but not confirmed history.
            generation++;
            if (inFlight) dirty=true;
            if (gate == Gate.NO_NETWORK || newGate == Gate.NO_NETWORK) dirty=true;
            gate=newGate;
        }
        plan(now);
    }
    public void manual(long now) {
        if (!enabled || inFlight) return;
        dirty=true; authError=false; failures=0; retryAt=0; settleAt=now; generation++;
        plan(now); // User actions do not bypass the minimum gap or Retry-After.
    }
    public void userPresent(long now) {
        if (!enabled || authError || inFlight) return;
        if (lastStart >= 0 && now - lastStart < UNLOCK_REFRESH_MS) return;
        if (lastSuccess < 0 || now - lastSuccess >= UNLOCK_REFRESH_MS) {
            dirty=true; failures=0; retryAt=0; settleAt=now;
        }
        plan(now);
    }
    public void tick(long now) { scheduledAt=0; plan(now); }
    public void complete(long ticket, Reply reply, long now) {
        if (!inFlight || ticket != activeTicket) return;
        inFlight=false;
        if (reply.retryAfterMs > 0) notBefore=Math.max(notBefore, Reply.addSaturated(now, reply.retryAfterMs));
        if (!enabled || activeGeneration != generation) {
            discarded++; plan(now); return;
        }
        httpCode=reply.httpCode;
        if (reply.kind == Reply.Kind.SUCCESS) {
            dirty=false; failures=0; retryAt=0; lastSuccess=now; successes++;
        } else if (reply.kind == Reply.Kind.AUTH_ERROR) {
            dirty=true; authError=true;
        } else if (reply.kind != Reply.Kind.CANCELLED) {
            dirty=true; failures++;
            if (failures <= RETRY_MS.length) retryAt=Reply.addSaturated(now, RETRY_MS[failures-1]);
        }
        plan(now);
    }
    private void plan(long now) {
        if (!enabled) { cancel(); emit(Phase.DISABLED,0); return; }
        if (gate != Gate.READY) {
            cancel();
            Phase p = switch (gate) {
                case VPN -> Phase.VPN_PAUSED; case CAPTIVE -> Phase.CAPTIVE;
                case BLOCKED -> Phase.BLOCKED; case IDLE -> Phase.SLEEPING;
                default -> Phase.NO_NETWORK;
            };
            emit(p,0); return;
        }
        if (authError) { cancel(); emit(Phase.AUTH_ERROR,0); return; }
        if (inFlight) { cancel(); emit(Phase.UPDATING,0); return; }
        if (!dirty) { cancel(); emit(Phase.CONFIRMED,0); return; }
        if (failures > RETRY_MS.length) { cancel(); emit(Phase.RETRY_EXHAUSTED,0); return; }
        long due=Math.max(Math.max(settleAt,retryAt),notBefore);
        if (lastStart >= 0) due=Math.max(due, Reply.addSaturated(lastStart, MIN_GAP_MS));
        if (due > now) {
            if (scheduledAt != due) { cancel(); scheduledAt=due; port.scheduleAt(due); }
            emit(failures > 0 || notBefore > now ? Phase.RETRY_WAIT : Phase.WAITING, due);
            return;
        }
        cancel(); inFlight=true; activeTicket=++nextTicket; activeGeneration=generation;
        lastStart=now; attempts++;
        emit(Phase.UPDATING,0);
        port.fetch(activeTicket,key);
    }
    private void cancel() {
        if (scheduledAt != 0) { scheduledAt=0; port.cancelSchedule(); }
    }
    private void emit(Phase phase, long next) {
        lastPhase=phase;
        String signature=enabled+":"+phase+":"+lastSuccess+":"+next+":"+attempts+":"+successes
                +":"+changes+":"+discarded+":"+failures+":"+httpCode;
        if (signature.equals(lastPublished)) return;
        lastPublished=signature;
        port.publish(new Snapshot(enabled,phase,lastSuccess,next,attempts,successes,changes,discarded,failures,httpCode));
    }
    public Phase phase() { return lastPhase; }
    public boolean busy() { return inFlight; }
}
