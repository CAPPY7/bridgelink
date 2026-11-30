package app.bridgelink.android.protocol;

import android.media.AudioRecord;

/**
 * One microphone session. CamCast starts and stops these as a pair with the AudioRecord.
 * An old worker holds its own session, so it cannot read the next recorder.
 */
public final class MicSession {
    public interface Ear {
        int read(byte[] buf, int off, int len);

        void stop();

        void release();
    }

    /** The real microphone. Tests use a stand-in Ear. */
    public static final class RecordEar implements Ear {
        private final AudioRecord record;

        public RecordEar(AudioRecord record) {
            this.record = record;
        }

        @Override
        public int read(byte[] buf, int off, int len) {
            return record.read(buf, off, len);
        }

        @Override
        public void stop() {
            record.stop();
        }

        @Override
        public void release() {
            record.release();
        }
    }

    private static int nextId = 1;
    private final MicOwner owner = new MicOwner();
    private final int id;
    private Ear ear;

    private MicSession(Ear ear, int id) {
        this.ear = ear;
        this.id = id;
    }

    public static MicSession open(Ear ear) {
        int id;
        synchronized (MicSession.class) {
            id = nextId++;
        }
        return new MicSession(ear, id);
    }

    public int id() {
        return id;
    }

    public int read(byte[] buf) {
        return owner.read(() -> {
            Ear current = ear;
            if (current == null || buf == null) return Integer.MIN_VALUE;
            return current.read(buf, 0, buf.length);
        });
    }

    public void release() {
        owner.release(() -> {
            Ear current = ear;
            ear = null;
            if (current == null) return;
            try {
                current.stop();
            } catch (Exception ignored) {
            }
            try {
                current.release();
            } catch (Exception ignored) {
            }
        });
    }

    public boolean isReleased() {
        return owner.isReleased();
    }
}
