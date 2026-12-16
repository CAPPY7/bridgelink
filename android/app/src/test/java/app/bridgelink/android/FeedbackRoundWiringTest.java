package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.Uri;
import android.service.notification.StatusBarNotification;

import androidx.test.core.app.ApplicationProvider;

import com.google.gson.JsonObject;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.SharedFolderGate;
import app.bridgelink.android.protocol.ToastWords;
import app.bridgelink.android.protocol.TransferEnd;
import app.bridgelink.android.protocol.TransferMath;
import app.bridgelink.android.protocol.TransferWords;
import app.bridgelink.android.protocol.Transfers;

/** Round feedback2 (owner's 1.3.4 test): file progress, Cancel and Save-as on the phone, through the real handlers. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class FeedbackRoundWiringTest {
    private java.util.concurrent.ExecutorService historyPool;
    private java.util.Set<Long> historyBefore;

    /** Other tests count History rows, so remember which rows existed before this test. */
    @org.junit.Before
    public void rememberHistory() throws Exception {
        MainActivity.visible = false;
        historyPool = java.util.concurrent.Executors.newSingleThreadExecutor();
        historyBefore = historyIds();
    }

    private java.util.Set<Long> historyIds() throws Exception {
        android.content.Context app = ApplicationProvider.getApplicationContext();
        java.util.Set<Long> ids = new java.util.HashSet<>();
        for (HistoryEntry row : historyPool.submit(() -> HistoryDatabase.get(app).history().search("%", 500, 0)).get()) {
            ids.add(row.id);
        }
        return ids;
    }

    @After
    public void reset() throws Exception {
        MainActivity.visible = false;
        SharedFolderGate.ON = false;
        // Remove only the rows this test wrote, after they have landed.
        try {
            Thread.sleep(300);
            for (Long id : historyIds()) {
                if (!historyBefore.contains(id)) {
                    historyPool.submit(() -> HistoryDatabase.get(ApplicationProvider.getApplicationContext()).history().delete(id)).get();
                }
            }
        } finally {
            historyPool.shutdown();
        }
    }

    private static String begin(String id, String name, long size) {
        JsonObject payload = new JsonObject();
        payload.addProperty("id", id);
        payload.addProperty("name", name);
        payload.addProperty("size", Long.toString(size));
        payload.addProperty("from", "0");
        return Envelope.make("file_begin", "mac", payload).toJsonString();
    }

    private static String chunk(String id, long offset, byte[] data) {
        JsonObject payload = new JsonObject();
        payload.addProperty("id", id);
        payload.addProperty("offset", Long.toString(offset));
        payload.addProperty("data", Base64.getEncoder().encodeToString(data));
        return Envelope.make("file_chunk", "mac", payload).toJsonString();
    }

    private static String end(String id, byte[] all) {
        JsonObject payload = new JsonObject();
        payload.addProperty("id", id);
        payload.addProperty("sha256", Transfers.sha256Hex(all));
        return Envelope.make("file_end", "mac", payload).toJsonString();
    }

    private static String cancel(String id) {
        JsonObject payload = new JsonObject();
        payload.addProperty("id", id);
        return Envelope.make("file_cancel", "mac", payload).toJsonString();
    }

    /** The phone reads Mac lines on its socket thread, never the main thread. */
    private static void read(LinkReceive receive, String line) throws Exception {
        Thread reader = new Thread(() -> receive.onLine(line), "test-reader");
        reader.start();
        reader.join(5000);
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
    }

    private static List<Intent> events() {
        Application app = ApplicationProvider.getApplicationContext();
        List<Intent> out = new ArrayList<>();
        for (Intent event : Shadows.shadowOf(app).getBroadcastIntents()) {
            if (LinkCore.EVENT.equals(event.getAction())) out.add(event);
        }
        return out;
    }

    @Test
    public void aFileFromTheMacShowsProgressOnThePhoneAndClearsWhenSaved() throws Exception {
        LinkService core = attachedService();
        connectFakeMac(core);
        core.files = new FileBridge(core);
        core.paired = true;
        byte[] bytes = new byte[100_000];
        for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) (i % 199);
        LinkReceive receive = new LinkReceive(core);
        String id = "fb201";
        read(receive, begin(id, "movie.bin", bytes.length));
        assertTrue("the phone did not start a receive card", core.receivePace.active());
        int start = events().size();
        for (int at = 0; at < bytes.length; at += Transfers.CHUNK) {
            int stop = Math.min(bytes.length, at + Transfers.CHUNK);
            read(receive, chunk(id, at, java.util.Arrays.copyOfRange(bytes, at, stop)));
        }
        boolean bar = false;
        List<Intent> all = events();
        for (Intent event : all.subList(start, all.size())) {
            String transfer = event.getStringExtra(LinkCore.EXTRA_TRANSFER);
            String status = event.getStringExtra(LinkCore.EXTRA_STATUS);
            if (transfer != null && transfer.startsWith("100%") && transfer.contains("left")
                    && "Receiving movie.bin — 100%".equals(status)) bar = true;
        }
        assertTrue("no percent bar with 'left' for a file from the Mac", bar);
        read(receive, end(id, bytes));
        try {
            Intent saved = null;
            for (Intent event : events()) {
                String status = event.getStringExtra(LinkCore.EXTRA_STATUS);
                if (status != null && status.startsWith("Saved movie")) saved = event;
            }
            assertNotNull("no Saved line", saved);
            assertEquals("the card did not clear", TransferEnd.CLEAR, saved.getStringExtra(LinkCore.EXTRA_TRANSFER));
            assertFalse(core.receivePace.active());
        } finally {
            closeFake(core);
        }
    }

    @Test
    public void cancelOnThePhoneStopsAFileFromTheMacOnBothSides() throws Exception {
        LinkService core = attachedService();
        java.io.ByteArrayOutputStream wire = connectFakeMac(core);
        core.files = new FileBridge(core);
        core.paired = true;
        LinkReceive receive = new LinkReceive(core);
        String id = "fb202";
        read(receive, begin(id, "big.bin", 500_000));
        read(receive, chunk(id, 0, new byte[Transfers.CHUNK]));
        assertNotNull(core.files.progress(id));
        // The phone's Cancel button sends "cancel-file" to the service, which calls this.
        core.receivePace.cancelAll();
        assertNull("the partial file was kept", core.files.progress(id));
        boolean told = false;
        for (int i = 0; i < 50 && !told; i++) {
            synchronized (wire) {
                told = new String(wire.toByteArray(), StandardCharsets.ISO_8859_1).contains("file_cancel");
            }
            if (!told) Thread.sleep(40);
        }
        assertTrue("the Mac was not told to stop", told);
        Intent last = events().get(events().size() - 1);
        assertEquals(TransferWords.stopped("big.bin"), last.getStringExtra(LinkCore.EXTRA_STATUS));
        assertEquals(TransferEnd.CLEAR, last.getStringExtra(LinkCore.EXTRA_TRANSFER));
        closeFake(core);
    }

    @Test
    public void cancelOnTheMacClearsThePhoneCard() throws Exception {
        LinkService core = attachedService();
        connectFakeMac(core);
        core.files = new FileBridge(core);
        core.paired = true;
        LinkReceive receive = new LinkReceive(core);
        read(receive, begin("fb203", "a.bin", 90_000));
        read(receive, cancel("fb203"));
        Intent last = events().get(events().size() - 1);
        assertEquals("The Mac stopped the file", last.getStringExtra(LinkCore.EXTRA_STATUS));
        assertEquals(TransferEnd.CLEAR, last.getStringExtra(LinkCore.EXTRA_TRANSFER));
        assertFalse(core.receivePace.active());
        closeFake(core);
    }

    @Test
    public void aSavedFileOpensTheSavePickerWhenBridgeLinkIsOnScreen() throws Exception {
        LinkService core = attachedService();
        NotificationManager manager = core.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(LinkCore.FILES_CHANNEL, "Files", NotificationManager.IMPORTANCE_DEFAULT));
        Application app = ApplicationProvider.getApplicationContext();
        Uri uri = Uri.parse("content://app.bridgelink.android.files/Downloads/BridgeLink/report.pdf");
        MainActivity.visible = true;
        SaveAsk.offer(core, "report.pdf", uri);
        Intent started = Shadows.shadowOf(app).getNextStartedActivity();
        assertNotNull("no save picker", started);
        assertEquals(SaveAsActivity.class.getName(), started.getComponent().getClassName());
        assertEquals("report.pdf", started.getStringExtra(SaveAsActivity.EXTRA_NAME));
        assertEquals(uri.toString(), started.getStringExtra(SaveAsActivity.EXTRA_URI));
        // The notification's tap opens the same picker, for when the app is in the background.
        Notification note = null;
        for (StatusBarNotification posted : manager.getActiveNotifications()) {
            if (LinkCore.FILES_CHANNEL.equals(posted.getNotification().getChannelId())) note = posted.getNotification();
        }
        assertNotNull(note);
        Intent tap = Shadows.shadowOf(note.contentIntent).getSavedIntent();
        assertEquals(SaveAsActivity.class.getName(), tap.getComponent().getClassName());
        core.main.removeCallbacksAndMessages(null);
    }

    @Test
    public void inTheBackgroundOnlyTheNotificationAsks() throws Exception {
        LinkService core = attachedService();
        Application app = ApplicationProvider.getApplicationContext();
        Shadows.shadowOf(app).clearNextStartedActivities();
        MainActivity.visible = false;
        SaveAsk.offer(core, "report.pdf", Uri.parse("content://app.bridgelink.android.files/report.pdf"));
        assertNull("a background app must not open screens", Shadows.shadowOf(app).getNextStartedActivity());
        core.main.removeCallbacksAndMessages(null);
    }

    @Test
    public void savePickerCopiesTheFileToThePickedPlace() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        File from = new File(app.getCacheDir(), "fb2-from.txt");
        File to = new File(app.getCacheDir(), "fb2-to.txt");
        Files.write(from.toPath(), "hello phone".getBytes(StandardCharsets.UTF_8));
        String line = SaveAsActivity.move(app, Uri.fromFile(from), Uri.fromFile(to), "note.txt");
        assertTrue(line, line.startsWith("Saved note.txt"));
        assertEquals("hello phone", new String(Files.readAllBytes(to.toPath()), StandardCharsets.UTF_8));
        assertEquals("Documents", SaveAsActivity.placeName(Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADocuments%2Fnote.txt")));
    }

    @Test
    public void wordsForTheCardAndThePopUps() {
        assertEquals("Receiving a.pdf from the Mac", TransferWords.title("Receiving a.pdf — 40%"));
        assertEquals("Sending a.pdf to the Mac", TransferWords.title("Sending a.pdf — 40%"));
        assertNull(TransferWords.title("Sent the file"));
        assertEquals("12.0 MB of 40.0 MB · 28.0 MB left", TransferMath.amount(12_000_000, 40_000_000));
        assertEquals("Sent the file", ToastWords.fromStatus("Sent the file"));
        assertEquals("Connect to your Mac first", ToastWords.fromStatus("Connect and pair before sending"));
        assertNull("incoming events stay quiet", ToastWords.fromStatus("Mirrored a notification"));
        assertNull(ToastWords.fromStatus("Could not mirror a notification"));
        assertNull(ToastWords.fromStatus("Paired with the Mac"));
        assertEquals("Clipboard sync is on", ToastWords.fromButton("Clipboard sync is on"));
        assertNull(ToastWords.fromButton("Paired with the Mac"));
        assertEquals("Cancelling the send…", ToastWords.fromButton("Cancelling the file send"));
    }

    @Test
    public void sharedFolderStaysOffWhileHidden() throws Exception {
        LinkService core = attachedService();
        Prefs.open(core).edit().putString("flags", "folder=1").commit();
        SharedFolderGate.ON = false;
        java.lang.reflect.Method flag = PhoneFive.class.getDeclaredMethod("flag", String.class);
        flag.setAccessible(true);
        PhoneFive five = new PhoneFive(core, new PhoneFive.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
            }

            @Override
            public void status(String line) {
            }
        });
        assertFalse("a hidden Shared Folder still synced", (Boolean) flag.invoke(five, "folder"));
        SharedFolderGate.ON = true;
        assertTrue("the one switch does not bring it back", (Boolean) flag.invoke(five, "folder"));
        Prefs.open(core).edit().putString("flags", "").commit();
    }

    // Helpers, as OwnerBugsTest has them. File ids are hex, like the real ones.

    private static void closeFake(LinkService core) throws Exception {
        core.closeSocket();
        for (int i = 0; i < 40 && app.bridgelink.android.protocol.FrameChannel.deadlineThreads() > 0; i++) {
            Thread.sleep(50);
        }
    }

    private static java.io.ByteArrayOutputStream connectFakeMac(LinkCore core) throws Exception {
        java.io.ByteArrayOutputStream wire = new java.io.ByteArrayOutputStream();
        java.io.OutputStream out = new java.io.OutputStream() {
            @Override
            public void write(int b) {
                synchronized (wire) {
                    wire.write(b);
                }
            }

            @Override
            public void write(byte[] b, int off, int len) {
                synchronized (wire) {
                    wire.write(b, off, len);
                }
            }
        };
        java.net.Socket socket = new java.net.Socket() {
            @Override
            public java.io.OutputStream getOutputStream() {
                return out;
            }
        };
        Class<?> attemptClass = Class.forName("app.bridgelink.android.LinkCore$Attempt");
        java.lang.reflect.Constructor<?> make = attemptClass.getDeclaredConstructor(int.class);
        make.setAccessible(true);
        Object attempt = make.newInstance(1);
        java.lang.reflect.Field channel = attemptClass.getDeclaredField("channel");
        channel.setAccessible(true);
        channel.set(attempt, new app.bridgelink.android.protocol.FrameChannel(socket));
        java.lang.reflect.Field live = LinkCore.class.getDeclaredField("attempt");
        live.setAccessible(true);
        live.set(core, attempt);
        return wire;
    }

    private static LinkService attachedService() throws Exception {
        org.robolectric.android.controller.ServiceController<LinkService> controller =
                Robolectric.buildService(LinkService.class);
        java.lang.reflect.Method attach = controller.getClass().getDeclaredMethod("attach");
        attach.setAccessible(true);
        attach.invoke(controller);
        return controller.get();
    }
}
