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
    public void multiSendStoresOneSourcePerRow() throws Exception {
        LinkService core = attachedService();
        core.files = new FileBridge(core);
        core.paired = true;
        core.sinkWrites = true;
        core.skipHaveWait = true;
        Uri first = Uri.parse("content://app.bridgelink.test/one");
        Uri second = Uri.parse("content://app.bridgelink.test/two");
        ShadowContentResolver resolver = Shadows.shadowOf(core.getContentResolver());
        resolver.registerInputStream(first, new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));
        resolver.registerInputStream(second, new ByteArrayInputStream("world".getBytes(StandardCharsets.UTF_8)));
        core.desk.deliver(first + "\n" + second);
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        List<HistoryEntry> rows = List.of();
        try {
            for (int i = 0; i < 40; i++) {
                rows = pool.submit(() -> HistoryDatabase.get(core).history().search("%", 20, 0)).get();
                if (rows.size() >= 2) break;
                Thread.sleep(50);
            }
        } finally {
            pool.shutdown();
        }
        assertEquals(2, rows.size());
        for (HistoryEntry row : rows) {
            assertFalse(row.body.contains("\n"));
            assertTrue(row.body.startsWith("content://"));
        }
        assertTrue(rows.get(0).body.equals(first.toString()) || rows.get(1).body.equals(first.toString()));
        assertTrue(rows.get(0).body.equals(second.toString()) || rows.get(1).body.equals(second.toString()));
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
