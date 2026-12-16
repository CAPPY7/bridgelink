package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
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

import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.HistoryOpen;
import app.bridgelink.android.protocol.LegacyPair;
import app.bridgelink.android.protocol.ScreenAsk;

/** Wiring for the 1.1.2 phone fixes. These go through the real handlers. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class WiringTest {
    @Test
    public void settingsSwitchesDefaultOff() {
        SharedPreferences prefs = freshPrefs();
        String flags = prefs.getString("flags", "");
        assertFalse(ScreenAsk.on(flags, ScreenAsk.MIRROR));
        assertFalse(ScreenAsk.on(flags, ScreenAsk.CAMERA));
        assertFalse(ScreenAsk.on(flags, ScreenAsk.CONTROL));
    }

    @Test
    public void mirrorStartsOnlyAfterSwitchOn() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        SharedPreferences prefs = freshPrefs();
        PhoneSix six = phone(app, prefs, true);
        six.handle(message("mirror_start"));
        assertNull(Shadows.shadowOf(app).getNextStartedActivity());
        ScreenAsk.toggle(prefs, ScreenAsk.MIRROR);
        six.handle(message("mirror_start"));
        Intent next = Shadows.shadowOf(app).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(ConsentActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void camStartsOnlyAfterSwitchOn() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        SharedPreferences prefs = freshPrefs();
        PhoneSix six = phone(app, prefs, true);
        six.handle(message("cam_start"));
        assertNull(Shadows.shadowOf(app).getNextStartedActivity());
        ScreenAsk.toggle(prefs, ScreenAsk.CAMERA);
        six.handle(message("cam_start"));
        Intent next = Shadows.shadowOf(app).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(ConsentActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void controlAllowedOnlyWithSwitchAndMirror() {
        assertFalse(PhoneSix.shouldTouch(true, "", true));
        assertFalse(PhoneSix.shouldTouch(true, "control=0", true));
        assertTrue(PhoneSix.shouldTouch(true, "control=1", true));
        assertFalse(PhoneSix.shouldTouch(true, "control=1", false));
        assertFalse(PhoneSix.shouldTouch(false, "control=1", true));
    }

    @Test
    public void legacyRepairDoesNotPinOrSaveToken() {
        SharedPreferences prefs = freshPrefs();
        prefs.edit().putString("fp", "abc123abc123").putString("token", "tokentokentoken1").commit();
        JsonObject hello = new JsonObject();
        hello.addProperty("token", "tokentokentoken1");
        assertEquals(LegacyPair.MESSAGE, LegacyPair.repair(prefs, hello, false));
        String fp = prefs.getString("fp", "");
        String token = prefs.getString("token", "");
        assertTrue(fp == null || fp.isEmpty());
        assertTrue(token == null || token.length() < 16);
        assertNull(LegacyPair.repair(prefs, hello, true));
    }

    @Test
    public void openHistoryUsesContentUriNotFileUri() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Intent view = HistoryOpen.viewIntent(activity, "content://app.bridgelink.android/photo");
        activity.startActivity(view);
        Intent started = Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW, started.getAction());
        assertEquals("content", started.getData().getScheme());
        assertFalse(started.getData().toString().startsWith("file:"));
    }

    @Test
    public void openHistoryOutsideProviderPathsDoesNotCrash() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        java.io.File odd = new java.io.File(activity.getCacheDir(), "elsewhere/note.txt");
        odd.getParentFile().mkdirs();
        java.nio.file.Files.write(odd.toPath(), "hi".getBytes(StandardCharsets.UTF_8));
        // FileProvider does not map cache/elsewhere/: building the intent throws. open() must catch it.
        boolean threw = false;
        try {
            HistoryOpen.viewIntent(activity, odd.getPath());
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assertTrue(threw);
        assertFalse(HistoryOpen.open(activity, odd.getPath()));
        assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
        assertTrue(HistoryOpen.open(activity, "content://app.bridgelink.android/photo"));
        Intent started = Shadows.shadowOf(activity).getNextStartedActivity();
        assertNotNull(started);
        assertEquals("content", started.getData().getScheme());
    }

    @Test
    public void multiSendStoresOneSourcePerRow() throws Exception {
        LinkService core = attachedService();
        core.files = new FileBridge(core);
        core.paired = true;
        // Count only the rows this test writes. History is shared by all tests, and a row written
        // late by an earlier test could land here. Remember the ids that exist before the send.
        java.util.Set<Long> before = historyIds();
        // Real wiring: writes go through LinkCore.writeRaw into a real FrameChannel over a fake Mac socket.
        java.io.ByteArrayOutputStream wire = connectFakeMac(core);
        try {
            sendTwoAndCheckRows(core, wire, before);
        } finally {
            // Close through the real path so the channel's deadline thread ends before other tests count threads.
            core.closeSocket();
            for (int i = 0; i < 40 && app.bridgelink.android.protocol.FrameChannel.deadlineThreads() > 0; i++) {
                Thread.sleep(50);
            }
        }
    }

    private static java.util.Set<Long> historyIds() throws Exception {
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            java.util.Set<Long> ids = new java.util.HashSet<>();
            for (HistoryEntry row : pool.submit(() -> HistoryDatabase.get(ApplicationProvider.getApplicationContext()).history().search("%", 500, 0)).get()) {
                ids.add(row.id);
            }
            return ids;
        } finally {
            pool.shutdown();
        }
    }

    private static void sendTwoAndCheckRows(LinkService core, java.io.ByteArrayOutputStream wire, java.util.Set<Long> before) throws Exception {
        Uri first = Uri.parse("content://app.bridgelink.test/one");
        Uri second = Uri.parse("content://app.bridgelink.test/two");
        ShadowContentResolver resolver = Shadows.shadowOf(core.getContentResolver());
        resolver.registerInputStream(first, new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));
        resolver.registerInputStream(second, new ByteArrayInputStream("world".getBytes(StandardCharsets.UTF_8)));
        // Sends run off the main thread in the app (FrameChannel refuses main-thread writes), so do the same here.
        Thread sender = new Thread(() -> core.desk.deliver(first + "\n" + second), "test-send");
        sender.start();
        sender.join(20_000);
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        List<HistoryEntry> rows = List.of();
        try {
            // Each file waits up to 800 ms for the Mac's resume offset (the fake Mac never sends one).
            for (int i = 0; i < 160; i++) {
                rows = pool.submit(() -> HistoryDatabase.get(core).history().search("%", 20, 0)).get();
                if (rows.size() >= 2) break;
                Thread.sleep(50);
            }
        } finally {
            pool.shutdown();
        }
        List<HistoryEntry> mine = new ArrayList<>();
        for (HistoryEntry row : rows) {
            if (!before.contains(row.id)) mine.add(row);
        }
        rows = mine;
        assertEquals(2, rows.size());
        for (HistoryEntry row : rows) {
            assertFalse(row.body.contains("\n"));
            assertTrue(row.body.startsWith("content://"));
        }
        assertTrue(rows.get(0).body.equals(first.toString()) || rows.get(1).body.equals(first.toString()));
        assertTrue(rows.get(0).body.equals(second.toString()) || rows.get(1).body.equals(second.toString()));
        String sent;
        synchronized (wire) {
            sent = new String(wire.toByteArray(), StandardCharsets.ISO_8859_1);
        }
        assertTrue("file frames must reach the socket", sent.contains("android"));
    }

    /** Puts a real FrameChannel over an in-memory socket into the service's live attempt, as runConnect does. */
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

    private static SharedPreferences freshPrefs() {
        SharedPreferences prefs = Prefs.open(ApplicationProvider.getApplicationContext());
        prefs.edit().putString("flags", "").remove("fp").remove("token").commit();
        return prefs;
    }

    private static PhoneSix phone(Application app, SharedPreferences prefs, boolean mirror) {
        return new PhoneSix(app, new PhoneSix.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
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
                return mirror;
            }
        });
    }

    private static Envelope message(String type) throws Exception {
        JsonObject payload = new JsonObject();
        payload.addProperty("quality", "medium");
        payload.addProperty("facing", "back");
        payload.addProperty("zoom", "1");
        return Envelope.parse(Envelope.make(type, "mac", payload).toJsonString());
    }
}
