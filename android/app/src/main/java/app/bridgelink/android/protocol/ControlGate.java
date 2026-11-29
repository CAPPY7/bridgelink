package app.bridgelink.android.protocol;

/** Mirror touches run only while the phone is paired, control is on, and a mirror is showing. */
public final class ControlGate {
    public static final String OFF = "Control is off on the phone.";

    private ControlGate() {}

    public static boolean allow(boolean paired, boolean controlOn, boolean mirrorActive) {
        return paired && controlOn && mirrorActive;
    }
}
