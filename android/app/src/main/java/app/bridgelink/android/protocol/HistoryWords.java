package app.bridgelink.android.protocol;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Plain words for History rows. No "in" or "out" codes and no raw numbers on screen. */
public final class HistoryWords {
    private HistoryWords() {}

    public static String direction(String direction) {
        return "out".equals(direction) ? "Sent to the Mac" : "From the Mac";
    }

    public static String kind(String kind) {
        if (kind == null) return "Note";
        switch (kind) {
            case "file":
                return "File";
            case "link":
                return "Link";
            case "photo":
                return "Photo";
            case "scan":
                return "Scan";
            case "clip":
            case "clipboard":
                return "Clipboard";
            default:
                return "Note";
        }
    }

    public static String size(long bytes) {
        if (bytes <= 0) return "";
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.US, kb < 10 ? "%.1f KB" : "%.0f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, mb < 10 ? "%.1f MB" : "%.0f MB", mb);
        return String.format(Locale.US, "%.1f GB", mb / 1024.0);
    }

    /** "Just now", "5 min ago", "Today, 3:42 PM", "Yesterday, 9:10 PM". */
    public static String when(long at, long now, TimeZone zone) {
        if (at <= 0) return "";
        long delta = Math.max(0, now - at);
        if (delta < 60_000) return "Just now";
        if (delta < 3_600_000) return (delta / 60_000) + " min ago";
        SimpleDateFormat clock = new SimpleDateFormat("h:mm a", Locale.US);
        clock.setTimeZone(zone);
        String time = clock.format(new Date(at));
        Calendar then = Calendar.getInstance(zone, Locale.US);
        then.setTimeInMillis(at);
        Calendar today = Calendar.getInstance(zone, Locale.US);
        today.setTimeInMillis(now);
        if (sameDay(then, today)) return "Today, " + time;
        today.add(Calendar.DAY_OF_YEAR, -1);
        if (sameDay(then, today)) return "Yesterday, " + time;
        SimpleDateFormat day = new SimpleDateFormat("MMM d, h:mm a", Locale.US);
        day.setTimeZone(zone);
        return day.format(new Date(at));
    }

    /** "Done" is the normal case and is not shown. Anything else is a short capitalised word. */
    public static String status(String status) {
        if (status == null || status.isEmpty() || "done".equals(status)) return "";
        if ("failed".equals(status)) return "Failed";
        if ("cancelled".equals(status)) return "Cancelled";
        return Character.toUpperCase(status.charAt(0)) + status.substring(1);
    }

    /** The grey line under a row title, for example "Sent to the Mac · File · 1.2 MB · Today, 3:42 PM". */
    public static String subtitle(String kind, String direction, long size, long at, long now, TimeZone zone) {
        StringBuilder out = new StringBuilder(direction(direction)).append(" · ").append(kind(kind));
        String bytes = "file".equals(kind) || "photo".equals(kind) || "scan".equals(kind) ? size(size) : "";
        if (!bytes.isEmpty()) out.append(" · ").append(bytes);
        String time = when(at, now, zone);
        if (!time.isEmpty()) out.append(" · ").append(time);
        return out.toString();
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }
}
