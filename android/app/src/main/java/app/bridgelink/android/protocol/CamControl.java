package app.bridgelink.android.protocol;

/**
 * Changes a camera that is already on. No second permission prompt.
 * The live camera installs itself. Tests install a fake.
 */
public final class CamControl {
    public interface Session {
        /** Returns facing, zoom, flash, mic, and a plain sentence. */
        String[] update(String facing, String zoom, String flash, String mic);
    }

    private static volatile Session live;

    private CamControl() {}

    public static void attach(Session session) {
        live = session;
    }

    public static Session live() {
        return live;
    }

    /** Zoom stays 1 to 8. The front camera has no flash. */
    public static String[] clamp(String facing, String zoom, String flash, String mic) {
        String side = StageSix.facing(facing);
        int level = 1;
        try {
            level = Integer.parseInt(zoom == null ? "1" : zoom.trim());
        } catch (NumberFormatException ignored) {
        }
        level = StageSix.zoom(level);
        boolean torch = StageSix.flashOn(side, "1".equals(flash));
        return new String[] {
                side,
                Integer.toString(level),
                torch ? "1" : "0",
                "1".equals(mic) ? "1" : "0"
        };
    }
}
