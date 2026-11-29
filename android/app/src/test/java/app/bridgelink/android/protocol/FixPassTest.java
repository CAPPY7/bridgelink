package app.bridgelink.android.protocol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Rules for the 1.1.1 fix pass. No Android services. */
public class FixPassTest {
    @Test
    public void pairedWithNoConfirmSavesNothing() {
        PairPath.Result none = PairPath.onPaired(PairPath.Kind.NONE, "tokentokentoken1", "aa", "bb");
        assertFalse(none.accept);
        assertNull(none.token);
        assertNull(none.fingerprint);
        assertEquals(PairPath.REJECT, none.error);
    }

    @Test
    public void pairedAfterSasConfirmSavesTokenAndFingerprint() {
        PairPath.Result yes = PairPath.onPaired(PairPath.Kind.SAS_CONFIRMED, "tokentokentoken1", "abc123", "");
        assertTrue(yes.accept);
        assertEquals("tokentokentoken1", yes.token);
        assertEquals("abc123", yes.fingerprint);
    }

    @Test
    public void pairedAfterQrProofSavesTokenAndFingerprint() {
        PairPath.Result yes = PairPath.onPaired(PairPath.Kind.QR_PROOF, "tokentokentoken1", "abc123", "saved");
        assertTrue(yes.accept);
        assertEquals("tokentokentoken1", yes.token);
        assertEquals("abc123", yes.fingerprint);
        assertFalse(PairPath.mayPin(PairPath.Kind.KNOWN_TOKEN));
        assertTrue(PairPath.mayPin(PairPath.Kind.QR_PROOF));
    }

    @Test
    public void messagesBeforePairingAreDropped() {
        assertTrue(PairPath.dropBeforePair(false, "clipboard"));
        assertTrue(PairPath.dropBeforePair(false, "link"));
        assertTrue(PairPath.dropBeforePair(false, "control"));
        assertTrue(PairPath.dropBeforePair(false, "folder"));
        assertFalse(PairPath.dropBeforePair(false, "paired"));
        assertFalse(PairPath.dropBeforePair(false, "sas"));
        assertFalse(PairPath.dropBeforePair(false, "sas_reveal"));
        assertFalse(PairPath.dropBeforePair(false, "pong"));
        assertFalse(PairPath.dropBeforePair(true, "clipboard"));
    }

    @Test
    public void controlStaysOffUntilThePhoneAllowsIt() {
        assertFalse(ControlGate.allow(true, Features.enabled("", "control", false), true));
        assertFalse(ControlGate.allow(false, true, true));
        assertFalse(ControlGate.allow(true, true, false));
        assertTrue(ControlGate.allow(true, true, true));
    }

    @Test
    public void aSharedPhotoIsAFile() {
        assertTrue(ShareRoute.fileSend("android.intent.action.SEND", "image/jpeg"));
        assertFalse(ShareRoute.fileSend("android.intent.action.SEND", "text/plain"));
    }

    @Test
    public void theMacCannotTurnAPhoneSwitchOn() {
        assertFalse(RemoteSwitch.allowOn(true));
        assertTrue(RemoteSwitch.allowOn(false));
    }

    @Test
    public void clipboardStartsOff() {
        assertFalse(Features.enabled(null, "clipboard", false));
        assertFalse(Features.enabled("", "clipboard", false));
        assertTrue(Features.enabled("clipboard=1", "clipboard", false));
    }

    @Test
    public void photoSampleSizeKeepsTheLongSideUnderTheCap() {
        assertEquals(1, PhotoScale.sampleSize(800, 600, PhotoScale.MAX_SIDE));
        assertEquals(2, PhotoScale.sampleSize(3000, 2000, PhotoScale.MAX_SIDE));
        assertEquals(8, PhotoScale.sampleSize(9000, 1000, PhotoScale.MAX_SIDE));
    }

    @Test
    public void aMissingHistoryFileIsNotOpened() {
        assertEquals(HistoryReplay.GONE, HistoryReplay.blocked("file", "", false));
        assertEquals(HistoryReplay.GONE, HistoryReplay.blocked("file", "/tmp/gone.bin", false));
        assertNull(HistoryReplay.blocked("file", "/tmp/here.bin", true));
        assertNull(HistoryReplay.blocked("text", "", false));
    }

    @Test
    public void theMicStopsWhenTheCameraStops() {
        assertFalse(MicGuard.read(false, true));
        assertFalse(MicGuard.read(true, false));
        assertTrue(MicGuard.read(true, true));
    }

    @Test
    public void twoConflictsGetTwoNames() throws Exception {
        File root = Files.createTempDirectory("bl-conflict").toFile();
        FolderFiles files = new FolderFiles(root);
        File first = File.createTempFile("bl-a", ".txt");
        File second = File.createTempFile("bl-b", ".txt");
        File third = File.createTempFile("bl-c", ".txt");
        Files.write(first.toPath(), "one".getBytes(StandardCharsets.UTF_8));
        Files.write(second.toPath(), "two".getBytes(StandardCharsets.UTF_8));
        Files.write(third.toPath(), "three".getBytes(StandardCharsets.UTF_8));
        assertNull(files.storeFile("notes/a.txt", first));
        assertNull(files.storeFile("notes/a.txt", second));
        assertNull(files.storeFile("notes/a.txt", third));
        assertTrue(new File(root, "notes/a.txt").isFile());
        assertTrue(new File(root, "notes/a (BridgeLink conflict).txt").isFile());
        assertTrue(new File(root, "notes/a (conflict 1).txt").isFile());
    }

    @Test
    public void resolveDoesNotCreateAFolder() throws Exception {
        File root = Files.createTempDirectory("bl-resolve").toFile();
        FolderFiles files = new FolderFiles(root);
        assertEquals(-1, files.sizeOf("new/missing.txt"));
        assertFalse(new File(root, "new").exists());
    }

    @Test
    public void aSendWaitsForARealAck() {
        assertTrue(WindowWait.ready(100, -1, 1000));
        assertFalse(WindowWait.ready(2000, -1, 1000));
        assertTrue(WindowWait.ready(2000, 1500, 1000));
        assertTrue(WindowWait.stale(10, 20));
        assertFalse(WindowWait.stale(30, 20));
    }

    @Test
    public void torchNeedsACameraThatHasAFlash() {
        assertFalse(TorchPick.usable(true, Boolean.FALSE));
        assertFalse(TorchPick.usable(true, null));
        assertTrue(TorchPick.usable(true, Boolean.TRUE));
        assertTrue(TorchPick.usable(false, Boolean.FALSE));
    }
}
