package app.bridgelink.android.protocol;

/** Shrinks a photo so the longest side is at most the cap before it is read. */
public final class PhotoScale {
    public static final int MAX_SIDE = 2048;

    private PhotoScale() {}

    public static int sampleSize(int width, int height, int maxSide) {
        int longest = Math.max(width, height);
        if (longest <= 0 || maxSide <= 0 || longest <= maxSide) return 1;
        int sample = 1;
        while (longest / sample > maxSide) {
            int next = sample * 2;
            if (next <= sample) return sample;
            sample = next;
        }
        return sample;
    }
}
