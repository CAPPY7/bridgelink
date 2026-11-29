package app.bridgelink.android.protocol;

/** The mic reader stops as soon as the camera session stops or the recorder is gone. */
public final class MicGuard {
    private MicGuard() {}

    public static boolean read(boolean running, boolean recorderOpen) {
        return running && recorderOpen;
    }
}
