package app.bridgelink.android.protocol;

import java.util.function.IntSupplier;

/**
 * The read and the release share one lock.
 * stop sets running to false, then takes the lock, then releases the recorder.
 * A read that is already inside the lock finishes before release runs.
 */
public final class MicOwner {
    private final Object readLock = new Object();
    private boolean running = true;
    private boolean released;
    private int releaseCount;

    public int read(IntSupplier reader) {
        synchronized (readLock) {
            if (!running || released || reader == null) return Integer.MIN_VALUE;
            return reader.getAsInt();
        }
    }

    public void release(Runnable releaser) {
        running = false;
        synchronized (readLock) {
            if (released) return;
            released = true;
            releaseCount++;
            if (releaser != null) releaser.run();
        }
    }

    public int releases() {
        return releaseCount;
    }

    public boolean isReleased() {
        return released;
    }
}
