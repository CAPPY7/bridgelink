package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

import androidx.test.core.app.ApplicationProvider;

import com.google.gson.JsonObject;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowContentResolver;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import app.bridgelink.android.protocol.AskWords;
import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.MacList;
import app.bridgelink.android.protocol.ScreenAsk;
import app.bridgelink.android.protocol.TransferEnd;
import app.bridgelink.android.ui.SettingsWords;

/** 1.3.2 owner bugs. Each test drives the real handler, not a copy of its logic. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class OwnerBugsTest {
    // Bug 1: after 100% the send row and Cancel stayed. The finished send must clear the transfer line.
    @Test
    public void finishedSendClearsTheTransferRow() throws Exception {
        LinkService core = attachedService();
        core.files = new FileBridge(core);
        core.paired = true;
        java.io.ByteArrayOutputStream wire = connectFakeMac(core);
        Application app = ApplicationProvider.getApplicationContext();
        try {
            Uri one = Uri.parse("content://app.bridgelink.test/done");
            ShadowContentResolver resolver = Shadows.shadowOf(core.getContentResolver());
            resolver.registerInputStream(one, new ByteArrayInputStream("hello mac".getBytes(StandardCharsets.UTF_8)));
            Shadows.shadowOf(app).clearBroadcastIntents();
            Thread sender = new Thread(() -> core.desk.deliver(one.toString()), "test-send");
            sender.start();
            sender.join(20_000);
            assertFalse("the send must finish", sender.isAlive());
            String last = lastTransfer(app);
            assertNotNull("the end of a send must say something about the transfer row", last);
            assertEquals(TransferEnd.CLEAR, last);
            assertFalse(core.fileCancel.get());
            String sent;
            synchronized (wire) {
                sent = new String(wire.toByteArray(), StandardCharsets.ISO_8859_1);
            }
            assertTrue(sent.contains("file_end"));
        } finally {
            closeFake(core);
        }
    }

    // Bug 2: a cancelled send also clears the row, and Cancel is reset for the next send.
    @Test
    public void cancelledSendClearsTheRowAndResetsCancel() throws Exception {
        LinkService core = attachedService();
        core.files = new FileBridge(core);
        core.paired = true;
        java.io.ByteArrayOutputStream wire = connectFakeMac(core);
        Application app = ApplicationProvider.getApplicationContext();
        try {
            Uri big = Uri.parse("content://app.bridgelink.test/big");
            ShadowContentResolver resolver = Shadows.shadowOf(core.getContentResolver());
            resolver.registerInputStream(big, new ByteArrayInputStream(new byte[2 * 1024 * 1024]));
            Shadows.shadowOf(app).clearBroadcastIntents();
            core.fileCancel.set(true);
            Thread sender = new Thread(() -> core.desk.deliver(big.toString()), "test-cancel");
            sender.start();
            sender.join(20_000);
            assertFalse(sender.isAlive());
            assertEquals(TransferEnd.CLEAR, lastTransfer(app));
            assertFalse("Cancel must not stick to the next send", core.fileCancel.get());
            synchronized (wire) {
                assertFalse(new String(wire.toByteArray(), StandardCharsets.ISO_8859_1).contains("file_end"));
            }
        } finally {
            closeFake(core);
        }
    }

    // Bug 2: the Mac's file_cancel for the file this phone is sending stops the phone's send loop.
    @Test
    public void macFileCancelStopsThePhoneSend() throws Exception {
        LinkService core = attachedService();
        core.files = new FileBridge(core);
        java.lang.reflect.Field sending = FileBridge.class.getDeclaredField("sendingId");
        sending.setAccessible(true);
        sending.set(core.files, "send-1");
        core.paired = true;
        core.fileCancel.set(false);
        new LinkReceive(core).onLine(cancel("other"));
        assertFalse("another id must not stop this send", core.fileCancel.get());
        new LinkReceive(core).onLine(cancel("send-1"));
        assertTrue(core.fileCancel.get());
        Application app = ApplicationProvider.getApplicationContext();
        boolean said = false;
        for (Intent event : Shadows.shadowOf(app).getBroadcastIntents()) {
            if (TransferEnd.MAC_STOPPED.equals(event.getStringExtra(LinkCore.EXTRA_STATUS))) said = true;
        }
        assertTrue(said);
        core.fileCancel.set(false);
    }

    @Test
    public void transferEndWordsArePlain() {
        assertEquals("", TransferEnd.CLEAR);
        assertEquals("fallback", TransferEnd.line(null, "fallback"));
        assertFalse(TransferEnd.line(new java.io.IOException("Broken pipe"), "fallback").isEmpty());
    }

    // Bug 3: Mac asks with the switch off: the phone shows a notification and tells the Mac why.
    @Test
    public void switchOffMirrorAskNotifiesPhoneAndTellsMac() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        SharedPreferences prefs = freshPrefs();
        List<String[]> frames = new ArrayList<>();
        PhoneSix six = phone(app, prefs, frames);
        six.handle(message("mirror_start"));
        assertNull("still never starts without the switch", Shadows.shadowOf(app).getNextStartedActivity());
        assertTrue(has(frames, "error", AskWords.CODE_OFF, AskWords.MIRROR));
        NotificationManager manager = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        Notification note = Shadows.shadowOf(manager).getNotification(AskNote.id(AskWords.MIRROR));
        assertNotNull("the phone must show a notification", note);
    }

    @Test
    public void switchOffCameraAskNotifiesPhoneAndTellsMac() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        SharedPreferences prefs = freshPrefs();
        List<String[]> frames = new ArrayList<>();
        PhoneSix six = phone(app, prefs, frames);
        six.handle(message("cam_start"));
        assertTrue(has(frames, "error", AskWords.CODE_OFF, AskWords.CAMERA));
        NotificationManager manager = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        assertNotNull(Shadows.shadowOf(manager).getNotification(AskNote.id(AskWords.CAMERA)));
    }

    @Test
    public void switchOnAskTellsMacItIsWaitingAndNoTellsMacNo() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        SharedPreferences prefs = freshPrefs();
        ScreenAsk.toggle(prefs, ScreenAsk.CAMERA);
        List<String[]> frames = new ArrayList<>();
        PhoneSix six = phone(app, prefs, frames);
        six.handle(message("cam_start"));
        Intent next = Shadows.shadowOf(app).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(ConsentActivity.class.getName(), next.getComponent().getClassName());
        assertTrue(has(frames, "error", AskWords.CODE_WAIT, AskWords.CAMERA));
        assertTrue(six.known("ask_no"));
        six.command("ask_no", "cam");
        assertTrue(has(frames, "error", AskWords.CODE_DENIED, AskWords.CAMERA));
    }

    @Test
    public void phoneStartedCameraTellsMac() {
        Application app = ApplicationProvider.getApplicationContext();
        List<String[]> frames = new ArrayList<>();
        PhoneSix six = phone(app, freshPrefs(), frames);
        six.tellCameraOn();
        boolean found = false;
        for (String[] f : frames) {
            if ("cam_state".equals(f[0]) && "1".equals(f[4])) found = true;
        }
        assertTrue(found);
    }

    @Test
    public void askWordsNameTheFeature() {
        assertEquals(AskWords.CAMERA, AskWords.feature("cam"));
        assertEquals(AskWords.MIRROR, AskWords.feature("mirror"));
        assertEquals(AskWords.PHOTOS, AskWords.feature("photos"));
        assertTrue(AskWords.text(AskWords.CAMERA, true).contains("Settings"));
        assertFalse(AskWords.denied(AskWords.MIRROR).isEmpty());
    }

    // Bug 4: Settings said "No Mac paired yet" while connected.
    @Test
    public void settingsTitleNeverSaysNoMacWhileConnected() {
        assertEquals("Your Mac", SettingsWords.INSTANCE.macTitle("", true));
        assertEquals("Office Mac", SettingsWords.INSTANCE.macTitle("Office Mac", true));
        assertEquals("No Mac paired yet", SettingsWords.INSTANCE.macTitle("", false));
    }

    @Test
    public void reconnectKeepsTheNameYouGaveTheMac() {
        String saved = MacList.add("", "Office Mac", "192.168.1.5", 8787, "fp1");
        saved = MacList.add(saved, "Mac", "192.168.1.5", 8787, "fp1");
        assertEquals("Office Mac", MacList.nameFor(saved, "192.168.1.5"));
        saved = MacList.add(saved, "Home Mac", "192.168.1.5", 8787, "fp1");
        assertEquals("Home Mac", MacList.nameFor(saved, "192.168.1.5"));
        assertEquals("", MacList.nameFor(saved, "10.0.0.9"));
    }

    // Bug 5: folder_root must reach PhoneFive (which reloads the picked folder), not go to the Mac.
    @Test
    public void folderRootStaysOnThePhone() {
        assertTrue(LinkCore.fiveKind("folder_root"));
        assertTrue(LinkCore.fiveKind("folder_sync"));
        assertTrue(LinkCore.fiveKind("folder_pause"));
        assertFalse(LinkCore.fiveKind("text"));
    }

    private static String cancel(String id) {
        JsonObject payload = new JsonObject();
        payload.addProperty("id", id);
        return Envelope.make("file_cancel", "mac", payload).toJsonString();
    }

    private static String lastTransfer(Application app) {
        String last = null;
        for (Intent event : Shadows.shadowOf(app).getBroadcastIntents()) {
            if (LinkCore.EVENT.equals(event.getAction()) && event.hasExtra(LinkCore.EXTRA_TRANSFER)) {
                last = event.getStringExtra(LinkCore.EXTRA_TRANSFER);
            }
        }
        return last;
    }

    private static boolean has(List<String[]> frames, String type, String code, String feature) {
        for (String[] f : frames) {
            if (type.equals(f[0]) && code.equals(f[1]) && feature.equals(f[2])) return true;
        }
        return false;
    }

    private static PhoneSix phone(Application app, SharedPreferences prefs, List<String[]> frames) {
        return new PhoneSix(app, new PhoneSix.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
                frames.add(new String[] {type, text(payload, "code"), text(payload, "feature"), text(payload, "body"), text(payload, "on")});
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
                return prefs.getString("flags", "");
            }

            @Override
            public boolean mirrorActive() {
                return false;
            }
        });
    }

    private static String text(JsonObject payload, String key) {
        return payload.has(key) && !payload.get(key).isJsonNull() ? payload.get(key).getAsString() : "";
    }

    private static Envelope message(String type) throws Exception {
        JsonObject payload = new JsonObject();
        payload.addProperty("quality", "medium");
        payload.addProperty("facing", "back");
        payload.addProperty("zoom", "1");
        return Envelope.parse(Envelope.make(type, "mac", payload).toJsonString());
    }

    private static SharedPreferences freshPrefs() {
        SharedPreferences prefs = Prefs.open(ApplicationProvider.getApplicationContext());
        prefs.edit().putString("flags", "").remove("fp").remove("token").commit();
        return prefs;
    }

    private static void closeFake(LinkService core) throws Exception {
        core.closeSocket();
        for (int i = 0; i < 40 && app.bridgelink.android.protocol.FrameChannel.deadlineThreads() > 0; i++) {
            Thread.sleep(50);
        }
    }

    /** A real FrameChannel over an in-memory socket, as WiringTest does. */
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
