package app.bridgelink.android.protocol;

import java.util.Locale;

/** Speed and time left for a file send. LinkDesk and the Mac use the same rules. */
public final class TransferMath {
    private TransferMath() {}

    public static int percent(long sent, long total) {
        if (total <= 0) return 0;
        long value = (sent * 100L) / total;
        if (value > 100) return 100;
        if (value < 0) return 0;
        return (int) value;
    }

    public static String speed(long sent, long elapsedMs) {
        if (elapsedMs <= 0 || sent < 0) return "";
        double perSec = sent / (elapsedMs / 1000.0);
        if (perSec >= 1_000_000) return String.format(Locale.US, "%.1f MB/s", perSec / 1_000_000.0);
        if (perSec >= 1_000) return String.format(Locale.US, "%.0f KB/s", perSec / 1_000.0);
        return String.format(Locale.US, "%.0f B/s", perSec);
    }

    public static String left(long sent, long total, long elapsedMs) {
        if (total <= 0 || elapsedMs <= 0) return "";
        if (sent >= total) return "0 s left";
        if (sent <= 0) return "";
        double rate = sent / (elapsedMs / 1000.0);
        if (rate <= 0) return "";
        int seconds = (int) Math.round((total - sent) / rate);
        if (seconds >= 90) return Math.max(1, seconds / 60) + " min left";
        return Math.max(1, seconds) + " s left";
    }

    public static String size(long sent, long total) {
        if (total <= 0) return "";
        return bytes(sent) + " of " + bytes(total);
    }

    /** "12.0 MB of 40.0 MB · 28.0 MB left" (round feedback2: how much is still to go). */
    public static String amount(long sent, long total) {
        if (total <= 0) return "";
        return size(sent, total) + " · " + bytes(Math.max(0, total - sent)) + " left";
    }

    public static String detail(int percent, String speed, String left) {
        StringBuilder out = new StringBuilder();
        out.append(percent).append('%');
        if (speed != null && !speed.isEmpty()) out.append(" · ").append(speed);
        if (left != null && !left.isEmpty()) out.append(" · ").append(left);
        return out.toString();
    }

    private static String bytes(long value) {
        double n = Math.max(0, value);
        if (n >= 1_000_000) return String.format(Locale.US, "%.1f MB", n / 1_000_000.0);
        if (n >= 1_000) return String.format(Locale.US, "%.0f KB", n / 1_000.0);
        return ((long) n) + " B";
    }
}
