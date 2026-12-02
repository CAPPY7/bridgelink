package app.bridgelink.android.protocol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

/** 1.1.8 rules from the owner's device test. */
public class Round18Test {
    private static final String TOKEN = "0123456789abcdef0123";

    @Test
    public void openingTheAppReconnectsOnlyWhenItShould() {
        assertTrue(AutoConnect.should("192.168.1.5", TOKEN, false, "IDLE"));
        assertTrue(AutoConnect.should("192.168.1.5", TOKEN, false, "BACKOFF"));
        assertFalse("already linked", AutoConnect.should("192.168.1.5", TOKEN, true, "PAIRED"));
        assertFalse("already trying", AutoConnect.should("192.168.1.5", TOKEN, false, "CONNECTING"));
        assertFalse("a fatal problem waits for the user", AutoConnect.should("192.168.1.5", TOKEN, false, "FATAL"));
        assertFalse("never paired", AutoConnect.should("", TOKEN, false, "IDLE"));
        assertFalse("no saved token", AutoConnect.should("192.168.1.5", "", false, "IDLE"));
        assertFalse("short token", AutoConnect.should("192.168.1.5", "abc", false, "IDLE"));
    }

    @Test
    public void lateBonjourAnswerDoesNotDropAWorkingLink() {
        assertFalse(BrowsePort.reconnectAfterFound(true, true));
        assertTrue("the Mac moved to a new port", BrowsePort.reconnectAfterFound(true, false));
        assertTrue(BrowsePort.reconnectAfterFound(false, true));
    }

    @Test
    public void macBatteryShowsOnlyWhileLinked() {
        assertEquals("80%", MacBatteryLine.text(80, false));
        assertEquals("80% charging", MacBatteryLine.text(80, true));
        assertNull(MacBatteryLine.text(-1, false));
        assertNull(MacBatteryLine.text(101, false));
        assertEquals("80% charging", MacBatteryLine.shown(true, "80% charging"));
        assertEquals("—", MacBatteryLine.shown(false, "80%"));
        assertEquals("—", MacBatteryLine.shown(true, ""));
    }

    @Test
    public void volumeStaysBetweenZeroAndHundred() {
        assertEquals("40", VolumeStep.parse(" 40 "));
        assertEquals("100", VolumeStep.parse("140"));
        assertEquals("0", VolumeStep.parse("-3"));
        assertNull(VolumeStep.parse("loud"));
        assertEquals(50, VolumeStep.nudge("40", VolumeStep.STEP));
        assertEquals(100, VolumeStep.nudge("95", VolumeStep.STEP));
        assertEquals(0, VolumeStep.nudge("5", -VolumeStep.STEP));
        assertEquals(60, VolumeStep.nudge("junk", VolumeStep.STEP));
    }

    @Test
    public void historyKeepsTwentyFourHours() {
        long now = 1_800_000_000_000L;
        assertEquals(24L * 60 * 60 * 1000, HistoryQuery.KEEP_MS);
        assertEquals(now - HistoryQuery.KEEP_MS, HistoryQuery.cutoff(now));
    }

    @Test
    public void historyRowsUsePlainWords() {
        TimeZone zone = TimeZone.getTimeZone("Asia/Kolkata");
        Calendar day = Calendar.getInstance(zone);
        day.set(2026, Calendar.DECEMBER, 3, 15, 42, 0);
        long at = day.getTimeInMillis();
        String sent = HistoryWords.subtitle("file", "out", 1_258_291, at, at + 2 * 3_600_000L, zone);
        assertEquals("Sent to the Mac · File · 1.2 MB · Today, 3:42 PM", sent);
        String got = HistoryWords.subtitle("link", "in", 0, at, at + 20 * 3_600_000L, zone);
        assertEquals("From the Mac · Link · Yesterday, 3:42 PM", got);
        assertFalse(sent.startsWith("out "));
        assertFalse(got.startsWith("in "));
        assertEquals("Just now", HistoryWords.when(at, at + 10_000, zone));
        assertEquals("5 min ago", HistoryWords.when(at, at + 5 * 60_000, zone));
        assertEquals("", HistoryWords.status("done"));
        assertEquals("Failed", HistoryWords.status("failed"));
        assertEquals("Note", HistoryWords.kind("text"));
        assertEquals("900 B", HistoryWords.size(900));
    }

    @Test
    public void taps_getAConfirmation() {
        assertEquals("Notification mirroring is on", ToastWords.notifyAccess(true));
        assertTrue(ToastWords.notifyAccess(false).startsWith("Notification access is off"));
        assertEquals("Allowed", ToastWords.permission(true));
        assertTrue(ToastWords.permission(false).startsWith("Not allowed"));
        assertEquals("Notification dismissed", ToastWords.fromStatus("Dismissed a notification"));
        assertNull(ToastWords.fromStatus("Paired with the Mac"));
    }
}
