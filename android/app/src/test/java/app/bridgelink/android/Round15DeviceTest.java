package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import com.google.gson.JsonObject;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.lang.reflect.Method;
import java.util.List;

import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.ui.Page;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class Round15DeviceTest {
    @Test
    public void macAwakeClearsAsleepText() throws Exception {
        LinkService core = attached();
        core.installChannels();
        core.paired = true;
        core.macAsleep = true;
        new LinkReceive(core).onLine(Envelope.make("mac_awake", "mac", new JsonObject()).toJsonString());
        assertFalse(core.macAsleep);
    }

    @Test
    public void helloOkClearsAsleepThroughReceive() throws Exception {
        LinkService core = attached();
        core.installChannels();
        core.paired = false;
        core.macAsleep = true;
        new LinkReceive(core).onLine(Envelope.make("hello_ok", "mac", new JsonObject()).toJsonString());
        assertFalse(core.macAsleep);
    }

    @Test
    public void notificationTitleConnectedToMac() throws Exception {
        LinkService core = attached();
        core.installChannels();
        core.paired = true;
        core.publish("Paired with the Mac", null);
        NotificationManager manager = core.getSystemService(NotificationManager.class);
        Notification note = Shadows.shadowOf(manager).getNotification(LinkCore.NOTE_ID);
        assertEquals("Connected to the Mac", note.extras.getCharSequence(Notification.EXTRA_TITLE).toString());
    }

    @Test
    public void homeShowsConnectedWhenLinked() {
        assertEquals("Connected to Studio", app.bridgelink.android.ui.StatusText.INSTANCE.title(true, "PAIRED", "Studio"));
        assertEquals("on", app.bridgelink.android.ui.StatusText.INSTANCE.dot(true, "PAIRED"));
    }

    @Test
    public void homeShowsConnectingPhase() {
        assertEquals("Reconnecting…", app.bridgelink.android.ui.StatusText.INSTANCE.title(false, "CONNECTING", ""));
        assertEquals("wait", app.bridgelink.android.ui.StatusText.INSTANCE.dot(false, "BACKOFF"));
    }

    @Test
    public void showAllReceivedIntentOpensList() throws Exception {
        LinkService core = attached();
        core.installChannels();
        assertTrue(core.getSystemService(NotificationManager.class).getNotificationChannel(LinkCore.FILES_CHANNEL) != null);
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class);
        intent.putExtra("page", "received");
        try (org.robolectric.android.controller.ActivityController<MainActivity> controller =
                     Robolectric.buildActivity(MainActivity.class, intent)) {
            MainActivity activity = controller.create().get();
            assertEquals(Page.History, activity.getModel().getPage());
            Intent again = new Intent(intent);
            again.putExtra("page", "received");
            activity.onNewIntent(again);
            assertEquals(Page.History, activity.getModel().getPage());
        }
    }

    @Test
    public void autoStopEndsCameraWhenIdle() {
        PhoneSix six = new PhoneSix(ApplicationProvider.getApplicationContext(), new PhoneSix.Out() {
            @Override
            public void frame(String type, JsonObject payload) {
            }

            @Override
            public void status(String line) {
            }
        });
        six.noteCamera(true, 1L);
        List<String> stopped = six.autoTick(1L + 10 * 60_000L);
        assertTrue(stopped.contains("Camera"));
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
