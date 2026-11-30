package app.bridgelink.android.protocol;

import android.content.SharedPreferences;

import com.google.gson.JsonObject;

/** An old pin without a saved token book must be paired again. It is not trusted. */
public final class LegacyPair {
    public static final String MESSAGE =
            "This Mac was paired with an older BridgeLink. Tap Forget this Mac, then pair again with the QR code.";

    private LegacyPair() {}

    public static boolean needsRepair(boolean helloSentToken, boolean knownToken) {
        return helloSentToken && !knownToken;
    }

    public static boolean helloSentToken(JsonObject payload) {
        if (payload == null || !payload.has("token") || payload.get("token").isJsonNull()) return false;
        String token = payload.get("token").getAsString();
        return token != null && token.length() >= 16;
    }

    /** Clears only the pinned fingerprint and the saved token. Returns the message when a repair was needed. */
    public static String repair(SharedPreferences prefs, JsonObject hello, boolean knownToken) {
        if (!needsRepair(helloSentToken(hello), knownToken)) return null;
        if (prefs != null) {
            prefs.edit().remove("fp").remove("token").commit();
        }
        return MESSAGE;
    }
}
