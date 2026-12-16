package app.bridgelink.android.protocol;

/** Small pairing facts for the screens. Pure, so unit tests can run them. */
public final class PairState {
    private PairState() {
    }

    public static boolean tokenSaved(String token) {
        return token != null && token.length() >= 16;
    }

    /** The saved Mac name goes away when the token just disappeared while not linked. */
    public static boolean dropName(boolean wasSaved, boolean nowSaved, boolean linked) {
        return wasSaved && !nowSaved && !linked;
    }
}
