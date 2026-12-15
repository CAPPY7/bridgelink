package app.bridgelink.android;

/** What the phone and the Mac say when the phone ends a screen share or the camera. */
final class MirrorWords {
    static final String STOPPED_ON_PHONE = "Screen sharing stopped on the phone.";
    static final String ENCODER_DIED = "The screen share stopped on the phone. Start it again from the Mac.";
    static final String CAMERA_LOST = "The camera stopped on the phone. Another app may be using it.";
    static final String CAMERA_REFUSED = "The camera preview was refused on the phone.";
    static final String NO_CAMERA = "This phone has no camera.";
    static final String NO_SUCH_CAMERA = "That camera is not on this phone.";
    static final String CAMERA_NOT_ALLOWED = "Camera was not allowed.";
    static final String CAMERA_FAILED = "The camera could not start.";

    private MirrorWords() {}
}
