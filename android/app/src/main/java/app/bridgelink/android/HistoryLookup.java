package app.bridgelink.android;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;

import java.util.function.Predicate;

import app.bridgelink.android.protocol.HistorySource;

/**
 * Loads one history row and checks that its file is still there on the history IO thread,
 * then hands both to the main thread. Opening a content URI can block, so it never runs on the UI thread.
 */
final class HistoryLookup {
    interface Done {
        void row(HistoryEntry row, boolean usable);
    }

    private HistoryLookup() {}

    static void load(Context context, long id, Done done) {
        Context app = context.getApplicationContext();
        load(app, id, body -> usable(app, body), done);
    }

    static void load(Context context, long id, Predicate<String> check, Done done) {
        Handler main = new Handler(Looper.getMainLooper());
        HistoryDatabase.one(context, id, row -> {
            boolean usable;
            try {
                usable = row != null && check.test(row.body == null ? "" : row.body);
            } catch (RuntimeException error) {
                usable = false;
            }
            boolean result = usable;
            main.post(() -> done.row(row, result));
        });
    }

    /** True when the row's one file can still be opened. Call off the main thread. */
    static boolean usable(Context context, String body) {
        return HistorySource.usable(body, uri -> uriReadable(context, uri), path -> HistorySource.inCache(context.getCacheDir(), path));
    }

    private static boolean uriReadable(Context context, String body) {
        Uri uri = Uri.parse(body);
        for (android.content.UriPermission kept : context.getContentResolver().getPersistedUriPermissions()) {
            if (kept.getUri().equals(uri) && kept.isReadPermission()) return true;
        }
        try (ParcelFileDescriptor ignored = context.getContentResolver().openFileDescriptor(uri, "r")) {
            return true;
        } catch (Exception error) {
            return false;
        }
    }
}
