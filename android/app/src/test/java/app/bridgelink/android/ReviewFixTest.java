package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;

import com.google.gson.JsonObject;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.FolderSync;
import app.bridgelink.android.protocol.MirrorGate;
import app.bridgelink.android.protocol.PhotoRules;
import app.bridgelink.android.protocol.ServiceStart;
import app.bridgelink.android.protocol.StageFive;
import app.bridgelink.android.protocol.Transfers;

/** 1.3.2 review fixes, driven through the real PhoneFolder, MirrorCast, CamCast, services, and Prefs. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class ReviewFixTest {
    private final List<String[]> frames = Collections.synchronizedList(new ArrayList<>());
    private final List<String> lines = Collections.synchronizedList(new ArrayList<>());
    private final List<String> threads = Collections.synchronizedList(new ArrayList<>());
    private Application app;
    private File dir;
    private PhoneFolder folder;

    @Before
    public void setUp() throws Exception {
        app = ApplicationProvider.getApplicationContext();
        new File(app.getFilesDir(), "folder-seen.txt").delete();
        new File(app.getFilesDir(), "folder-base.txt").delete();
        dir = FolderPlace.defaultDir(app);
        File[] old = dir.listFiles();
        if (old != null) for (File file : old) deleteAll(file);
        folder = new PhoneFolder(app, new PhoneFive.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
                threads.add(Thread.currentThread().getName());
                frames.add(new String[] {type, text(payload, "path"), text(payload, "sha"), text(payload, "body"), text(payload, "root")});
            }

            @Override
            public void status(String line) {
                lines.add(line);
            }
        }, new PhoneFolder.Host() {
            @Override
            public boolean flag(String name) {
                return "folder".equals(name);
            }

            @Override
            public void setFlag(String name, boolean on) {
            }
        });
    }

    @After
    public void tearDown() {
        MirrorGate.end(null);
    }

    // SF1: a new folder never turns the old list into deletes on the Mac.
    @Test
    public void switchingFolderSendsNoDeletes() throws Exception {
        write("a.txt", "a");
        write("b.txt", "b");
        push();
        assertEquals(0, count("folder_delete"));
        folder.reloadFolder();
        new File(dir, "a.txt").delete();
        new File(dir, "b.txt").delete();
        write("c.txt", "c");
        push();
        assertEquals("the old folder's files must not be deleted on the Mac", 0, count("folder_delete"));
        assertTrue(last("folder_index")[3].contains("c.txt"));
    }

    // A real delete still reaches the Mac, so the safety rules did not switch syncing off.
    @Test
    public void realDeleteStillSendsADelete() throws Exception {
        write("a.txt", "a");
        write("b.txt", "b");
        push();
        new File(dir, "a.txt").delete();
        push();
        assertEquals(1, count("folder_delete"));
        assertEquals("a.txt", last("folder_delete")[1]);
        assertFalse(last("folder_index")[4].isEmpty());
    }

    // SF2: an emptied or missing folder sends no deletes and says why.
    @Test
    public void emptiedOrMissingFolderSendsNoDeletes() throws Exception {
        write("a.txt", "a");
        write("b.txt", "b");
        push();
        new File(dir, "a.txt").delete();
        new File(dir, "b.txt").delete();
        push();
        assertEquals(0, count("folder_delete"));
        assertTrue(lines.contains(FolderSync.UNREADABLE_LINE));
        write("a.txt", "a");
        write("b.txt", "b");
        push();
        assertEquals("files that came back are not deleted", 0, count("folder_delete"));
        deleteAll(dir);
        push();
        assertEquals(0, count("folder_delete"));
    }

    // SF3: over the cap, the user is told and no file past the cap is reported deleted.
    @Test
    public void capIsReportedAndNeverDeletes() throws Exception {
        for (int i = 0; i <= StageFive.FOLDER_CAP; i++) write(String.format("f%03d.txt", i), "x" + i);
        push();
        assertTrue(lines.contains(FolderSync.CAP_LINE));
        write("a-first.txt", "pushes the last file past the cap");
        push();
        assertEquals(0, count("folder_delete"));
        assertEquals(StageFive.FOLDER_CAP, StageFive.decodeIndex(last("folder_index")[3]).size());
    }

    // SF4: once both sides agreed, a Mac edit replaces the phone file instead of making a conflict copy.
    @Test
    public void macEditUpdatesTheFile() throws Exception {
        write("n.txt", "v1");
        folder.onIndex(line("n.txt", "v1"), "macroot");
        folder.drainWork();
        assertEquals(0, count("folder_want"));
        folder.onIndex(line("n.txt", "v2"), "macroot");
        folder.drainWork();
        assertEquals(1, count("folder_want"));
        folder.onPart(part("n.txt", "v2"));
        folder.drainWork();
        assertEquals("v2", read("n.txt"));
        for (String name : FolderSync.conflictNames("n.txt")) assertFalse(new File(dir, name).exists());
    }

    // SF4: a phone edit is not overwritten by the Mac's older copy.
    @Test
    public void phoneEditIsKeptWhenTheMacHasTheOldVersion() throws Exception {
        write("n.txt", "v1");
        folder.onIndex(line("n.txt", "v1"), "macroot");
        folder.drainWork();
        write("n.txt", "phone v2");
        folder.onIndex(line("n.txt", "v1"), "macroot");
        folder.drainWork();
        assertEquals(0, count("folder_want"));
        assertEquals("phone v2", read("n.txt"));
    }

    // Deleted on the phone after both agreed: ask the Mac to delete its unchanged copy, never download it back.
    @Test
    public void phoneDeleteIsNotUndone() throws Exception {
        write("a.txt", "a");
        write("keep.txt", "k");
        folder.onIndex(line("a.txt", "a") + "\n" + line("keep.txt", "k"), "macroot");
        folder.drainWork();
        new File(dir, "a.txt").delete();
        folder.onIndex(line("a.txt", "a") + "\n" + line("keep.txt", "k"), "macroot");
        folder.drainWork();
        assertEquals(0, count("folder_want"));
        assertEquals("a.txt", last("folder_delete")[1]);
    }

    // SF7: scans and hashing run on the folder thread, not the caller (main or link reader).
    @Test
    public void folderWorkLeavesTheCallingThread() throws Exception {
        write("a.txt", "a");
        folder.pushIndex();
        folder.drainWork();
        assertNotNull(last("folder_index"));
        assertTrue(threads.contains("bridgelink-folder-work"));
        assertFalse(threads.contains(Thread.currentThread().getName()));
    }

    // SF10: a file over 4 GB in the Mac's list is skipped with a reason, not requested.
    @Test
    public void overFourGigabytesIsSkipped() throws Exception {
        long huge = Transfers.MAX_BYTES + 1;
        folder.onIndex("huge.bin\t" + huge + "\t1\t" + "ab".repeat(32), "macroot");
        folder.drainWork();
        assertEquals(0, count("folder_want"));
        assertTrue(lines.contains(FolderSync.TOO_BIG));
    }

    // M1 + ST2: control stops the moment sharing stops on the phone.
    @Test
    public void controlStopsWhenThePhoneStopsSharing() throws Exception {
        MirrorCast cast = new MirrorCast();
        AtomicReference<String> told = new AtomicReference<>();
        cast.setEnded((which, reason) -> told.set(reason));
        setLive(true);
        MirrorGate.begin(cast);
        assertTrue(MirrorService.active());
        cast.projectionStopped();
        assertFalse("control must close before the service finishes", MirrorService.active());
        ShadowLooper.idleMainLooper();
        assertEquals(MirrorWords.STOPPED_ON_PHONE, told.get());
        List<String[]> six = new ArrayList<>();
        PhoneSix phone = new PhoneSix(app, new PhoneSix.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
                six.add(new String[] {type, text(payload, "code")});
            }

            @Override
            public void status(String line) {
            }
        }, new PhoneSix.Gates() {
            @Override
            public boolean paired() {
                return true;
            }

            @Override
            public String flags() {
                return "control=1";
            }

            @Override
            public boolean mirrorActive() {
                return MirrorService.active();
            }
        });
        JsonObject tap = new JsonObject();
        tap.addProperty("kind", "tap");
        tap.addProperty("x", "10");
        tap.addProperty("y", "10");
        phone.handle(Envelope.parse(Envelope.make("control", "mac", tap).toJsonString()));
        boolean refused = false;
        for (String[] f : six) if ("error".equals(f[0]) && "control_off".equals(f[1])) refused = true;
        assertTrue(refused);
        setLive(false);
    }

    // M1 + M2: the service drops the notification and stops; an older session cannot stop a newer one (M4).
    @Test
    public void serviceStopsOnlyForItsOwnSession() throws Exception {
        org.robolectric.android.controller.ServiceController<MirrorService> controller = Robolectric.buildService(MirrorService.class).create();
        MirrorService service = controller.get();
        MirrorCast mine = new MirrorCast();
        MirrorCast old = new MirrorCast();
        java.lang.reflect.Field field = MirrorService.class.getDeclaredField("cast");
        field.setAccessible(true);
        field.set(service, mine);
        setLive(true);
        MirrorGate.begin(mine);
        service.onCastEnded(old, "old");
        assertFalse(MirrorGate.end(old));
        assertTrue(MirrorService.active());
        service.onCastEnded(mine, MirrorWords.ENCODER_DIED);
        assertFalse(MirrorService.active());
        assertTrue(Shadows.shadowOf(service).isStoppedBySelf());
    }

    // W1 + W2: a camera lost on the phone stops the service and the Mac is told why.
    @Test
    public void lostCameraStopsTheServiceAndTellsTheMac() throws Exception {
        CamCast cast = new CamCast();
        AtomicReference<String> told = new AtomicReference<>();
        cast.setEnded((which, reason) -> told.set(reason));
        cast.cameraLost(MirrorWords.CAMERA_LOST);
        ShadowLooper.idleMainLooper();
        assertEquals(MirrorWords.CAMERA_LOST, told.get());
        org.robolectric.android.controller.ServiceController<CamService> controller = Robolectric.buildService(CamService.class).create();
        CamService service = controller.get();
        java.lang.reflect.Field field = CamService.class.getDeclaredField("cast");
        field.setAccessible(true);
        field.set(service, cast);
        service.onCastEnded(new CamCast(), "not mine");
        assertFalse(Shadows.shadowOf(service).isStoppedBySelf());
        service.onCastEnded(cast, MirrorWords.CAMERA_LOST);
        assertTrue(Shadows.shadowOf(service).isStoppedBySelf());
        List<String[]> six = new ArrayList<>();
        PhoneSix phone = new PhoneSix(app, new PhoneSix.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
                six.add(new String[] {type, text(payload, "body")});
            }

            @Override
            public void status(String line) {
            }
        });
        phone.tellStopped("cam_stop", MirrorWords.CAMERA_LOST);
        assertEquals("cam_stop", six.get(0)[0]);
        assertEquals(MirrorWords.CAMERA_LOST, six.get(0)[1]);
    }

    // M5: a refused mic no longer stops the camera service before it is promoted.
    @Test
    public void refusedMicKeepsTheCamera() {
        assertFalse(ServiceStart.micOn(true, false));
        assertTrue(ServiceStart.cameraReady(true, ServiceStart.micOn(true, false), false));
        assertTrue(ServiceStart.micOn(true, true));
    }

    // PH2: same-second photos keep one order that matches the phone query.
    @Test
    public void sameSecondPhotosKeepOneOrder() {
        List<PhotoRules.Shot> shots = new ArrayList<>();
        for (int i = 1; i <= 40; i++) shots.add(new PhotoRules.Shot(Integer.toString(i), 100));
        Collections.shuffle(shots, new java.util.Random(7));
        List<PhotoRules.Shot> first = PhotoRules.newestFirst(shots);
        Collections.shuffle(shots, new java.util.Random(9));
        List<PhotoRules.Shot> second = PhotoRules.newestFirst(shots);
        for (int i = 0; i < first.size(); i++) assertEquals(first.get(i).id, second.get(i).id);
        assertEquals("40", first.get(0).id);
        assertEquals("date_added DESC, _id DESC", PhotoRules.ORDER);
    }

    // PH3: many photo requests use one sender thread.
    @Test
    public void manyPhotoRequestsUseOneThread() throws Exception {
        org.robolectric.android.controller.ServiceController<LinkService> controller = Robolectric.buildService(LinkService.class);
        java.lang.reflect.Method attach = controller.getClass().getDeclaredMethod("attach");
        attach.setAccessible(true);
        attach.invoke(controller);
        LinkService core = controller.get();
        for (int i = 0; i < 20; i++) core.desk.sendPhoto("content://media/external/images/media/" + i);
        Thread.sleep(200);
        int count = 0;
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if ("bridgelink-photo".equals(thread.getName())) count++;
        }
        assertTrue("photo sends must share one thread, saw " + count, count <= 1);
    }

    // ST1: a saved pairing that cannot be opened is reported instead of looking silently unpaired.
    @Test
    public void unreadablePairingIsReported() throws Exception {
        java.lang.reflect.Field cached = Prefs.class.getDeclaredField("cached");
        cached.setAccessible(true);
        cached.set(null, null);
        SharedPreferences raw = app.getSharedPreferences("bridgelink_box", Context.MODE_PRIVATE);
        raw.edit().putString(Prefs.TOKEN, "not-a-sealed-token").commit();
        assertEquals("", Prefs.open(app).getString(Prefs.TOKEN, ""));
        assertTrue(Prefs.tokenUnreadable());
        raw.edit().remove(Prefs.TOKEN).commit();
    }

    private void push() throws Exception {
        folder.pushIndex();
        folder.drainWork();
    }

    private static void setLive(boolean on) throws Exception {
        java.lang.reflect.Field live = MirrorService.class.getDeclaredField("live");
        live.setAccessible(true);
        live.set(null, on);
    }

    private void write(String name, String body) throws Exception {
        File file = new File(dir, name);
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        Files.write(file.toPath(), body.getBytes(StandardCharsets.UTF_8));
    }

    private String read(String name) throws Exception {
        return new String(Files.readAllBytes(new File(dir, name).toPath()), StandardCharsets.UTF_8);
    }

    private static String line(String path, String body) {
        return path + "\t" + body.length() + "\t1\t" + Transfers.sha256Hex(body.getBytes(StandardCharsets.UTF_8));
    }

    private static Envelope part(String path, String body) throws Exception {
        JsonObject payload = new JsonObject();
        payload.addProperty("path", path);
        payload.addProperty("offset", "0");
        payload.addProperty("size", Integer.toString(body.length()));
        payload.addProperty("mtime", "1");
        payload.addProperty("sha", Transfers.sha256Hex(body.getBytes(StandardCharsets.UTF_8)));
        payload.addProperty("data", Base64.getEncoder().encodeToString(body.getBytes(StandardCharsets.UTF_8)));
        return Envelope.parse(Envelope.make("folder_part", "mac", payload).toJsonString());
    }

    private int count(String type) {
        int n = 0;
        synchronized (frames) {
            for (String[] f : frames) if (type.equals(f[0])) n++;
        }
        return n;
    }

    private String[] last(String type) {
        String[] found = null;
        synchronized (frames) {
            for (String[] f : frames) if (type.equals(f[0])) found = f;
        }
        return found;
    }

    private static String text(JsonObject payload, String key) {
        return payload.has(key) ? payload.get(key).getAsString() : "";
    }

    private static void deleteAll(File file) {
        File[] kids = file.listFiles();
        if (kids != null) for (File kid : kids) deleteAll(kid);
        file.delete();
    }
}
