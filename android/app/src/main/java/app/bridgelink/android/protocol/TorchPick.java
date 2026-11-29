package app.bridgelink.android.protocol;

/** A torch request only uses a camera that reports a flash. */
public final class TorchPick {
    private TorchPick() {}

    public static boolean usable(boolean needFlash, Boolean flashAvailable) {
        return !needFlash || Boolean.TRUE.equals(flashAvailable);
    }
}
