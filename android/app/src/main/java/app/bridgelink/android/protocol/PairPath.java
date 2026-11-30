package app.bridgelink.android.protocol;

import com.google.gson.JsonObject;

/**
 * The phone only becomes paired after it proved the Mac itself:
 * a QR PIN proof, a match code the user confirmed, or a token already saved for that certificate.
 */
public final class PairPath {
    public enum Kind { NONE, QR_PROOF, SAS_CONFIRMED, KNOWN_TOKEN }

    public static final String REJECT = "Pairing was not confirmed on this phone. Try again.";

    private PairPath() {}

    public static Kind fromHello(JsonObject payload, boolean knownToken) {
        if (payload == null) return Kind.NONE;
        if (payload.has("proof") && !payload.get("proof").isJsonNull() && !payload.get("proof").getAsString().isEmpty()) {
            return Kind.QR_PROOF;
        }
        if (knownToken && payload.has("token") && !payload.get("token").isJsonNull()
                && payload.get("token").getAsString().length() >= 16) {
            return Kind.KNOWN_TOKEN;
        }
        return Kind.NONE;
    }

    public static boolean mayPin(Kind kind) {
        return kind == Kind.QR_PROOF || kind == Kind.SAS_CONFIRMED;
    }

    public static boolean beforePair(String type) {
        return "paired".equals(type) || "sas".equals(type) || "sas_reveal".equals(type)
                || "error".equals(type) || "pong".equals(type) || "pair_first".equals(type)
                || "hello_ok".equals(type);
    }

    public static boolean dropBeforePair(boolean paired, String type) {
        return !paired && !beforePair(type);
    }

    public static final class Result {
        public final boolean accept;
        public final String token;
        public final String fingerprint;
        public final String error;

        Result(boolean accept, String token, String fingerprint, String error) {
            this.accept = accept;
            this.token = token;
            this.fingerprint = fingerprint;
            this.error = error;
        }
    }

    /** What a paired message may save. A fingerprint is stored only after QR or a confirmed match code. */
    public static Result onPaired(Kind path, String issued, String sessionFp, String savedFp) {
        if (path == null || path == Kind.NONE) return new Result(false, null, null, REJECT);
        String token = issued != null && issued.length() >= 16 ? issued : "";
        String fingerprint = null;
        if (mayPin(path)) {
            if (sessionFp != null && !sessionFp.isEmpty()) fingerprint = sessionFp;
            else if (savedFp != null && !savedFp.isEmpty()) fingerprint = savedFp;
            else fingerprint = "";
        }
        return new Result(true, token, fingerprint, null);
    }
}
