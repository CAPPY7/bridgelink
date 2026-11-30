package app.bridgelink.android.protocol;

/** Same stop rule as the Mac. idleMin 0 never stops for idle. maxMin 0 never stops for time. */
public final class AutoStop {
    public enum Decision { KEEP, WARN, STOP_IDLE, STOP_MAX }

    private AutoStop() {}

    public static Decision decide(long nowMs, long startedMs, long lastUsedMs, int idleMin, int maxMin) {
        if (startedMs <= 0) return Decision.KEEP;
        Decision max = time(nowMs, startedMs, maxMin, Decision.STOP_MAX);
        long idleFrom = lastUsedMs > 0 ? lastUsedMs : startedMs;
        Decision idle = time(nowMs, idleFrom, idleMin, Decision.STOP_IDLE);
        if (max == Decision.STOP_MAX) return Decision.STOP_MAX;
        if (idle == Decision.STOP_IDLE) return Decision.STOP_IDLE;
        if (max == Decision.WARN || idle == Decision.WARN) return Decision.WARN;
        return Decision.KEEP;
    }

    private static Decision time(long nowMs, long fromMs, int minutes, Decision stop) {
        if (minutes <= 0 || fromMs <= 0) return Decision.KEEP;
        long left = fromMs + minutes * 60_000L - nowMs;
        if (left <= 0) return stop;
        if (left <= 60_000L) return Decision.WARN;
        return Decision.KEEP;
    }
}
