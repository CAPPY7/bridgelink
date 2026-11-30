package app.bridgelink.android.protocol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** On, off, on, off. The second session reads. Every recorder is released once. */
public class MicCycleTest {
    @Test
    public void secondSessionReadsAndEveryRecorderIsReleased() {
        FakeEar first = new FakeEar(4);
        MicSession a = MicSession.open(first);
        byte[] buf = new byte[8];
        assertEquals(4, a.read(buf));
        a.release();
        assertEquals(Integer.MIN_VALUE, a.read(buf));
        assertEquals(1, first.stops);
        assertEquals(1, first.releases);

        FakeEar second = new FakeEar(6);
        MicSession b = MicSession.open(second);
        assertEquals(6, b.read(buf));
        b.release();
        assertEquals(Integer.MIN_VALUE, b.read(buf));
        assertEquals(1, second.stops);
        assertEquals(1, second.releases);
        assertTrue(a.isReleased());
        assertTrue(b.isReleased());
        assertTrue(a.id() != b.id());
    }

    private static final class FakeEar implements MicSession.Ear {
        private final int value;
        private boolean open = true;
        int stops;
        int releases;

        FakeEar(int value) {
            this.value = value;
        }

        @Override
        public int read(byte[] buf, int off, int len) {
            return open ? value : Integer.MIN_VALUE;
        }

        @Override
        public void stop() {
            stops++;
            open = false;
        }

        @Override
        public void release() {
            releases++;
            open = false;
        }
    }
}
