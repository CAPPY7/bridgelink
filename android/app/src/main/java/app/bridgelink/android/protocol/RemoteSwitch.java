package app.bridgelink.android.protocol;

/** The other device may turn a switch off. Turning it on stays on this device. */
public final class RemoteSwitch {
    public static final String ONLY_HERE = "Turn this on from the phone.";

    private RemoteSwitch() {}

    public static boolean allowOn(boolean turningOn) {
        return !turningOn;
    }
}
