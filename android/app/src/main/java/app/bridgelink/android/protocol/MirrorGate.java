package app.bridgelink.android.protocol;

/**
 * The one live screen share. Phone control is allowed only while a session owns this gate.
 * The gate closes the moment sharing stops on the phone (status-bar Stop, system stop, encoder death),
 * before the service finishes tearing down. A late stop from an older session cannot close a newer one.
 */
public final class MirrorGate {
    private static final Object LOCK = new Object();
    private static Object owner;

    private MirrorGate() {}

    public static void begin(Object session) {
        if (session == null) return;
        synchronized (LOCK) {
            owner = session;
        }
    }

    /** Close the gate only if this session still owns it. */
    public static boolean end(Object session) {
        synchronized (LOCK) {
            if (session == null || owner != session) return false;
            owner = null;
            return true;
        }
    }

    public static boolean active() {
        synchronized (LOCK) {
            return owner != null;
        }
    }

    public static boolean owns(Object session) {
        synchronized (LOCK) {
            return session != null && owner == session;
        }
    }
}
