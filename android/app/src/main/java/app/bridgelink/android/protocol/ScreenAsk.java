package app.bridgelink.android.protocol;

import android.content.SharedPreferences;

/** Phone Settings switches that let the Mac ask for the screen, the camera, or control. */
public final class ScreenAsk {
    public static final String MIRROR = "mirror";
    public static final String CAMERA = "camera";
    public static final String CONTROL = "control";

    public static final String MIRROR_OFF = "Off. The Mac cannot ask to see your screen.";
    public static final String MIRROR_ON = "On. The Mac can ask. You still tap Allow each time.";
    public static final String CAM_OFF = "Off. The Mac cannot ask for the camera.";
    public static final String CAM_ON = "On. The Mac can ask. You still tap Allow each time.";
    public static final String CONTROL_OFF = "Off. The Mac cannot tap or type on this phone.";
    public static final String CONTROL_ON = "On. Works only while screen share is running.";

    public static final String MIRROR_HINT = "Turn on 'Let the Mac show this phone's screen' in the phone's Settings.";
    public static final String CAM_HINT = "Turn on 'Let the Mac use this phone's camera' in the phone's Settings.";

    private ScreenAsk() {}

    public static boolean on(String flags, String name) {
        return Features.enabled(flags, name, false);
    }

    /** The Settings button. Writes the same flags string the link reads. */
    public static String toggle(SharedPreferences prefs, String name) {
        String flags = prefs.getString("flags", "");
        if (flags == null) flags = "";
        boolean next = !Features.enabled(flags, name, false);
        prefs.edit().putString("flags", StageRules.setFlag(flags, name, next)).commit();
        return line(name, next);
    }

    public static String line(String name, boolean on) {
        if (MIRROR.equals(name)) return on ? MIRROR_ON : MIRROR_OFF;
        if (CAMERA.equals(name)) return on ? CAM_ON : CAM_OFF;
        return on ? CONTROL_ON : CONTROL_OFF;
    }
}
