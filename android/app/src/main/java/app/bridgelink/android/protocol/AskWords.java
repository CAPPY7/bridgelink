package app.bridgelink.android.protocol;

/**
 * Words for "the other side asked for something". No Android types, so unit tests can run it.
 * The Mac reads the same codes: feature_off, denied, and ask_wait, each with a feature name.
 */
public final class AskWords {
    public static final String CAMERA = "camera";
    public static final String MIRROR = "mirror";
    public static final String PHOTOS = "photos";

    public static final String CODE_OFF = "feature_off";
    public static final String CODE_DENIED = "denied";
    public static final String CODE_WAIT = "ask_wait";

    public static final String WAIT = "Waiting for you to tap Allow on the phone.";
    public static final String PHONE_CAMERA_ON = "The phone turned on its camera.";
    public static final String PHOTOS_OFF = "Phone photos are off. On the phone, open BridgeLink, then Settings, and turn on Phone photos.";

    private AskWords() {}

    /** The phone's own short names ("cam") become the protocol names ("camera"). */
    public static String feature(String kind) {
        if (kind == null) return "";
        String clean = kind.trim().toLowerCase(java.util.Locale.US);
        if ("cam".equals(clean) || CAMERA.equals(clean)) return CAMERA;
        if (MIRROR.equals(clean) || "screen".equals(clean)) return MIRROR;
        if (PHOTOS.equals(clean)) return PHOTOS;
        return "";
    }

    /** Notification title on the phone when the Mac asks. */
    public static String title(String kind) {
        String feature = feature(kind);
        if (CAMERA.equals(feature)) return "Your Mac wants to use the camera";
        if (MIRROR.equals(feature)) return "Your Mac wants to see your screen";
        if (PHOTOS.equals(feature)) return "Your Mac wants to see your photos";
        return "Your Mac is asking for something";
    }

    /** Notification text. off: the switch in phone Settings is off, so the tap opens Settings. */
    public static String text(String kind, boolean off) {
        String feature = feature(kind);
        if (!off) return "Tap to allow or say no.";
        if (CAMERA.equals(feature)) return "Camera access is off. Tap to open Settings and turn on \"Use this phone's camera\".";
        if (MIRROR.equals(feature)) return "Screen share is off. Tap to open Settings and turn on \"Show this phone's screen\".";
        if (PHOTOS.equals(feature)) return "Phone photos are off. Tap to open Settings and turn on Phone photos.";
        return "Tap to open BridgeLink.";
    }

    /** What the Mac shows after you tap no on the phone. */
    public static String denied(String kind) {
        String feature = feature(kind);
        if (CAMERA.equals(feature)) return "The phone said no to the camera.";
        if (MIRROR.equals(feature)) return "The phone said no to screen share.";
        if (PHOTOS.equals(feature)) return "The phone said no to photos.";
        return "The phone said no.";
    }
}
