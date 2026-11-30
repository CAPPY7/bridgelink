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

    public static Intent viewIntent(Context context, String body) {
        Uri uri;
        if (body != null && body.startsWith("content://")) {
            uri = Uri.parse(body);
        } else {
            uri = FileProvider.getUriForFile(context, "app.bridgelink.android.files", new File(body == null ? "" : body));
        }
        return new Intent(Intent.ACTION_VIEW)
                .setData(uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
    }
}
