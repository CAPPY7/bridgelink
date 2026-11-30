package app.bridgelink.android.protocol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DeviceFixTest {
    @Test
    public void autoStopIdle() {
        assertEquals(AutoStop.Decision.STOP_IDLE, AutoStop.decide(1 + 10 * 60_000L, 1, 1, 10, 0));
    }

    @Test
    public void autoStopMax() {
        assertEquals(AutoStop.Decision.STOP_MAX, AutoStop.decide(1 + 60 * 60_000L, 1, 60 * 60_000L, 0, 60));
    }

    @Test
    public void autoStopNeverValues() {
        assertEquals(AutoStop.Decision.KEEP, AutoStop.decide(50 * 60_000L, 1, 1, 0, 0));
    }

    @Test
    public void autoStopWarnsOneMinuteBefore() {
        assertEquals(AutoStop.Decision.WARN, AutoStop.decide(1 + 9 * 60_000L, 1, 1, 10, 0));
    }

    @Test
    public void fitAlignsTo16() {
        StageSix.Picture shaped = StageSix.fit16(StageSix.quality("medium"), 1080, 2400);
        assertEquals(0, shaped.width % 16);
        assertEquals(0, shaped.height % 16);
        assertTrue(shaped.width <= 1280);
        assertTrue(shaped.height <= 720);
    }

    @Test
    public void macSleepShowsWaitText() {
        assertTrue(SleepCopy.useAsleepText(true, true, LinkFailure.Kind.REFUSED));
        assertEquals(
                "The Mac is asleep or locked. BridgeLink reconnects by itself when it wakes.",
                SleepCopy.ASLEEP);
        assertFalse(SleepCopy.ASLEEP.contains("Firewall"));
        assertTrue(SleepCopy.useAsleepText(false, true, LinkFailure.Kind.TIMEOUT));
        assertFalse(SleepCopy.useAsleepText(false, false, LinkFailure.Kind.REFUSED));
    }

    @Test
    public void mediaQueueNeverDropsParameterSets() {
        MediaQueue queue = new MediaQueue();
        byte[] sets = Frame.encode(Frame.BINARY, StageSix.pack(1, 2, 0, 1, new byte[]{7}));
        for (int i = 0; i < MediaQueue.CAP; i++) {
            assertTrue(queue.offer(sets, true).kept);
        }
        byte[] extra = Frame.encode(Frame.BINARY, StageSix.pack(1, 2, 0, 1, new byte[]{8}));
        MediaQueue.Result kept = queue.offer(extra, true);
        assertTrue(kept.kept);
        assertTrue(queue.size() >= MediaQueue.CAP);
    }

    @Test
    public void pointerKeepsSubPixelMoves() {
        PointerPace pace = new PointerPace();
        int total = 0;
        for (int i = 0; i < 10; i++) {
            int[] sent = pace.add(0.4, 0, 1_000L + i);
            if (sent != null) total += sent[0];
        }
        int[] rest = pace.flush();
        if (rest != null) total += rest[0];
        assertEquals(4, total);
    }

    @Test
    public void camSetPayloadClamps() {
        String[] front = CamControl.clamp("front", "0", "1", "1");
        assertEquals("front", front[0]);
        assertEquals("1", front[1]);
        assertEquals("0", front[2]);
        String[] far = CamControl.clamp("back", "12", "1", "0");
        assertEquals("8", far[1]);
        assertEquals("1", far[2]);
        assertEquals("0", far[3]);
    }
}
