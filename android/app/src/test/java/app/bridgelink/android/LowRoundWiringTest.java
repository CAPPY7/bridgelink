package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.content.BroadcastReceiver;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.net.Socket;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;

/**
 * 1.3.4 low items on the phone, through the real wiring:
 * L4 a fake Mac that accepts the TLS link and closes without answering, and
 * L2 the Settings "Codes match" state coming from the real link events.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class LowRoundWiringTest {
    private SecretKey savedHeld;
    private Object savedCached;
    private SSLServerSocket server;
    private final List<String> statuses = new ArrayList<>();
    private Object receiver;

    @Before
    public void giveTheTestAKey() throws Exception {
        // Robolectric has no Android Keystore. A normal AES key lets Prefs save and read a token,
        // so the phone reconnects with its token like a real paired phone.
        Field held = Prefs.class.getDeclaredField("heldKey");
        held.setAccessible(true);
        Field cached = Prefs.class.getDeclaredField("cached");
        cached.setAccessible(true);
        Prefs.open(ApplicationProvider.getApplicationContext());
        savedHeld = (SecretKey) held.get(null);
        savedCached = cached.get(null);
        KeyGenerator gen = KeyGenerator.getInstance("AES");
        gen.init(256);
        SecretKey key = gen.generateKey();
        held.set(null, key);
        Object sealed = savedCached;
        if (sealed != null && sealed.getClass().getName().contains("SealedPrefs")) {
            Field k = sealed.getClass().getDeclaredField("key");
            k.setAccessible(true);
            k.set(sealed, key);
        }
    }

    @After
    public void restore() throws Exception {
        if (server != null) server.close();
        Field held = Prefs.class.getDeclaredField("heldKey");
        held.setAccessible(true);
        held.set(null, savedHeld);
        Field cached = Prefs.class.getDeclaredField("cached");
        cached.setAccessible(true);
        cached.set(null, savedCached);
        android.content.Context app = ApplicationProvider.getApplicationContext();
        Prefs.open(app).edit().remove("token").remove("fp").commit();
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            pool.submit(() -> HistoryDatabase.get(app).history().clear()).get();
        } finally {
            pool.shutdown();
        }
    }

    private static String fingerprintOfFakeMac() throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        java.io.File cert = new java.io.File("src/androidTest/assets/fake-mac.p12");
        if (!cert.exists()) cert = new java.io.File("app/src/androidTest/assets/fake-mac.p12");
        try (InputStream in = new java.io.FileInputStream(cert)) {
            ks.load(in, "android".toCharArray());
        }
        java.security.cert.Certificate c = ks.getCertificate("mac");
        byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(c.getEncoded());
        StringBuilder b = new StringBuilder();
        for (byte v : d) b.append(String.format("%02x", v));
        return b.toString();
    }

    private SSLServerSocket silentMac() throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        // The repo's existing test-only fake Mac certificate (also used by the emulator tests).
        java.io.File cert = new java.io.File("src/androidTest/assets/fake-mac.p12");
        if (!cert.exists()) cert = new java.io.File("app/src/androidTest/assets/fake-mac.p12");
        try (InputStream in = new java.io.FileInputStream(cert)) {
            ks.load(in, "android".toCharArray());
        }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(ks, "android".toCharArray());
        SSLContext c = SSLContext.getInstance("TLS");
        c.init(kmf.getKeyManagers(), null, null);
        SSLServerSocket ss = (SSLServerSocket) c.getServerSocketFactory().createServerSocket(0);
        Thread t = new Thread(() -> {
            while (!ss.isClosed()) {
                try (Socket s = ss.accept()) {
                    s.setSoTimeout(3000);
                    InputStream in = s.getInputStream();
                    byte[] b = new byte[8192];
                    in.read(b); // read the hello, answer nothing, close.
                } catch (Exception ignored) {
                }
            }
        }, "silent-mac");
        t.setDaemon(true);
        t.start();
        return ss;
    }

    private static Object get(Object target, String name) throws Exception {
        Field f = LinkCore.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    @Test
    public void threeSilentReconnectsShowTheHintAndThePhoneKeepsTrying() throws Exception {
        server = silentMac();
        LinkService core = attachedService();
        String fp = fingerprintOfFakeMac();
        Prefs.open(core).edit().putString("fp", fp).putString("token", "tokentokentoken1")
                .putString("macTokens", app.bridgelink.android.protocol.MacTokens.put("", fp, "tokentokentoken1")).commit();
        assertEquals("tokentokentoken1", Prefs.open(core).getString("token", ""));
        listen(core);
        core.connect("127.0.0.1", server.getLocalPort(), "");
        long end = System.currentTimeMillis() + 40_000;
        while (System.currentTimeMillis() < end && core.silentRetry.count() < 4) {
            Thread.sleep(100);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                    .idleFor(java.time.Duration.ofSeconds(2));
        }
        assertTrue("silent tries counted: " + core.silentRetry.count(), core.silentRetry.count() >= 4);
        synchronized (statuses) {
            assertTrue("hint shown: " + statuses, statuses.contains(app.bridgelink.android.protocol.SilentRetry.HINT));
            int first = statuses.indexOf(app.bridgelink.android.protocol.SilentRetry.HINT);
            assertTrue("the first tries just say Reconnecting", statuses.subList(0, first).contains("Reconnecting…"));
        }
        assertFalse("still retrying, not stopped", core.linkState.phase == app.bridgelink.android.protocol.LinkState.Phase.FATAL);
        ((java.util.concurrent.atomic.AtomicInteger) get(core, "generation")).incrementAndGet();
        core.closeSocket();
        core.main.removeCallbacksAndMessages(null);
    }

    /** Records every status the link service broadcasts, the same events MainActivity gets. */
    private void listen(LinkCore core) {
        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(android.content.Context context, Intent intent) {
                String s = intent.getStringExtra(LinkCore.EXTRA_STATUS);
                if (s != null) synchronized (statuses) { statuses.add(s); }
            }
        };
        androidx.core.content.ContextCompat.registerReceiver(core, (BroadcastReceiver) receiver,
                new android.content.IntentFilter(LinkService.EVENT), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Test
    public void matchCodeEventsDriveTheSettingsCodesMatchState() throws Exception {
        try (org.robolectric.android.controller.ActivityController<MainActivity> controller =
                     Robolectric.buildActivity(MainActivity.class)) {
            MainActivity activity = controller.create().get();
            LinkService core = attachedService();
            assertFalse(activity.getModel().getMatchShown());
            core.matchCode = "123 456";
            core.publish("Match code 123 456. Tap Codes match on the phone and the Mac.", null);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Intent event = lastEvent(core);
            assertTrue(event.getBooleanExtra(LinkCore.EXTRA_MATCH, false));
            deliver(activity, event);
            assertTrue("a code is on screen", activity.getModel().getMatchShown());

            core.matchCode = "";
            core.publish("Reconnecting…", null);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            deliver(activity, lastEvent(core));
            assertFalse("no code any more", activity.getModel().getMatchShown());
        }
    }

    private Intent lastEvent(LinkCore core) {
        org.robolectric.shadows.ShadowApplication app =
                org.robolectric.Shadows.shadowOf((android.app.Application) core.getApplicationContext());
        Intent found = null;
        for (Intent i : app.getBroadcastIntents()) {
            if (LinkService.EVENT.equals(i.getAction())) found = i;
        }
        return found;
    }

    private static void deliver(MainActivity activity, Intent event) {
        try {
            Field field = MainActivity.class.getDeclaredField("events");
            field.setAccessible(true);
            ((BroadcastReceiver) field.get(activity)).onReceive(activity, event);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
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
