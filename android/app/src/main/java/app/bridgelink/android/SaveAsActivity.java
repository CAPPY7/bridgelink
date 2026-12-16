package app.bridgelink.android;

import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import java.io.InputStream;
import java.io.OutputStream;

import app.bridgelink.android.protocol.TransferWords;

/**
 * Round feedback2: "always ask me where to save". A file from the Mac is checked and saved in
 * Downloads/BridgeLink first. Then this screen opens Android's own save picker. The file is copied
 * to the place you pick and the Downloads copy is removed. Back or Cancel keeps it in Downloads.
 */
public final class SaveAsActivity extends ComponentActivity {
    static final String EXTRA_URI = "saveUri";
    static final String EXTRA_NAME = "saveName";
    static final String EXTRA_MIME = "saveMime";

    /** Tests read this to see the picker was asked for this name. */
    static volatile String lastAsked = "";

    private Uri source;
    private String name = "";

    private final ActivityResultLauncher<String> picker =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("*/*"), this::picked);

    static Intent intent(Context context, String name, Uri uri, String mime) {
        Intent ask = new Intent(context, SaveAsActivity.class);
        ask.putExtra(EXTRA_URI, uri.toString());
        ask.putExtra(EXTRA_NAME, name == null ? "" : name);
        ask.putExtra(EXTRA_MIME, mime == null ? "" : mime);
        ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return ask;
    }

    static PendingIntent pending(Context context, String name, Uri uri, String mime, int code) {
        return PendingIntent.getActivity(context, code, intent(context, name, uri, mime),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String raw = getIntent().getStringExtra(EXTRA_URI);
        name = getIntent().getStringExtra(EXTRA_NAME);
        if (name == null || name.isEmpty()) name = "file";
        if (raw == null || raw.isEmpty()) {
            finish();
            return;
        }
        source = Uri.parse(raw);
        if (state == null) {
            lastAsked = name;
            try {
                picker.launch(name);
            } catch (Exception error) {
                LinkCore.postStatus(TransferWords.kept(name));
                finish();
            }
        }
    }

    private void picked(Uri dest) {
        if (dest == null) {
            LinkCore.postStatus(TransferWords.kept(name));
            finish();
            return;
        }
        Context app = getApplicationContext();
        Uri from = source;
        String shown = name;
        new Thread(() -> LinkCore.postStatus(move(app, from, dest, shown)), "bridgelink-save-as").start();
        finish();
    }

    /** Copies the file to the picked place, then removes the Downloads copy. Returns the line to show. */
    static String move(Context context, Uri from, Uri to, String name) {
        ContentResolver resolver = context.getContentResolver();
        try (InputStream in = resolver.openInputStream(from); OutputStream out = resolver.openOutputStream(to, "w")) {
            if (in == null || out == null) throw new IllegalStateException("no stream");
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = in.read(buffer)) >= 0) out.write(buffer, 0, count);
        } catch (Exception error) {
            try {
                DocumentsContract.deleteDocument(resolver, to);
            } catch (Exception ignored) {
            }
            return TransferWords.moveFailed(name);
        }
        try {
            resolver.delete(from, null, null);
        } catch (Exception ignored) {
        }
        HistoryDatabase.moveBody(context, from.toString(), to.toString());
        return TransferWords.savedTo(name, placeName(to));
    }

    /** "Documents" for content://.../tree/primary:Documents/report.pdf. Empty when Android does not say. */
    static String placeName(Uri to) {
        String path = to == null ? null : to.getLastPathSegment();
        if (path == null) return "";
        int colon = path.lastIndexOf(':');
        String tail = colon >= 0 ? path.substring(colon + 1) : path;
        int slash = tail.lastIndexOf('/');
        return slash > 0 ? tail.substring(0, slash) : "";
    }
}
