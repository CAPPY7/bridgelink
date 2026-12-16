package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.content.BroadcastReceiver;
import android.os.Looper;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** 1.3.4: when the Mac forgets this phone, the real event receiver clears the old Mac name. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class UiRoundWiringTest {
    /** Opening MainActivity writes start-up lines to the shared history database; leave it empty for other tests. */
    @After
    public void clearHistory() throws Exception {
        android.content.Context app = androidx.test.core.app.ApplicationProvider.getApplicationContext();
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            pool.submit(() -> HistoryDatabase.get(app).history().clear()).get();
        } finally {
            pool.shutdown();
        }
    }

    @Test
    public void macForgetsThisPhoneClearsTheOldMacName() {
        try (org.robolectric.android.controller.ActivityController<MainActivity> controller =
                     Robolectric.buildActivity(MainActivity.class)) {
            MainActivity activity = controller.create().get();
            Prefs.open(activity).edit().remove("token").commit();
            activity.getModel().setMacName("Studio");
            activity.getModel().setMacSaved(true);
            Intent event = new Intent(LinkService.EVENT);
            event.setPackage(activity.getPackageName());
            event.putExtra(LinkService.EXTRA_LINKED, false);
            event.putExtra(LinkService.EXTRA_STATUS, "The Mac forgot this phone");
            deliver(activity, event);
            assertFalse(activity.getModel().getMacSaved());
            assertEquals("", activity.getModel().getMacName());
        }
    }

    @Test
    public void aConnectedPhoneKeepsItsMacName() {
        // Robolectric has no Android Keystore, so no token can be saved here; the pure rule
        // (PairState.dropName) is covered in UiRoundTest. This checks the receiver keeps the name while linked.
        try (org.robolectric.android.controller.ActivityController<MainActivity> controller =
                     Robolectric.buildActivity(MainActivity.class)) {
            MainActivity activity = controller.create().get();
            activity.getModel().setMacName("Studio");
            activity.getModel().setMacSaved(true);
            Intent event = new Intent(LinkService.EVENT);
            event.setPackage(activity.getPackageName());
            event.putExtra(LinkService.EXTRA_LINKED, true);
            event.putExtra(LinkService.EXTRA_STATUS, "Paired with the Mac");
            deliver(activity, event);
            assertTrue(activity.getModel().getLinked());
            assertEquals("Studio", activity.getModel().getMacName());
        }
    }

    /** Hands the event to the activity's real receiver, the one onStart registers for LinkService.EVENT. */
    private static void deliver(MainActivity activity, Intent event) {
        try {
            java.lang.reflect.Field field = MainActivity.class.getDeclaredField("events");
            field.setAccessible(true);
            ((BroadcastReceiver) field.get(activity)).onReceive(activity, event);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }
}
