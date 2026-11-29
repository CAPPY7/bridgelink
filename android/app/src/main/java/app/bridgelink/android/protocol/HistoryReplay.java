package app.bridgelink.android.protocol;

/** Opening or sending a history row again needs the file to still be on the phone. */
public final class HistoryReplay {
    public static final String GONE = "This file is no longer on the phone.";

    private HistoryReplay() {}

    public static String blocked(String kind, String body, boolean exists) {
        if (!"file".equals(kind)) return null;
        if (body == null || body.isEmpty() || !exists) return GONE;
        return null;
    }
}
