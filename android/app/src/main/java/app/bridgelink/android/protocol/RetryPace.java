package app.bridgelink.android.protocol;

/**
 * Separate from the busy wait. Non-busy failures wait 1, 2, 4, 8, then 15 seconds.
 * The counter resets on a successful hello. It never gives up.
 */
public final class RetryPace {
    private int failures;

    public long fail() {
        failures++;
        return delayMs(failures);
    }

    public void reset() {
        failures = 0;
    }

    public int failures() {
        return failures;
    }

    public static long delayMs(int failures) {
        int n = Math.max(1, failures);
        if (n >= 5) return 15_000L;
        return 1000L << (n - 1);
    }
}
