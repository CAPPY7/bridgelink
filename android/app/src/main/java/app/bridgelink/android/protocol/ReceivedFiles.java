package app.bridgelink.android.protocol;

/** The Home card lists the newest files that arrived from the Mac. */
public final class ReceivedFiles {
    private ReceivedFiles() {}

    public static boolean fromMac(String kind, String direction) {
        return "file".equals(kind) && "in".equals(direction);
    }

    public static String line(String name, long size, long at) {
        String title = name == null || name.isEmpty() ? "File" : name;
        long when = at < 0 ? 0 : at;
        return title + " · " + Math.max(0, size) + " bytes · " + when;
    }
}
