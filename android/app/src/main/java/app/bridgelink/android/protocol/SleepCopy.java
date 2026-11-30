package app.bridgelink.android.protocol;

/** What the phone says when the Mac is asleep, locked, or not answering a saved link. */
public final class SleepCopy {
    public static final String ASLEEP =
            "The Mac is asleep or locked. BridgeLink reconnects by itself when it wakes.";

    private SleepCopy() {}

    public static boolean useAsleepText(boolean sawSleep, boolean tokenSaved, LinkFailure.Kind kind) {
        if (sawSleep) return true;
        if (!tokenSaved || kind == null) return false;
        return kind == LinkFailure.Kind.REFUSED || kind == LinkFailure.Kind.TIMEOUT;
    }

    /** mac_sleep sticks until mac_awake, a successful pair, or a hello that was accepted. */
    public static boolean stillAsleep(String type, boolean wasAsleep) {
        if ("mac_sleep".equals(type)) return true;
        if ("mac_awake".equals(type) || "paired".equals(type) || "hello_ok".equals(type)) return false;
        return wasAsleep;
    }
}
