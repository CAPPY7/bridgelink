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
        // Round feedback2: the answer to a button pops up, not only a row somewhere else.
        if (text.equals("Connect and pair before sending")) return "Connect to your Mac first";
        if (text.startsWith("Could not mirror") || text.startsWith("Could not reach")) return null;
        for (String start : ANSWERS) {
            if (text.startsWith(start)) return text;
        }
        return null;
    }

    /** Status lines from the link that answer something you pressed. */
    private static final String[] ANSWERS = {
        "Sent ", "Sent clipboard", "Could not ", "Saved ", "Kept ", "Stopped ", "The Mac stopped the file",
        "File send cancelled", "Send failed", "Copied ", "Asked the Mac", "Clipboard was empty",
        "Forgot this Mac", "That photo was refused", "That media button",
    };

    /**
     * A line a button on this screen just set. It pops up as it is, except the quiet link lines
     * that are not an answer to a button (round feedback2).
     */
    public static String fromButton(String status) {
        if (status == null) return null;
        String text = status.trim();
        if (text.isEmpty()) return null;
        if (text.equals("Not connected") || text.equals("Paired with the Mac")) return null;
        if (text.startsWith("Reconnecting") || text.startsWith("Match code") || text.startsWith("Checking")) return null;
        if (text.startsWith("Connecting") || text.startsWith("Sending ") && text.endsWith("%")) return null;
        if (text.equals("Cancelling the file send")) return "Cancelling the send…";
        return text;
    }
}
