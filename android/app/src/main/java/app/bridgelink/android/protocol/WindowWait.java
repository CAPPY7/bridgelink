package app.bridgelink.android.protocol;

/** A send stays ahead of a real ack. A missing ack is not treated as zero. */
public final class WindowWait {
    private WindowWait() {}

    public static boolean ready(long sent, long ack, long cap) {
        if (cap <= 0) return true;
        if (ack < 0) return sent < cap;
        return sent - ack < cap;
    }

    /** A count stored before this send started is stale and must be dropped. */
    public static boolean stale(long storedAt, long sendStarted) {
        return storedAt > 0 && storedAt < sendStarted;
    }
}
