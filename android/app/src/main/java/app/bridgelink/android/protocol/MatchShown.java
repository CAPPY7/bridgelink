package app.bridgelink.android.protocol;

/** True while a match code is on the phone screen, so "Codes match" is only offered then (1.3.4, L2). */
public final class MatchShown {
    private MatchShown() {
    }

    public static boolean on(String matchCode, boolean linked) {
        return !linked && matchCode != null && !matchCode.trim().isEmpty();
    }

    /** For a status line that the link service sent. */
    public static boolean fromStatus(String status, boolean linked) {
        return !linked && status != null && status.startsWith("Match code ");
    }
}
