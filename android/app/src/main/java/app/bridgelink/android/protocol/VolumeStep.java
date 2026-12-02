package app.bridgelink.android.protocol;

/** Volume numbers for the Remote page. Always 0 to 100. */
public final class VolumeStep {
    public static final int STEP = 10;

    private VolumeStep() {}

    /** A clean "0".."100", or null when the text is not a number. */
    public static String parse(String raw) {
        if (raw == null) return null;
        try {
            return Integer.toString(StageFour.clampVolume(Integer.parseInt(raw.trim())));
        } catch (NumberFormatException error) {
            return null;
        }
    }

    public static int nudge(String current, int delta) {
        String clean = parse(current);
        int now = clean == null ? 50 : Integer.parseInt(clean);
        return StageFour.clampVolume(now + delta);
    }
}
