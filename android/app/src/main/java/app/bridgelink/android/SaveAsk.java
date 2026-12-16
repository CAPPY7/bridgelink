package app.bridgelink.android;

import android.content.Intent;
import android.net.Uri;

/**
 * Round feedback2: after a file from the Mac is saved, ask where it should go. With BridgeLink on
 * screen the save picker opens at once. Android does not let a background app open screens, so
 * otherwise the "file saved" notification says "Tap to choose where to save it" and opens the picker.
 */
final class SaveAsk {
    private SaveAsk() {}

    static void offer(LinkCore core, String name, Uri uri) {
        if (uri != null && MainActivity.visible) {
            try {
                Intent ask = SaveAsActivity.intent(core, name, uri, "");
                core.startActivity(ask);
            } catch (Exception ignored) {
                // The notification below still offers the picker.
            }
        }
        core.desk.askFile(name, uri);
    }
}
