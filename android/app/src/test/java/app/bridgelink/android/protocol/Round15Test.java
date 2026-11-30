package app.bridgelink.android.protocol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class Round15Test {
    @Test
    public void reconnectBackoffGrowsAndCaps() {
        RetryPace pace = new RetryPace();
        assertEquals(1_000L, pace.fail());
        assertEquals(2_000L, pace.fail());
        assertEquals(4_000L, pace.fail());
        assertEquals(8_000L, pace.fail());
        assertEquals(15_000L, pace.fail());
        assertEquals(15_000L, pace.fail());
        pace.reset();
        assertEquals(0, pace.failures());
        assertEquals(1_000L, pace.fail());
    }

    @Test
    public void browseFoundPortIsUsed() {
        assertEquals(8790, BrowsePort.use(8790, 8787));
        assertEquals(8787, BrowsePort.use(0, 8787));
    }

    @Test
    public void sleepCopyClearsOnAwake() {
        assertTrue(SleepCopy.stillAsleep("mac_sleep", false));
        assertFalse(SleepCopy.stillAsleep("mac_awake", true));
        assertFalse(SleepCopy.stillAsleep("paired", true));
        assertFalse(SleepCopy.stillAsleep("hello_ok", true));
        assertFalse(PairPath.dropBeforePair(false, "hello_ok"));
        assertTrue(SleepCopy.stillAsleep("pong", true));
    }

    @Test
    public void diagnosticsIncludeLogLines() {
        LinkLog.i("phase=listening port=8787");
        LinkLog.i("token=supersecret pin=654321");
        String text = DiagFile.compose("1.1.5", "Android 14", false, true, 8787, "Not connected", LinkLog.text());
        assertTrue(text.contains("phase=listening port=8787"));
        assertTrue(text.contains("log"));
        assertFalse(text.contains("supersecret"));
        assertFalse(text.contains("654321"));
        assertTrue(text.contains("token=redacted"));
    }

    @Test
    public void trackpadSlowDragMoves() {
        app.bridgelink.android.ui.PhoneModel model = new app.bridgelink.android.ui.PhoneModel();
        int total = 0;
        for (int i = 0; i < 10; i++) {
            int[] sent = model.dragDelta(0.4, 0);
            if (sent != null) total += sent[0];
        }
        int[] rest = model.dragUp();
        if (rest != null) total += rest[0];
        assertEquals(4, total);
    }

    @Test
    public void receivedLineIncludesNameAndSize() {
        assertTrue(ReceivedFiles.fromMac("file", "in"));
        assertFalse(ReceivedFiles.fromMac("text", "in"));
        String line = ReceivedFiles.line("notes.pdf", 1200, 50);
        assertTrue(line.contains("notes.pdf"));
        assertTrue(line.contains("1200"));
    }
}
