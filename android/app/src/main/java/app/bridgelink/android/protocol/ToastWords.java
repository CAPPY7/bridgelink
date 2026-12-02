package app.bridgelink.android.protocol;

/** Short confirmations for the snackbar at the bottom of the phone screen. */
public final class ToastWords {
    private ToastWords() {}

    public static String notifyAccess(boolean on) {
        return on ? "Notification mirroring is on" : "Notification access is off. Turn BridgeLink on to mirror notifications.";
    }

    public static String permission(boolean allowed) {
        return allowed ? "Allowed" : "Not allowed. You can change this in Settings.";
    }

    /** A status from the link service that deserves a pop-up, or null for a quiet one. */
    public static String fromStatus(String status) {
        if (status == null) return null;
        String text = status.trim();
        if (text.equals("Dismissed a notification")) return "Notification dismissed";
        if (text.startsWith("Declined the call")) return "Call declined";
        if (text.startsWith("Sent the photo")) return "Photo sent";
        if (text.startsWith("Shared folder updated")) return "Shared folder updated";
        if (text.startsWith("Turn on Shared folder")) return text;
        return null;
    }
}
