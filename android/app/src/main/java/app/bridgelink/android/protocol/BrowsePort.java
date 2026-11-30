package app.bridgelink.android.protocol;

/** The port Bonjour reports replaces the saved port. A missing port keeps the saved one. */
public final class BrowsePort {
    private BrowsePort() {}

    public static int use(int found, int saved) {
        return found > 0 ? found : saved;
    }
}
