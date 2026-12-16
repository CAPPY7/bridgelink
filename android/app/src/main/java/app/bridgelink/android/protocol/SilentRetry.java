package app.bridgelink.android.protocol;

/**
 * Counts reconnects where the Mac closed the link without answering (1.3.4, L4).
 * While pairing is closed the Mac never replies to a phone it does not know (the 1.3.3 rule).
 * After a few such tries the phone shows a local hint. It keeps reconnecting.
 */
public final class SilentRetry {
    public static final int HINT_AFTER = 3;
    public static final String HINT =
            "Can't reach your Mac. If the Mac app was reset or this phone was removed, press Pair new phone on the Mac and pair again.";

    private int silent;

    private SilentRetry() {
    }

    public static SilentRetry create() {
        return new SilentRetry();
    }

    /** One connection ended. answered: the Mac sent at least one message. paired: this try got paired. */
    public void ended(boolean helloSentWithToken, boolean answered, boolean paired) {
        if (paired || answered) {
            silent = 0;
        } else if (helloSentWithToken) {
            silent += 1;
        }
    }

    public int count() {
        return silent;
    }

    public boolean showHint() {
        return silent >= HINT_AFTER;
    }

    public void reset() {
        silent = 0;
    }
}
