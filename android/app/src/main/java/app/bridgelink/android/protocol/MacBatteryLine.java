package app.bridgelink.android.protocol;

/** The Mac battery text on the phone Home card. */
public final class MacBatteryLine {
    public static final String PREF = "macBattery";
    public static final String NONE = "—";

    private MacBatteryLine() {}

    public static String text(int level, boolean charging) {
        if (level < 0 || level > 100) return null;
        return charging ? level + "% charging" : level + "%";
    }

    /** Only a linked phone shows the saved value. Otherwise the number could be hours old. */
    public static String shown(boolean linked, String saved) {
        if (!linked || saved == null || saved.trim().isEmpty()) return NONE;
        return saved.trim();
    }
}
