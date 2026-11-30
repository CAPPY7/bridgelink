package app.bridgelink.android.protocol;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;

/** Opens a history file. A plain path becomes a content URI. file:// is never used. */
public final class HistoryOpen {
    private HistoryOpen() {}

    /**
     * Builds the view intent and starts it. Never throws: FileProvider only maps some cache folders
     * (clips/, outgoing/, share/), so a path anywhere else would crash the app if this were not caught.
     * Returns false when the file cannot be opened.
     */
    public static boolean open(Context context, String body) {
        try {
            context.startActivity(viewIntent(context, body));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Only http and https links from history are opened. Anything else (intent:, javascript:, file:, content:) is refused. */
    public static boolean webLink(String body) {
        if (body == null) return false;
        String text = body.trim();
        if (text.isEmpty() || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) return false;
        Uri uri = Uri.parse(text);
        String scheme = uri.getScheme();
        if (scheme == null) return false;
        String lower = scheme.toLowerCase(java.util.Locale.ROOT);
        return ("http".equals(lower) || "https".equals(lower)) && uri.getHost() != null && !uri.getHost().isEmpty();
    }

    /** Opens a history link in the browser. Returns false for a non-web link or when nothing can open it. Never throws. */
    public static boolean browse(Context context, String body) {
        if (!webLink(body)) return false;
        try {
            Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(body.trim()))
                    .addCategory(Intent.CATEGORY_BROWSABLE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(view);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static Intent viewIntent(Context context, String body) {
        Uri uri;
        if (body != null && body.startsWith("content://")) {
            uri = Uri.parse(body);
        } else {
            uri = FileProvider.getUriForFile(context, "app.bridgelink.android.files", new File(body == null ? "" : body));
        }
        String mime = null;
        try {
            mime = context.getContentResolver().getType(uri);
        } catch (RuntimeException ignored) {
        }
        Intent view = new Intent(Intent.ACTION_VIEW)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        if (mime != null && !mime.isEmpty()) return view.setDataAndType(uri, mime);
        return view.setData(uri);
    }
}
