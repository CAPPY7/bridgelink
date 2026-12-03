package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import app.bridgelink.android.protocol.PhotoRules;

/** Round 1c phone decisions. Each one calls the production function the app calls. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class Round22UnitTest {
    @Test
    public void listedIsNewestFirstAtMostThirtyAndOffIsEmpty() {
        List<PhotoRules.Shot> shots = new ArrayList<>();
        shots.add(new PhotoRules.Shot("old", 10));
        shots.add(new PhotoRules.Shot("new", 90));
        shots.add(new PhotoRules.Shot("mid", 40));
        for (int i = 0; i < 40; i++) {
            shots.add(new PhotoRules.Shot("p" + i, 100 + i));
        }
        List<PhotoRules.Shot> page = PhotoShelf.listed(true, shots, 0);
        assertEquals(PhotoRules.PAGE, 30);
        assertEquals(30, page.size());
        assertEquals("p39", page.get(0).id);
        for (int i = 1; i < page.size(); i++) {
            assertTrue(page.get(i - 1).at >= page.get(i).at);
        }
        assertTrue(PhotoShelf.listed(false, shots, 0).isEmpty());
    }

    @Test
    public void indexPushStaysUnderThirtySeconds() {
        assertTrue(PhoneFolder.INDEX_PUSH_MS > 0);
        assertTrue(PhoneFolder.INDEX_PUSH_MS <= 30_000L);
    }

    @Test
    public void wifiLossDialsOnlyTheSavedMacAndBonjour() {
        assertEquals("Not connected. The Mac's Wi-Fi is off.", LinkReconnect.statusAfterWifiLoss());
        assertEquals(List.of("192.168.1.20"), LinkReconnect.dialAfterWifiLoss("192.168.1.20", "192.168.1.20"));
        assertEquals(List.of("192.168.1.20", "mac.local"), LinkReconnect.dialAfterWifiLoss("192.168.1.20", "mac.local"));
        assertEquals(List.of("10.0.0.2"), LinkReconnect.dialAfterWifiLoss("10.0.0.2", "  "));
        List<String> targets = LinkReconnect.dialAfterWifiLoss("10.0.0.2", "mac.local");
        assertFalse(targets.contains("relay.example"));
        assertFalse(targets.contains("away.bridgelink"));
        assertEquals(2, targets.size());
    }

    @Test
    public void historyDeleteAndClearRemoveTheRowAndResendKeepsTheItem() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            long id = pool.submit(() -> {
                HistoryDao dao = HistoryDatabase.get(activity).history();
                dao.insert(new HistoryEntry(0, "out file report.pdf", "file", "out", "report-round22.pdf", "/tmp/report-round22.pdf", 12, System.currentTimeMillis(), "done"));
                List<HistoryEntry> rows = dao.search("%report-round22.pdf%", 20, 0);
                for (HistoryEntry row : rows) {
                    if ("report-round22.pdf".equals(row.title)) return row.id;
                }
                throw new AssertionError("row not stored");
            }).get();
            HistoryEntry stored = pool.submit(() -> HistoryDatabase.get(activity).history().one(id)).get();
            assertEquals("file", HistoryResend.kind(stored.kind));
            assertEquals(stored.body, HistoryResend.body(stored.kind, stored.body, stored.title));
            assertEquals("link", HistoryResend.kind("link"));
            assertEquals("https://example.com", HistoryResend.body("link", "https://example.com", "Example"));
            assertEquals("text", HistoryResend.kind("note"));
            assertEquals("hello", HistoryResend.body("note", "", "hello"));

            AtomicBoolean deleted = new AtomicBoolean();
            HistoryDatabase.delete(activity, id, () -> deleted.set(true));
            for (int i = 0; i < 50 && !deleted.get(); i++) {
                Thread.sleep(20);
                Shadows.shadowOf(Looper.getMainLooper()).idle();
            }
            assertTrue(deleted.get());
            assertNull(pool.submit(() -> HistoryDatabase.get(activity).history().one(id)).get());

            long other = pool.submit(() -> {
                HistoryDao dao = HistoryDatabase.get(activity).history();
                dao.insert(new HistoryEntry(0, "out text note", "text", "out", "round22-clear", "note body", 0, System.currentTimeMillis(), "done"));
                List<HistoryEntry> rows = dao.search("%round22-clear%", 20, 0);
                for (HistoryEntry row : rows) {
                    if ("round22-clear".equals(row.title)) return row.id;
                }
                throw new AssertionError("clear row not stored");
            }).get();
            AtomicBoolean cleared = new AtomicBoolean();
            HistoryDatabase.clear(activity, () -> cleared.set(true));
            for (int i = 0; i < 50 && !cleared.get(); i++) {
                Thread.sleep(20);
                Shadows.shadowOf(Looper.getMainLooper()).idle();
            }
            assertTrue(cleared.get());
            assertNull(pool.submit(() -> HistoryDatabase.get(activity).history().one(other)).get());
        } finally {
            pool.shutdown();
        }
    }
}
