package app.bridgelink.android.protocol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 1.3.2 shared-folder safety (review items SF2-SF6, SF8, SF10). Real FolderFiles on a temp folder. */
public class FolderSyncTest {
    private static String sha(String text) {
        return Transfers.sha256Hex(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String b64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(File file) throws Exception {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    // SF4: the last agreed version tells who changed a file.
    @Test
    public void threeWayDecideTellsWhoChangedTheFile() {
        assertEquals(StageFive.Choice.TAKE, FolderSync.decide(false, true, "aa", "aa", false, "bb"));
        assertEquals(StageFive.Choice.KEEP, FolderSync.decide(false, true, "cc", "aa", false, "aa"));
        assertEquals(StageFive.Choice.CONFLICT, FolderSync.decide(false, true, "cc", "aa", false, "bb"));
        assertEquals(StageFive.Choice.CONFLICT, FolderSync.decide(false, true, "cc", null, false, "bb"));
        assertEquals(StageFive.Choice.SKIP, FolderSync.decide(false, true, "bb", "aa", false, "bb"));
        assertEquals(StageFive.Choice.TAKE, FolderSync.decide(false, false, "", null, false, "bb"));
        // Deleted here after both agreed: keep it deleted, do not download it again.
        assertEquals(StageFive.Choice.KEEP, FolderSync.decide(false, false, "", "bb", false, "bb"));
        assertTrue(FolderSync.deletedHere(false, "bb", "bb"));
        assertFalse(FolderSync.deletedHere(false, "aa", "bb"));
        // A local file that could not be read is never replaced.
        assertEquals(StageFive.Choice.SKIP, FolderSync.decide(false, true, "", "aa", false, "bb"));
        assertEquals(StageFive.Choice.SKIP, FolderSync.decide(true, true, "aa", "aa", false, "bb"));
        assertEquals(StageFive.Choice.DELETE, FolderSync.decide(false, true, "aa", "aa", true, "aa"));
        assertEquals(StageFive.Choice.KEEP, FolderSync.decide(false, true, "cc", "aa", true, "aa"));
    }

    @Test
    public void placementOverwritesOnlyTheAgreedVersion() {
        assertEquals(FolderSync.Place.WRITE, FolderSync.place(false, "", null, "bb"));
        assertEquals(FolderSync.Place.SAME, FolderSync.place(true, "bb", null, "bb"));
        assertEquals(FolderSync.Place.OVERWRITE, FolderSync.place(true, "aa", "aa", "bb"));
        assertEquals(FolderSync.Place.COPY_INCOMING, FolderSync.place(true, "aa", null, "bb"));
        assertEquals(FolderSync.Place.MOVE_LOCAL, FolderSync.place(true, "bb", null, "aa"));
        assertEquals(FolderSync.Place.COPY_INCOMING, FolderSync.place(true, "", "aa", "bb"));
        assertEquals(FolderSync.Place.MOVE_LOCAL, FolderSync.place(true, "cc", "aa", "bb"));
        assertEquals(FolderSync.Place.COPY_INCOMING, FolderSync.place(true, "aa", "cc", "bb"));
    }

    @Test
    public void editedFileOverwritesWhenTheLocalCopyIsUnchanged() throws Exception {
        File root = Files.createTempDirectory("bl-sf4").toFile();
        FolderFiles box = new FolderFiles(root);
        FolderSync.Stored[] landed = new FolderSync.Stored[1];
        assertNull(box.part("notes/a.txt", 0, 5, 10, sha("hello"), b64("hello"), null, landed));
        assertEquals("notes/a.txt", landed[0].path);
        landed[0] = null;
        assertNull(box.part("notes/a.txt", 0, 5, 11, sha("world"), b64("world"), sha("hello"), landed));
        assertEquals("world", read(new File(root, "notes/a.txt")));
        assertFalse(new File(root, "notes/a (BridgeLink conflict).txt").exists());
        assertEquals(sha("world"), landed[0].sha);
    }

    // SF5: a second conflict gets a new number; the first copy is never replaced, and the same bytes are not saved twice.
    @Test
    public void conflictCopiesAreNumberedAndNeverReplaced() throws Exception {
        File root = Files.createTempDirectory("bl-sf5").toFile();
        FolderFiles box = new FolderFiles(root);
        Files.write(new File(root, "a.txt").toPath(), "0000".getBytes(StandardCharsets.UTF_8));
        String local = sha("0000");
        List<String> losers = new ArrayList<>();
        for (int i = 0; losers.size() < 2; i++) {
            String body = "body" + i;
            if (sha(body).compareTo(local) > 0) losers.add(body);
        }
        assertNull(box.part("a.txt", 0, losers.get(0).length(), 1, sha(losers.get(0)), b64(losers.get(0))));
        assertNull(box.part("a.txt", 0, losers.get(1).length(), 1, sha(losers.get(1)), b64(losers.get(1))));
        assertNull(box.part("a.txt", 0, losers.get(0).length(), 1, sha(losers.get(0)), b64(losers.get(0))));
        assertEquals("0000", read(new File(root, "a.txt")));
        assertEquals(losers.get(0), read(new File(root, "a (BridgeLink conflict).txt")));
        assertEquals(losers.get(1), read(new File(root, "a (conflict 1).txt")));
        assertFalse("the same conflict is not saved twice", new File(root, "a (conflict 2).txt").exists());
    }

    @Test
    public void bothDevicesAgreeWhichVersionKeepsTheName() throws Exception {
        File phone = Files.createTempDirectory("bl-phone").toFile();
        File mac = Files.createTempDirectory("bl-mac").toFile();
        Files.write(new File(phone, "n.txt").toPath(), "phone edit".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(mac, "n.txt").toPath(), "mac edit".getBytes(StandardCharsets.UTF_8));
        assertNull(new FolderFiles(phone).part("n.txt", 0, 8, 1, sha("mac edit"), b64("mac edit")));
        assertNull(new FolderFiles(mac).part("n.txt", 0, 10, 1, sha("phone edit"), b64("phone edit")));
        assertEquals(read(new File(phone, "n.txt")), read(new File(mac, "n.txt")));
        assertEquals(read(new File(phone, "n (BridgeLink conflict).txt")), read(new File(mac, "n (BridgeLink conflict).txt")));
    }

    // SF6: a big file (storeFile path) keeps the local copy unless it is the agreed version.
    @Test
    public void bigFileMakesAConflictCopyUnlessLocalIsTheAgreedVersion() throws Exception {
        File root = Files.createTempDirectory("bl-sf6").toFile();
        FolderFiles box = new FolderFiles(root);
        Files.write(new File(root, "big.bin").toPath(), "mine".getBytes(StandardCharsets.UTF_8));
        File tmp = File.createTempFile("bl-big", ".bin");
        Files.write(tmp.toPath(), "theirs".getBytes(StandardCharsets.UTF_8));
        assertNull(box.storeFile("big.bin", tmp, null, null));
        List<String> texts = new ArrayList<>();
        texts.add(read(new File(root, "big.bin")));
        for (String name : FolderSync.conflictNames("big.bin")) {
            File copy = new File(root, name);
            if (copy.exists()) texts.add(read(copy));
        }
        assertTrue("both versions are kept", texts.contains("mine") && texts.contains("theirs"));
        File again = File.createTempFile("bl-big", ".bin");
        Files.write(again.toPath(), "newer".getBytes(StandardCharsets.UTF_8));
        String nowThere = read(new File(root, "big.bin"));
        assertNull(box.storeFile("big.bin", again, sha(nowThere), null));
        assertEquals("newer", read(new File(root, "big.bin")));
    }

    // SF3: sorted and capped the same way every time; the cap is reported.
    @Test
    public void scanIsSortedCappedAndSaysSo() throws Exception {
        File root = Files.createTempDirectory("bl-sf3").toFile();
        for (int i = 0; i < StageFive.FOLDER_CAP + 5; i++) {
            Files.write(new File(root, String.format("f%03d.txt", i)).toPath(), new byte[] {(byte) i});
        }
        FolderFiles box = new FolderFiles(root);
        FolderSync.Scan first = box.scanFull(null);
        FolderSync.Scan second = box.scanFull(null);
        assertTrue(first.capped);
        assertTrue(first.complete);
        assertEquals(StageFive.FOLDER_CAP, first.items.size());
        assertEquals("f000.txt", first.items.get(0).path);
        assertEquals(String.format("f%03d.txt", StageFive.FOLDER_CAP - 1), first.items.get(StageFive.FOLDER_CAP - 1).path);
        for (int i = 0; i < first.items.size(); i++) assertEquals(first.items.get(i).path, second.items.get(i).path);
        // A file past the cap is not "deleted": it is still on disk.
        List<StageFive.Entry> seen = new ArrayList<>(first.items);
        seen.add(new StageFive.Entry("f204.txt", 1, 1, "x", false));
        assertTrue(FolderSync.deletes(seen, first, box::exists).isEmpty());
    }

    // SF2: a folder that cannot be read, or suddenly looks empty, never sends deletes.
    @Test
    public void unreadableOrEmptiedFolderSendsNoDeletes() throws Exception {
        File root = Files.createTempDirectory("bl-sf2").toFile();
        Files.write(new File(root, "a.txt").toPath(), "a".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(root, "b.txt").toPath(), "b".getBytes(StandardCharsets.UTF_8));
        FolderFiles box = new FolderFiles(root);
        List<StageFive.Entry> seen = box.scanFull(null).items;
        new File(root, "a.txt").delete();
        List<StageFive.Entry> one = FolderSync.deletes(seen, box.scanFull(null), box::exists);
        assertEquals(1, one.size());
        assertEquals("a.txt", one.get(0).path);
        new File(root, "b.txt").delete();
        FolderSync.Scan empty = box.scanFull(null);
        assertTrue(FolderSync.deletes(seen, empty, box::exists).isEmpty());
        assertTrue(FolderSync.heldBack(seen, empty));
        assertTrue(root.delete());
        FolderSync.Scan gone = box.scanFull(null);
        assertFalse(gone.complete);
        assertTrue(FolderSync.deletes(seen, gone, box::exists).isEmpty());
    }

    // SF8: replaced and refused partials leave no temporary files.
    @Test
    public void partialsAreCleanedUp() throws Exception {
        File root = Files.createTempDirectory("bl-sf8").toFile();
        FolderFiles box = new FolderFiles(root);
        String body = "x".repeat(StageFive.PART + 10);
        String first = Base64.getEncoder().encodeToString(body.substring(0, StageFive.PART).getBytes(StandardCharsets.UTF_8));
        assertNull(box.part("a.txt", 0, body.length(), 1, sha(body), first));
        assertNull(box.part("a.txt", 0, body.length(), 1, sha(body), first));
        File[] parts = new File(root, ".incoming").listFiles();
        assertEquals("a restarted file keeps one partial", 1, parts.length);
        assertEquals("Refused a shared file.", box.part("a.txt", 5, body.length(), 1, sha(body), b64("zz")));
        assertEquals(0, new File(root, ".incoming").listFiles().length);
        assertNull(box.part("a.txt", 0, body.length(), 1, sha(body), first));
        box.dropPartials();
        assertEquals(0, new File(root, ".incoming").listFiles().length);
        assertNull(box.part("a.txt", 0, body.length(), 1, sha(body), first));
        new FolderFiles(root);
        assertEquals("a new folder object clears old partials", 0, new File(root, ".incoming").listFiles().length);
    }

    // SF1 support: the saved list and agreed versions belong to one folder (and one Mac folder).
    @Test
    public void savedListsBelongToOneFolder() {
        String seen = FolderSync.wrapSeen("root1", "a.txt\t1\t1\taa");
        assertEquals("a.txt\t1\t1\taa", FolderSync.seenBody(seen, "root1"));
        assertEquals("", FolderSync.seenBody(seen, "root2"));
        assertEquals("1.3.1 lists have no header and start fresh", "", FolderSync.seenBody("a.txt\t1\t1\taa", "root1"));
        Map<String, String> base = new HashMap<>();
        base.put("notes/a\tb.txt", "aa");
        base.put("b.txt", "bb");
        String raw = FolderSync.encodeBase("phone", "mac", base);
        Map<String, String> back = FolderSync.decodeBase(raw, "phone", "mac");
        assertEquals("bb", back.get("b.txt"));
        assertTrue(FolderSync.decodeBase(raw, "phone", "otherMac").isEmpty());
        assertTrue(FolderSync.decodeBase(raw, "otherFolder", "mac").isEmpty());
        assertEquals(16, FolderSync.rootId("/sdcard/Documents/BridgeLink Shared").length());
    }

    // SF10: a tab survives the list escape, and a name the other side would rename is left out of the scan.
    @Test
    public void oddNamesAreKeptOrLeftOutNeverMisnamed() throws Exception {
        assertEquals("a\tb", StageFive.unescapeField(StageFive.escapeField("a\tb")));
        List<StageFive.Sms> sms = StageFive.decodeSms(StageFive.encodeSms(List.of(new StageFive.Sms("1", "12345", "x\ty", true, 0, 1))));
        assertEquals("x\ty", sms.get(0).body);
        File root = Files.createTempDirectory("bl-sf10").toFile();
        Files.write(new File(root, "tab\tname.txt").toPath(), "t".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(root, "ok.txt").toPath(), "o".getBytes(StandardCharsets.UTF_8));
        FolderSync.Scan scan = new FolderFiles(root).scanFull(null);
        assertEquals(1, scan.items.size());
        assertEquals("ok.txt", scan.items.get(0).path);
    }
}
