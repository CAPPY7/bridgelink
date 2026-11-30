package app.bridgelink.android.protocol;

import java.util.List;

/** Picks the camera the user asked for. A missing flash stays off instead of switching cameras. */
public final class TorchPick {
    public static final String NO_FLASH = "This camera has no flash. The flash is off.";

    private TorchPick() {}

    public static boolean usable(boolean needFlash, Boolean flashAvailable) {
        return !needFlash || Boolean.TRUE.equals(flashAvailable);
    }

    public static final class Cam {
        public final String id;
        public final String facing;
        public final boolean flash;

        public Cam(String id, String facing, boolean flash) {
            this.id = id;
            this.facing = facing;
            this.flash = flash;
        }
    }

    public static final class Choice {
        public final String id;
        public final boolean flashOn;
        public final String status;

        public Choice(String id, boolean flashOn, String status) {
            this.id = id;
            this.flashOn = flashOn;
            this.status = status;
        }
    }

    /** First match for the facing wins. If none match, the first camera is used. Flash stays off when that camera has none. */
    public static Choice pick(String wantFacing, boolean needFlash, List<Cam> cameras) {
        if (cameras == null || cameras.isEmpty()) return new Choice(null, false, null);
        Cam match = null;
        for (Cam cam : cameras) {
            if (cam != null && wantFacing != null && wantFacing.equals(cam.facing)) {
                match = cam;
                break;
            }
        }
        Cam chosen = match != null ? match : cameras.get(0);
        if (chosen == null) return new Choice(null, false, null);
        boolean flashOn = needFlash && chosen.flash;
        String status = needFlash && !chosen.flash ? NO_FLASH : null;
        return new Choice(chosen.id, flashOn, status);
    }
}
