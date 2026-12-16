package app.bridgelink.android.protocol;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Words for the file card on the phone: which file, which way, and how far (round feedback2). */
public final class TransferWords {
    private TransferWords() {}

    private static final Pattern PROGRESS = Pattern.compile("^(Sending|Receiving) (.+) — (\\d{1,3})%$");

    public static String receiving(String name, int percent) {
        return "Receiving " + name + " — " + percent + "%";
    }

    public static String stopped(String name) {
        return name == null || name.isEmpty() ? "Stopped the file from the Mac" : "Stopped " + name + " from the Mac";
    }

    /** True for "Sending x — 40%" and "Receiving x — 40%": a live progress line. */
    public static boolean progress(String status) {
        return status != null && PROGRESS.matcher(status.trim()).matches();
    }

    /** "Sending report.pdf to the Mac" or "Receiving report.pdf from the Mac", or null for other lines. */
    public static String title(String status) {
        if (status == null) return null;
        Matcher match = PROGRESS.matcher(status.trim());
        if (!match.matches()) return null;
        String name = match.group(2);
        return "Sending".equals(match.group(1)) ? "Sending " + name + " to the Mac" : "Receiving " + name + " from the Mac";
    }

    /** The save screen's answers. */
    public static String savedTo(String name, String place) {
        return place == null || place.isEmpty() ? "Saved " + name : "Saved " + name + " in " + place;
    }

    public static String kept(String name) {
        return "Kept " + name + " in Downloads/BridgeLink";
    }

    public static String moveFailed(String name) {
        return "Could not save " + name + " there. It is still in Downloads/BridgeLink.";
    }
}
