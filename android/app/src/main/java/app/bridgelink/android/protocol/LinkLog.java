package app.bridgelink.android.protocol;

import android.util.Log;

/** Counts, ports and phases only. The last 300 lines go into the local diagnostics file. */
public final class LinkLog {
    public static final String TAG = "BridgeLink";
    private static final int CAP = 300;
    private static final String[] lines = new String[CAP];
    private static int count;
    private static int next;

    private LinkLog() {}

    public static void i(String line) {
        String safe = line == null ? "" : line.replace('\n', ' ').replace('\r', ' ');
        Log.i(TAG, safe);
        remember(safe);
    }

    public static void w(String line) {
        String safe = line == null ? "" : line.replace('\n', ' ').replace('\r', ' ');
        Log.w(TAG, safe);
        remember(safe);
    }

    public static synchronized String text() {
        if (count == 0) return "";
        StringBuilder out = new StringBuilder("\nlog\n");
        int start = count < CAP ? 0 : next;
        int n = Math.min(count, CAP);
        for (int i = 0; i < n; i++) {
            out.append(lines[(start + i) % CAP]).append('\n');
        }
        return out.toString();
    }

    private static synchronized void remember(String safe) {
        if (safe.isEmpty()) return;
        lines[next] = safe;
        next = (next + 1) % CAP;
        count++;
    }
}
