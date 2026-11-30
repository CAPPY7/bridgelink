package app.bridgelink.android.protocol;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Protocol tests moved out of ProtocolTest so that file stays under 900 lines. */
public class ProtocolTailTest {
    @Test
    public void releaseCompare() {
        assertEquals(1, ReleaseCheck.compare("0.13.0", "1.0.0"));
        assertEquals(0, ReleaseCheck.compare("1.0.0", "1.0.0"));
        assertEquals(-1, ReleaseCheck.compare("1.1.0", "1.0.0"));
        assertEquals(0, ReleaseCheck.compare("1.0", "1.0.0"));
        assertEquals("1.0.0", ReleaseCheck.shortVersion("<item sparkle:shortVersionString=\"1.0.0\" sparkle:version=\"13\">"));
        assertEquals("", ReleaseCheck.shortVersion("nope"));
    }

    @Test
    public void newFingerprintNeverSendsTheOldToken() {
        String oldToken = "tokentokentoken1";
        PairGate changed = PairGate.offer("aa11aa11aa11aa11", oldToken, "bb22bb22bb22bb22", "192.168.1.9");
        assertTrue(changed.askFirst);
        assertTrue(changed.differentMac);
        assertEquals("", changed.tokenAfterAccept);
        assertEquals("aa11aa11aa11aa11", changed.parkFingerprint);
        assertEquals("Pair new Mac", changed.button);
        HelloPlan leaked = HelloPlan.decide("Pixel", "123456", changed.tokenAfterAccept, "bb22bb22bb22bb22", "bb22bb22bb22bb22", "nonce");
        assertNotNull(leaked.payload);
        assertFalse(leaked.payload.has("token"));
        assertEquals("", PairGate.helloToken("aa11aa11aa11aa11", oldToken, "bb22bb22bb22bb22"));
        assertEquals("", PairGate.helloToken("bb22bb22bb22bb22", changed.tokenAfterAccept, "bb22bb22bb22bb22"));

        PairGate same = PairGate.offer("aa11aa11aa11aa11", oldToken, "AA11AA11AA11AA11", "Office");
        assertTrue(same.askFirst);
        assertFalse(same.differentMac);
        HelloPlan kept = HelloPlan.decide("Pixel", "", same.tokenAfterAccept, "aa11aa11aa11aa11", "aa11aa11aa11aa11", "nonce");
        assertEquals(oldToken, kept.payload.get("token").getAsString());

        String book = MacTokens.put("{}", "aa11aa11aa11aa11", oldToken);
        book = MacTokens.put(book, "bb22bb22bb22bb22", "othertokentoken2");
        assertEquals(oldToken, MacTokens.tokenFor(book, "AA11AA11AA11AA11"));
        assertEquals("othertokentoken2", MacTokens.tokenFor(book, "bb22bb22bb22bb22"));
        assertEquals("", MacTokens.tokenFor(MacTokens.remove(book, "aa11aa11aa11aa11"), "aa11aa11aa11aa11"));
    }

    @Test
    public void oldRelayMessageIsIgnored() throws Exception {
        String json = "{\"v\":1,\"id\":\"old1\",\"type\":\"relay_auth\",\"from\":\"android\",\"ts\":1000,\"payload\":{\"body\":\"x\"}}";
        Envelope envelope = Envelope.parse(json);
        assertTrue(OldMessages.ignore(envelope.type));
        assertTrue(OldMessages.ignore("auto"));
        assertTrue(OldMessages.ignore("auto_rules"));
        assertTrue(OldMessages.ignore("open_app"));
        assertFalse(FeatureMessages.known(envelope.type));
        Envelope fromOld = null;
        try {
            fromOld = Envelope.parse(json.replace("\"android\"", "\"relay\""));
        } catch (IllegalArgumentException refused) {
            assertEquals("Bad sender", refused.getMessage());
        }
        assertNull(fromOld);
        assertTrue(OldMessages.ignoreSender("relay"));
        assertFalse(OldMessages.ignoreSender("android"));
    }

    @Test
    public void folderWatchWaitsAndStaysQuietWhenPaused() {
        long due = StageFive.folderPushAt(1_000L);
        assertEquals(61_000L, due);
        assertFalse(StageFive.folderWatchDue(true, true, false, due, 60_999L));
        assertTrue(StageFive.folderWatchDue(true, true, false, due, 61_000L));
        assertFalse(StageFive.folderWatchDue(false, true, false, due, 61_000L));
        assertFalse(StageFive.folderWatchDue(true, false, false, due, 61_000L));
        assertFalse(StageFive.folderWatchDue(true, true, true, due, 61_000L));
        assertFalse(StageFive.folderUsesChunks(32L * 1024 * 1024));
        assertTrue(StageFive.folderUsesChunks(32L * 1024 * 1024 + 1));
        assertFalse(StageFive.folderUsesChunks(Transfers.MAX_BYTES + 1));
        assertFalse(StageFive.folderAccept(false, true, false));
        assertFalse(StageFive.folderAccept(true, false, false));
        assertFalse(StageFive.folderAccept(true, true, true));
        assertTrue(StageFive.folderAccept(true, true, false));
    }

}
