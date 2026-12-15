package app.bridgelink.android.protocol;

/** How a phone-to-Mac send ends. No Android types, so unit tests can run it. */
public final class TransferEnd {
    /** The transfer extra that clears the "in progress" row, its percent bar, and its Cancel button. */
    public static final String CLEAR = "";

    /** The Mac sent file_cancel for the file this phone is sending. */
    public static final String MAC_STOPPED = "The Mac stopped the file.";

    private TransferEnd() {}

    /** A plain sentence for the status line. Only our own PlainFailure text is shown as it is. */
    public static String line(Throwable error, String fallback) {
        if (error instanceof PlainFailure plain && plain.line != null && !plain.line.isEmpty()) return plain.line;
        return fallback;
    }
}
