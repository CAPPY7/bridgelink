package app.bridgelink.android.protocol;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Same rule as the Mac (round feedback2): a transfer's progress belongs on its card, and a line
 * that only says a button was pressed belongs in the pop-up. The phone's Recent lists (Home,
 * Settings) and History fold those away, and fold a line that repeats the one before it.
 */
public final class ActivityTidy {
    private static final Pattern PROGRESS = Pattern.compile(" — \\d{1,3}%$");

    private ActivityTidy() {}

    /** "Sending x — 40%" or "Receiving x — 40%". */
    public static boolean isProgress(String line) {
        if (line == null) return false;
        String text = line.trim();
        if (!text.startsWith("Sending ") && !text.startsWith("Receiving ")) return false;
        return PROGRESS.matcher(text).find();
    }

    public static boolean keep(String line) {
        if (line == null) return false;
        String text = line.trim();
        if (text.isEmpty()) return false;
        if (text.equals("Cancelling the file send") || text.equals("Cancelling the send…")) return false;
        return !isProgress(text);
    }

    /** Newest first, like HistoryDao.latest. */
    public static List<String> tidyLines(List<String> lines) {
        List<String> out = new ArrayList<>();
        if (lines == null) return out;
        for (String line : lines) {
            if (!keep(line)) continue;
            if (!out.isEmpty() && out.get(out.size() - 1).trim().equals(line.trim())) continue;
            out.add(line);
        }
        return out;
    }

    /**
     * History rows, newest first. A row saved by addLine has kind "text" and its title is the line.
     * Progress and "Cancelling" lines are dropped, and a row that repeats the one before it is folded.
     */
    public static <T> List<T> tidyRows(List<T> rows, java.util.function.Function<T, String> kind, java.util.function.Function<T, String> title) {
        List<T> out = new ArrayList<>();
        if (rows == null) return out;
        String last = null;
        for (T row : rows) {
            String k = kind.apply(row);
            String t = title.apply(row);
            if ("text".equals(k) && !keep(t)) continue;
            String key = k + "\u0000" + (t == null ? "" : t.trim());
            if (key.equals(last)) continue;
            last = key;
            out.add(row);
        }
        return out;
    }
}
