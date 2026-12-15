package app.bridgelink.android.protocol;

/** Decide before a foreground service is promoted, so a stop or a missing grant does not crash. */
public final class ServiceStart {
    private ServiceStart() {}

    public static boolean stopFirst(String action, String stopAction) {
        return action != null && action.equals(stopAction);
    }

    public static boolean hasPayload(boolean present) {
        return present;
    }

    /** The mic is used only when asked for and allowed. A refused mic no longer stops the camera (M5). */
    public static boolean micOn(boolean micNeeded, boolean micGranted) {
        return micNeeded && micGranted;
    }

    public static boolean cameraReady(boolean cameraGranted, boolean micNeeded, boolean micGranted) {
        return cameraGranted && (!micNeeded || micGranted);
    }
}
