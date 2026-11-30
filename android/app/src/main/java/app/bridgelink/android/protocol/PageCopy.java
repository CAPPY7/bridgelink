package app.bridgelink.android.protocol;

/** Sentences the phone pages show while a list is loading or after it fails. */
public final class PageCopy {
    public static final String LOADING = "Loading…";
    public static final String FAILED = "Something went wrong. Try again.";

    private PageCopy() {}

    public static String sentence(boolean loading, boolean failed) {
        if (failed) return FAILED;
        if (loading) return LOADING;
        return "";
    }
}
