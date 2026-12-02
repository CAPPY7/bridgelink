package app.bridgelink.android.protocol;

/** When opening the app should reconnect to the saved Mac by itself. */
public final class AutoConnect {
    private AutoConnect() {}

    /**
     * True when a Mac was paired before (host and token saved), the link is not up,
     * and the service is not already trying or stopped on a problem the user must fix.
     */
    public static boolean should(String host, String token, boolean linked, String phase) {
        if (linked) return false;
        if (host == null || host.trim().isEmpty()) return false;
        if (token == null || token.length() < 16) return false;
        String now = phase == null ? "" : phase;
        return !"CONNECTING".equals(now) && !"FATAL".equals(now) && !"PAIRED".equals(now);
    }
}
