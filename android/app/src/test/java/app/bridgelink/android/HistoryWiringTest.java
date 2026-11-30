package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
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

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.Features;
import app.bridgelink.android.protocol.HistoryOpen;

/** Round 11 phone fixes, through the real code paths PhoneWork and LinkReceive use. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class HistoryWiringTest {
    @Test
    public void historyFileCheckRunsOffTheMainThread() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        File kept = new File(activity.getCacheDir(), "outgoing/kept.txt");
        kept.getParentFile().mkdirs();
        Files.write(kept.toPath(), "hi".getBytes(StandardCharsets.UTF_8));
        long id = insertRow(activity, kept.getPath());

        AtomicReference<Thread> checkedOn = new AtomicReference<>();
        AtomicReference<Thread> doneOn = new AtomicReference<>();
        AtomicBoolean usable = new AtomicBoolean();
        AtomicReference<HistoryEntry> got = new AtomicReference<>();
        // Same check PhoneWork uses, wrapped only to record the thread it runs on.
        HistoryLookup.load(activity, id, body -> {
            checkedOn.set(Thread.currentThread());
            return HistoryLookup.usable(activity, body);
        }, (row, ok) -> {
            doneOn.set(Thread.currentThread());
            got.set(row);
            usable.set(ok);
        });
        for (int i = 0; i < 100 && doneOn.get() == null; i++) {
            Thread.sleep(20);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        assertNotNull("the check must have run", checkedOn.get());
        assertFalse("the file check must not run on the UI thread", checkedOn.get() == Looper.getMainLooper().getThread());
        assertEquals(Looper.getMainLooper().getThread(), doneOn.get());
        assertNotNull(got.get());
        assertTrue(usable.get());
        deleteRow(activity, id);
    }

    @Test
    public void historyLookupReportsAGoneFile() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        long id = insertRow(activity, new File(activity.getCacheDir(), "outgoing/never-there.txt").getPath());
        AtomicReference<Boolean> usable = new AtomicReference<>();
        HistoryLookup.load(activity, id, (row, ok) -> usable.set(ok));
        for (int i = 0; i < 100 && usable.get() == null; i++) {
            Thread.sleep(20);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        assertEquals(Boolean.FALSE, usable.get());
        deleteRow(activity, id);
    }

    @Test
    public void historyBrowseOpensOnlyWebLinks() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        String[] refused = {
            "javascript:alert(1)",
            "intent://scan/#Intent;scheme=zxing;end",
            "file:///sdcard/secret.txt",
            "content://app.bridgelink.android/photo",
            "tel:123",
            "https://",
            "",
            "https://example.com\nhttps://two.example",
        };
        for (String body : refused) {
            assertFalse(body, HistoryOpen.webLink(body));
            assertFalse(body, HistoryOpen.browse(activity, body));
            assertNull(body, Shadows.shadowOf(activity).getNextStartedActivity());
        }
        assertTrue(HistoryOpen.browse(activity, "https://example.com/page"));
        Intent started = Shadows.shadowOf(activity).getNextStartedActivity();
        assertNotNull(started);
        assertEquals(Intent.ACTION_VIEW, started.getAction());
        assertEquals("https", started.getData().getScheme());
        assertTrue(started.hasCategory(Intent.CATEGORY_BROWSABLE));
        assertTrue(HistoryOpen.webLink("HTTP://Example.com"));
    }

    @Test
    public void macRefusalTurnsThePhoneTrackpadFlagOff() throws Exception {
        LinkService core = attachedService();
        SharedPreferences prefs = Prefs.open(core);
        prefs.edit().putString("flags", "").commit();
        core.paired = true;
        core.five = new PhoneFive(core, new PhoneFive.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
            }

            @Override
            public void status(String line) {
            }
        });
        // The phone's real trackpad switch path.
        core.five.command("input_on", "1");
        assertTrue(Features.enabled(prefs.getString("flags", ""), "input", false));
        // The Mac's real refusal frame, through the real receiver.
        JsonObject payload = new JsonObject();
        payload.addProperty("code", "remote_switch");
        payload.addProperty("switch", "input");
        payload.addProperty("body", "Turn this on from the Mac.");
        new LinkReceive(core).onLine(Envelope.make("error", "mac", payload).toJsonString());
        assertFalse(Features.enabled(prefs.getString("flags", ""), "input", false));

        // An older Mac sends no "switch" name. The trackpad is the only switch the phone turns on, so it goes off too.
        core.five.command("input_on", "1");
        JsonObject old = new JsonObject();
        old.addProperty("code", "remote_switch");
        old.addProperty("body", "Turn this on from the Mac.");
        new LinkReceive(core).onLine(Envelope.make("error", "mac", old).toJsonString());
        assertFalse(Features.enabled(prefs.getString("flags", ""), "input", false));
    }

    private static long insertRow(Activity activity, String body) throws Exception {
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            return pool.submit(() -> {
                HistoryDao dao = HistoryDatabase.get(activity).history();
                dao.insert(new HistoryEntry(0, "out file kept.txt", "file", "out", "kept.txt", body, 2, System.currentTimeMillis(), "done"));
                List<HistoryEntry> rows = dao.search("%", 50, 0);
                for (HistoryEntry row : rows) {
                    if (body.equals(row.body)) return row.id;
                }
                throw new AssertionError("row not stored");
            }).get();
        } finally {
            pool.shutdown();
        }
    }

    /** The history database is shared by every test in this JVM, so leave no rows behind. */
    private static void deleteRow(Activity activity, long id) throws Exception {
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            pool.submit(() -> {
                HistoryDatabase.get(activity).history().delete(id);
                return null;
            }).get();
        } finally {
            pool.shutdown();
        }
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
