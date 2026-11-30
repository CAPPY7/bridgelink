package app.bridgelink.android.protocol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Pure rules for the 1.1.2 fix pass. */
public class RoundNineTest {
    @Test
    public void historySourceContentUriReadable() {
        assertTrue(HistorySource.usable("content://app.bridgelink/photo", uri -> true, path -> false));
    }

    @Test
    public void historySourceContentUriGone() {
        assertFalse(HistorySource.usable("content://app.bridgelink/gone", uri -> false, path -> true));
        assertFalse(HistorySource.usable("https://example.com/a", uri -> true, path -> true));
        assertFalse(HistorySource.usable("content://a\ncontent://b", uri -> true, path -> true));
    }

    @Test
    public void historySourceCachePathPresent() throws Exception {
        File cache = Files.createTempDirectory("bl-cache").toFile();
        File file = new File(cache, "note.txt");
        assertTrue(file.createNewFile());
        assertTrue(HistorySource.usable(file.getAbsolutePath(), uri -> false, path -> HistorySource.inCache(cache, path)));
    }

    @Test
    public void historySourcePathOutsideCacheRefused() throws Exception {
        File cache = Files.createTempDirectory("bl-cache").toFile();
        File outside = Files.createTempFile("bl-out", ".txt").toFile();
        assertTrue(outside.isFile());
        assertFalse(HistorySource.usable(outside.getAbsolutePath(), uri -> false, path -> HistorySource.inCache(cache, path)));
    }

    @Test
    public void frontWithFlashKeepsFrontAndTurnsFlashOff() {
        TorchPick.Choice choice = TorchPick.pick("front", true, List.of(
                new TorchPick.Cam("front0", "front", false),
                new TorchPick.Cam("back0", "back", true)
        ));
        assertEquals("front0", choice.id);
        assertFalse(choice.flashOn);
        assertEquals(TorchPick.NO_FLASH, choice.status);
    }

    @Test
    public void backWithFlashKeepsFlash() {
        TorchPick.Choice choice = TorchPick.pick("back", true, List.of(
                new TorchPick.Cam("front0", "front", false),
                new TorchPick.Cam("back0", "back", true)
        ));
        assertEquals("back0", choice.id);
        assertTrue(choice.flashOn);
        assertNull(choice.status);
    }

    @Test
    public void noMatchingFacingFallsBackToFirstCamera() {
        TorchPick.Choice choice = TorchPick.pick("front", false, List.of(
                new TorchPick.Cam("only", "back", true)
        ));
        assertEquals("only", choice.id);
        assertFalse(choice.flashOn);
    }

    @Test
    public void micNotReleasedDuringRead() throws Exception {
        MicOwner owner = new MicOwner();
        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        AtomicBoolean releasedWhileReading = new AtomicBoolean(false);
        Thread reader = new Thread(() -> owner.read(() -> {
            inside.countDown();
            try {
                finish.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
            return 4;
        }));
        reader.start();
        assertTrue(inside.await(2, TimeUnit.SECONDS));
        Thread stopper = new Thread(() -> owner.release(() -> releasedWhileReading.set(finish.getCount() > 0)));
        stopper.start();
        Thread.sleep(150);
        assertTrue(stopper.isAlive());
        finish.countDown();
        stopper.join(2000);
        reader.join(2000);
        assertFalse(stopper.isAlive());
        assertEquals(1, owner.releases());
        assertFalse(releasedWhileReading.get());
    }

    @Test
    public void micReleasedExactlyOnce() {
        MicOwner owner = new MicOwner();
        owner.release(() -> {});
        owner.release(() -> {});
        assertEquals(1, owner.releases());
        assertEquals(Integer.MIN_VALUE, owner.read(() -> 3));
    }

    @Test
    public void legacyPinWithoutTokenEntryNeedsRepair() {
        assertTrue(LegacyPair.needsRepair(true, false));
    }

    @Test
    public void knownTokenDoesNotNeedRepair() {
        assertFalse(LegacyPair.needsRepair(true, true));
        assertFalse(LegacyPair.needsRepair(false, false));
    }
}
