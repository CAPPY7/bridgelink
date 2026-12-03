package app.bridgelink.android;

/** The kind and body PhoneWork.resendHistory queues again. */
public final class HistoryResend {
    private HistoryResend() {}

    public static String kind(String rowKind) {
        if ("file".equals(rowKind) || "link".equals(rowKind)) return rowKind;
        return "text";
    }

    public static String body(String rowKind, String body, String title) {
        if ("file".equals(rowKind) || "link".equals(rowKind)) return body == null ? "" : body;
        if (body == null || body.isEmpty()) return title == null ? "" : title;
        return body;
    }
}
