package app.bridgelink.android.protocol;

/** Share-sheet routing. A photo is a file. Word reading stays on the Send page. */
public final class ShareRoute {
    private ShareRoute() {}

    public static boolean fileSend(String action, String mime) {
        return "android.intent.action.SEND".equals(action) && mime != null && mime.startsWith("image/");
    }
}
