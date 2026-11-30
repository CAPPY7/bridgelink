package app.bridgelink.android.protocol;

/**
 * Slow finger moves keep their fraction. Whole pixels are sent, at most 60 times a second.
 * The leftover fraction is sent with the next move.
 */
public final class PointerPace {
    private double fracX;
    private double fracY;
    private long lastSentMs;
    private int pendingX;
    private int pendingY;

    public int[] add(double dx, double dy, long nowMs) {
        fracX += dx;
        fracY += dy;
        int wholeX = (int) fracX;
        int wholeY = (int) fracY;
        fracX -= wholeX;
        fracY -= wholeY;
        pendingX += wholeX;
        pendingY += wholeY;
        if (pendingX == 0 && pendingY == 0) return null;
        if (lastSentMs != 0 && nowMs - lastSentMs < 16) return null;
        int[] sent = new int[] {pendingX, pendingY};
        pendingX = 0;
        pendingY = 0;
        lastSentMs = nowMs;
        return sent;
    }

    /** Send whatever whole pixels are waiting, even inside the 16 ms window. */
    public int[] flush() {
        int wholeX = (int) fracX;
        int wholeY = (int) fracY;
        fracX -= wholeX;
        fracY -= wholeY;
        pendingX += wholeX;
        pendingY += wholeY;
        if (pendingX == 0 && pendingY == 0) return null;
        int[] sent = new int[] {pendingX, pendingY};
        pendingX = 0;
        pendingY = 0;
        return sent;
    }
}
