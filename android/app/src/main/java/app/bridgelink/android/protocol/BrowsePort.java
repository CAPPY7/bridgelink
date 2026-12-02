package app.bridgelink.android.protocol;

/** The port Bonjour reports replaces the saved port. A missing port keeps the saved one. */
public final class BrowsePort {
    private BrowsePort() {}

    public static int use(int found, int saved) {
        return found > 0 ? found : saved;
    }

    /** A linked phone ignores a Bonjour answer for the address it already uses. A moved Mac still reconnects. */
    public static boolean reconnectAfterFound(boolean linked, boolean sameAddress) {
        return !(linked && sameAddress);
    }
}
