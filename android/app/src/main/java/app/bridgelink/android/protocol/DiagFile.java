package app.bridgelink.android.protocol;

import java.util.regex.Pattern;

/** The diagnostics file. Log lines are appended, then secrets are stripped. */
public final class DiagFile {
    private static final Pattern SECRET = Pattern.compile(
            "(?i)(token|pin|proof|password|fingerprint)\\s*[:=]\\s*\\S+");

    private DiagFile() {}

    public static String compose(String version, String os, boolean paired, boolean hostSaved, int port, String status, String logs) {
        String header = Features.diagnostics(version, os, paired, hostSaved, port, status);
        return scrub(header + (logs == null ? "" : logs));
    }

    public static String scrub(String text) {
        if (text == null || text.isEmpty()) return "";
        return SECRET.matcher(text).replaceAll("$1=redacted");
    }
}
