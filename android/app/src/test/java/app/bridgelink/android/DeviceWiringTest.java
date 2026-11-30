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

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import app.bridgelink.android.protocol.CamControl;
import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.MacList;
import app.bridgelink.android.protocol.PairPath;

/** Wiring for the 1.1.4 device fixes. These go through the real handlers. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class DeviceWiringTest {
    @Test
    public void camSetWhenOffRepliesNotOn() throws Exception {
        CamControl.attach(null);
        Application app = ApplicationProvider.getApplicationContext();
        List<JsonObject> frames = new ArrayList<>();
        PhoneSix six = phone(app, frames);
        six.handle(camSet("front", "2", "1", "0"));
        assertEquals(1, frames.size());
        assertEquals("The camera is not on. Press Start camera.", frames.get(0).get("body").getAsString());
        assertNull(Shadows.shadowOf(app).getNextStartedActivity());
    }

    @Test
    public void camSetSwitchesFacingWithoutConsent() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        String[] facing = {""};
        CamControl.attach((next, zoom, flash, mic) -> {
            facing[0] = next;
            return new String[] {"front", "2", "0", "0", "Camera updated."};
        });
        Field running = CamService.class.getDeclaredField("running");
        running.setAccessible(true);
        running.set(null, new CamService());
        try {
            List<JsonObject> frames = new ArrayList<>();
            PhoneSix six = phone(app, frames);
            six.handle(camSet("front", "2", "1", "0"));
            assertEquals("front", facing[0]);
            assertEquals("cam_state", frames.get(0).get("__type").getAsString());
            assertEquals("front", frames.get(0).get("facing").getAsString());
            assertNull(Shadows.shadowOf(app).getNextStartedActivity());
        } finally {
            running.set(null, null);
            CamControl.attach(null);
        }
    }

    @Test
    public void camSetZoomAndFlash() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        String[] zoom = {""};
        String[] flash = {""};
        CamControl.attach((facing, nextZoom, nextFlash, mic) -> {
            zoom[0] = nextZoom;
            flash[0] = nextFlash;
            return new String[] {"back", "8", "1", "0", "Camera updated."};
        });
        Field running = CamService.class.getDeclaredField("running");
        running.setAccessible(true);
        running.set(null, new CamService());
        try {
            PhoneSix six = phone(app, new ArrayList<>());
            six.handle(camSet("back", "12", "1", "0"));
            assertEquals("12", zoom[0]);
            assertEquals("1", flash[0]);
        } finally {
            running.set(null, null);
            CamControl.attach(null);
        }
    }

    @Test
    public void toggleTrackpadSendsAskNotOn() throws Exception {
        try {
            MainActivity activity = Robolectric.buildActivity(MainActivity.class).create().get();
            activity.getModel().setTrackpadOn(false);
            activity.getFive().toggleTrackpad();
            Intent started = Shadows.shadowOf(activity).getNextStartedService();
            if (started == null) {
                started = Shadows.shadowOf((Application) activity.getApplicationContext()).getNextStartedService();
            }
            assertNotNull(started);
            assertEquals("input_ask", started.getStringExtra(LinkService.EXTRA_KIND));
        } finally {
            clearHistory();
        }
    }

    @Test
    public void inputStateShowsChecklist() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        PhoneFive five = new PhoneFive(app, quiet());
        JsonObject payload = new JsonObject();
        payload.addProperty("mac", "1");
        payload.addProperty("access", "0");
        five.handle(Envelope.parse(Envelope.make("input_state", "mac", payload).toJsonString()));
        assertTrue(Prefs.open(app).getBoolean("trackpadMac", false));
        assertFalse(Prefs.open(app).getBoolean("trackpadAccess", true));
    }

    @Test
    public void pointerUsesNoIntent() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        LinkService.pointer("move", 1, 2, "");
        assertNull(Shadows.shadowOf(app).getNextStartedService());
        LinkService core = attached();
        List<String> types = new ArrayList<>();
        core.five = new PhoneFive(core, new PhoneFive.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
                types.add(type);
            }

            @Override
            public void status(String line) {
            }
        });
        core.five.command("input_ask", "");
        types.clear();
        LinkCore.running = core;
        try {
            LinkService.pointer("move", 4, 5, "");
            for (int i = 0; i < 40 && types.isEmpty(); i++) Thread.sleep(25);
            assertEquals("pointer", types.get(0));
        } finally {
            LinkCore.running = null;
            core.outbox.close();
        }
    }

    @Test
    public void fileArrivalPostsOpenableNotification() throws Exception {
        LinkService core = attached();
        NotificationManager manager = core.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(
                LinkCore.FILES_CHANNEL, "Files from the Mac", NotificationManager.IMPORTANCE_DEFAULT));
        Uri uri = Uri.parse("content://app.bridgelink.android.files/Downloads/BridgeLink/note.pdf");
        core.desk.askFile("note.pdf", uri);
        assertNotNull(manager.getNotificationChannel("files"));
        assertTrue(manager.getNotificationChannel("files").getImportance() >= NotificationManager.IMPORTANCE_DEFAULT);
        Notification note = fileNote(manager);
        assertNotNull(note);
        boolean open = false;
        for (Notification.Action action : note.actions) {
            if ("Open".equals(String.valueOf(action.title))) {
                open = true;
                Intent chooser = Shadows.shadowOf(action.actionIntent).getSavedIntent();
                Intent inner = chooser.getParcelableExtra(Intent.EXTRA_INTENT);
                assertNotNull(inner);
                assertEquals(uri, inner.getData());
                assertEquals("application/pdf", inner.getType());
                assertTrue((inner.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
            }
        }
        assertTrue(open);
        core.main.removeCallbacksAndMessages(null);
    }

    @Test
    public void apkArrivalHasNoOpen() throws Exception {
        LinkService core = attached();
        NotificationManager manager = core.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(
                LinkCore.FILES_CHANNEL, "Files from the Mac", NotificationManager.IMPORTANCE_DEFAULT));
        core.desk.askFile("app.apk", Uri.parse("content://app.bridgelink.android.files/app.apk"));
        Notification note = fileNote(manager);
        assertNotNull(note);
        for (Notification.Action action : note.actions) {
            assertFalse("Open".equals(String.valueOf(action.title)));
        }
        core.main.removeCallbacksAndMessages(null);
    }

    @Test
    public void tokenReconnectKeepsSavedMacFingerprint() throws Exception {
        LinkService core = attached();
        core.pairPath = PairPath.Kind.KNOWN_TOKEN;
        core.lastHost = "10.0.0.8";
        core.lastPort = 8790;
        String fp = "abcdef1234567890";
        Prefs.open(core).edit()
                .putString("fp", fp)
                .putString("token", "tokentokentoken1")
                .putString("port", "8787")
                .putString("macs", MacList.add("[]", "Mac", "10.0.0.8", 8787, fp, "dev"))
                .commit();
        JsonObject payload = new JsonObject();
        payload.addProperty("token", "tokentokentoken1");
        payload.addProperty("deviceId", "dev");
        Method onLine = LinkReceive.class.getDeclaredMethod("onLine", String.class);
        onLine.setAccessible(true);
        Field receive = LinkCore.class.getDeclaredField("receive");
        receive.setAccessible(true);
        onLine.invoke(receive.get(core), Envelope.make("paired", "mac", payload).toJsonString());
        assertEquals("8790", Prefs.open(core).getString("port", ""));
        MacList.Saved saved = MacList.findByName(Prefs.open(core).getString("macs", "[]"), "Mac");
        assertNotNull(saved);
        assertEquals(fp, saved.fp);
        assertEquals(8790, saved.port);
        core.main.removeCallbacksAndMessages(null);
        clearHistory();
    }

    private static void clearHistory() throws Exception {
        android.app.Application app = ApplicationProvider.getApplicationContext();
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            pool.submit(() -> {
                HistoryDatabase.get(app).history().clear();
                return null;
            }).get();
        } finally {
            pool.shutdown();
        }
    }

    private static Notification fileNote(NotificationManager manager) {
        for (StatusBarNotification item : manager.getActiveNotifications()) {
            if ("files".equals(item.getNotification().getChannelId())) return item.getNotification();
        }
        return null;
    }

    private static PhoneSix phone(Application app, List<JsonObject> frames) {
        return new PhoneSix(app, new PhoneSix.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
                payload.addProperty("__type", type);
                frames.add(payload);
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
                return "";
            }

            @Override
            public boolean mirrorActive() {
                return false;
            }
        });
    }

    private static PhoneFive.Out quiet() {
        return new PhoneFive.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
            }

            @Override
            public void status(String line) {
            }
        };
    }

    private static Envelope camSet(String facing, String zoom, String flash, String mic) throws Exception {
        JsonObject payload = new JsonObject();
        payload.addProperty("facing", facing);
        payload.addProperty("zoom", zoom);
        payload.addProperty("flash", flash);
        payload.addProperty("mic", mic);
        return Envelope.parse(Envelope.make("cam_set", "mac", payload).toJsonString());
    }

    private static LinkService attached() throws Exception {
        org.robolectric.android.controller.ServiceController<LinkService> controller =
                Robolectric.buildService(LinkService.class);
        Method attach = controller.getClass().getDeclaredMethod("attach");
        attach.setAccessible(true);
        attach.invoke(controller);
        return controller.get();
    }
}
