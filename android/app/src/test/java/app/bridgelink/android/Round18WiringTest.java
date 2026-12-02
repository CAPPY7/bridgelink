package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import com.google.gson.JsonObject;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.HistoryQuery;
import app.bridgelink.android.protocol.MacBatteryLine;

/** 1.1.8 phone fixes through the real service, activity, and database code. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class Round18WiringTest {
    @Test
    public void macBatteryFromTheLinkIsSavedAndShownOnHome() throws Exception {
        LinkService core = attachedService();
        Prefs.open(core).edit().remove(MacBatteryLine.PREF).commit();
        core.paired = true;
        JsonObject payload = new JsonObject();
        payload.addProperty("level", "77");
        payload.addProperty("charging", "1");
        payload.addProperty("label", "mac");
        new LinkReceive(core).onLine(Envelope.make("battery", "mac", payload).toJsonString());
        assertEquals("77% charging", Prefs.open(core).getString(MacBatteryLine.PREF, ""));

        MainActivity activity = Robolectric.buildActivity(MainActivity.class).create().get();
        activity.getModel().setLinked(true);
        activity.refreshMacBattery();
        assertEquals("77% charging", activity.getModel().getMacBattery());
        activity.getModel().setLinked(false);
        activity.refreshMacBattery();
        assertEquals("—", activity.getModel().getMacBattery());
    }

    @Test
    public void openingTheAppStartsAReconnectToTheSavedMac() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).create().get();
        SharedPreferences saved = activity.getSharedPreferences("round18-saved", 0);
        saved.edit().putString("host", "192.168.1.20").putString("port", "8788")
                .putString("token", "0123456789abcdef0123").commit();
        drainStarted(activity);
        assertTrue(activity.getWork().autoConnect(saved));
        Intent started = nextStarted(activity);
        assertNotNull("opening the app must start the link service", started);
        assertEquals(LinkService.ACTION_CONNECT, started.getAction());
        assertEquals("192.168.1.20", started.getStringExtra(LinkService.EXTRA_HOST));
        assertEquals(8788, started.getIntExtra(LinkService.EXTRA_PORT, 0));
        assertEquals("", started.getStringExtra(LinkService.EXTRA_PIN));

        SharedPreferences never = activity.getSharedPreferences("round18-never", 0);
        never.edit().clear().commit();
        drainStarted(activity);
        assertFalse(activity.getWork().autoConnect(never));
    }

    @Test
    public void historyOlderThanADayDeletesItself() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        long now = System.currentTimeMillis();
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            pool.submit(() -> {
                HistoryDao dao = HistoryDatabase.get(app).history();
                dao.insert(new HistoryEntry(0, "in file old.txt", "file", "in", "round18-old.txt", "", 1, now - HistoryQuery.KEEP_MS - 60_000, "done"));
                dao.insert(new HistoryEntry(0, "in file new.txt", "file", "in", "round18-new.txt", "", 1, now - 60_000, "done"));
                return null;
            }).get();
        } finally {
            pool.shutdown();
        }
        AtomicReference<List<HistoryEntry>> got = new AtomicReference<>();
        HistoryDatabase.search(app, "round18-", 0, got::set);
        for (int i = 0; i < 100 && got.get() == null; i++) {
            Thread.sleep(20);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        assertNotNull(got.get());
        List<String> titles = new ArrayList<>();
        for (HistoryEntry row : got.get()) titles.add(row.title);
        assertTrue(titles.contains("round18-new.txt"));
        assertFalse("a row older than 24 hours must be gone", titles.contains("round18-old.txt"));
        AtomicReference<Boolean> cleared = new AtomicReference<>();
        HistoryDatabase.clear(app, () -> cleared.set(true));
        for (int i = 0; i < 100 && cleared.get() == null; i++) Thread.sleep(20);
    }

    @Test
    public void macFolderListWhilePhoneFolderIsOffTellsTheMacWhy() throws Exception {
        LinkService core = attachedService();
        Prefs.open(core).edit().putString("flags", "").commit();
        core.paired = true;
        List<String> frames = new ArrayList<>();
        List<String> bodies = new ArrayList<>();
        core.five = new PhoneFive(core, new PhoneFive.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
                frames.add(type);
                if (payload.has("code")) bodies.add(payload.get("code").getAsString());
            }

            @Override
            public void status(String line) {
            }
        });
        JsonObject index = new JsonObject();
        index.addProperty("body", "");
        index.addProperty("paused", "0");
        new LinkReceive(core).onLine(Envelope.make("folder_index", "mac", index).toJsonString());
        assertTrue(frames.contains("error"));
        assertTrue(bodies.contains("feature_off"));
    }

    private static void drainStarted(MainActivity activity) {
        while (Shadows.shadowOf(activity).getNextStartedService() != null) {
            // drop
        }
        Application app = (Application) activity.getApplicationContext();
        while (Shadows.shadowOf(app).getNextStartedService() != null) {
            // drop
        }
    }

    private static Intent nextStarted(MainActivity activity) {
        Intent started = Shadows.shadowOf(activity).getNextStartedService();
        if (started == null) {
            started = Shadows.shadowOf((Application) activity.getApplicationContext()).getNextStartedService();
        }
        return started;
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
