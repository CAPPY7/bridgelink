package app.bridgelink.android;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;

import androidx.core.content.ContextCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.LargeTest;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.GrantPermissionRule;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.Until;

import com.google.gson.JsonObject;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.InputStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;

import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.Frame;
import app.bridgelink.android.protocol.Proof;

/** Pair once, move the listener to the next port, and come back with the saved token. */
@RunWith(AndroidJUnit4.class)
@LargeTest
public class ReconnectEmulatorTest {
    private static final String PIN = "123456";

    @Rule
    public GrantPermissionRule notifications =
            GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS);

    private final List<String> statuses = Collections.synchronizedList(new ArrayList<>());
    private Context target;
    private FakeMac mac;
    private BroadcastReceiver receiver;
    private ActivityScenario<MainActivity> scenario;

    @Before
    public void setUp() throws Exception {
        target = InstrumentationRegistry.getInstrumentation().getTargetContext();
        target.stopService(new Intent(target, LinkService.class));
        Prefs.open(target).edit().clear().commit();
        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String status = intent.getStringExtra(LinkService.EXTRA_STATUS);
                if (status != null) statuses.add(status);
            }
        };
        ContextCompat.registerReceiver(target, receiver, new IntentFilter(LinkService.EVENT), ContextCompat.RECEIVER_NOT_EXPORTED);
        mac = new FakeMac(0);
        mac.start();
    }

    @After
    public void tearDown() {
        if (scenario != null) scenario.close();
        if (mac != null) mac.close();
        if (receiver != null) {
            try {
                target.unregisterReceiver(receiver);
            } catch (Exception ignored) {
            }
        }
        target.stopService(new Intent(target, LinkService.class));
    }

    @Test(timeout = 180_000)
    public void tokenReconnectUsesBrowsedPortWithoutANewPair() throws Exception {
        String link = "bridgelink://pair?v=1&host=127.0.0.1&port=" + mac.port
                + "&fp=" + mac.fingerprint + "&pin=" + PIN;
        scenario = ActivityScenario.launch(new Intent(Intent.ACTION_VIEW, Uri.parse(link), target, MainActivity.class));
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        Assert.assertTrue(device.wait(Until.hasObject(By.text("Pair")), 20_000));
        device.findObject(By.text("Pair")).click();
        waitForCount("Paired with the Mac", 1, 40_000);
        String token = Prefs.open(target).getString("token", "");
        Assert.assertTrue(token != null && token.length() >= 16);
        int firstPort = mac.port;
        mac.moveTo(firstPort + 1);
        Thread.sleep(400);
        int tokenHellos = mac.tokenHellos;
        int pairedBefore = countStatus("Paired with the Mac");
        scenario.onActivity(activity -> {
            LinkCore live = LinkCore.running;
            Assert.assertNotNull(live);
            live.reconnect.found("127.0.0.1", mac.port);
        });
        waitForCount("Paired with the Mac", pairedBefore + 1, 40_000);
        Assert.assertTrue("browse port was not used", mac.tokenHellos > tokenHellos);
        Assert.assertEquals(Integer.toString(mac.port), Prefs.open(target).getString("port", ""));
        Assert.assertEquals(token, Prefs.open(target).getString("token", ""));
        Assert.assertEquals(0, mac.sasAfterMove);
    }

    /**
     * The app was open, then it is gone: the activity finishes and the link service stops.
     * Starting MainActivity again must bring the link back with no Pair tap.
     * am force-stop kills this instrumentation process, so the test cannot survive that command.
     */
    @Test(timeout = 180_000)
    public void closedAppRelaunchConnectsWithoutATap() throws Exception {
        String link = "bridgelink://pair?v=1&host=127.0.0.1&port=" + mac.port
                + "&fp=" + mac.fingerprint + "&pin=" + PIN;
        scenario = ActivityScenario.launch(new Intent(Intent.ACTION_VIEW, Uri.parse(link), target, MainActivity.class));
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        Assert.assertTrue(device.wait(Until.hasObject(By.text("Pair")), 20_000));
        device.findObject(By.text("Pair")).click();
        waitForCount("Paired with the Mac", 1, 40_000);
        scenario.close();
        scenario = null;
        target.stopService(new Intent(target, LinkService.class));
        Thread.sleep(400);
        int hellos = mac.tokenHellos;
        int paired = countStatus("Paired with the Mac");
        scenario = ActivityScenario.launch(MainActivity.class);
        long end = System.currentTimeMillis() + 40_000;
        while (System.currentTimeMillis() < end && mac.tokenHellos <= hellos && countStatus("Paired with the Mac") <= paired) {
            Thread.sleep(250);
        }
        Assert.assertTrue("link did not return without a tap", mac.tokenHellos > hellos || countStatus("Paired with the Mac") > paired);
    }

    private void waitForCount(String part, int needed, long timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            if (countStatus(part) >= needed) return;
            try {
                Thread.sleep(250);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                Assert.fail("interrupted");
            }
        }
        Assert.fail("never saw " + needed + " of " + part + " " + statuses + " mac=" + mac.log);
    }

    private int countStatus(String part) {
        int found = 0;
        synchronized (statuses) {
            for (String status : statuses) {
                if (status.contains(part)) found++;
            }
        }
        return found;
    }

    private static final class FakeMac implements AutoCloseable {
        final List<String> log = Collections.synchronizedList(new ArrayList<>());
        final String fingerprint;
        volatile int port;
        volatile String lastToken = "";
        volatile int tokenHellos;
        volatile int sasAfterMove;
        private volatile SSLServerSocket server;
        private final SSLContext context;
        private final AtomicBoolean open = new AtomicBoolean(true);
        private volatile boolean moved;
        private Thread thread;

        FakeMac(int bind) throws Exception {
            KeyStore store = KeyStore.getInstance("PKCS12");
            try (InputStream in = InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("fake-mac.p12")) {
                store.load(in, "android".toCharArray());
            }
            KeyManagerFactory keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keys.init(store, "android".toCharArray());
            context = SSLContext.getInstance("TLS");
            context.init(keys.getKeyManagers(), null, null);
            fingerprint = fingerprintOf((X509Certificate) store.getCertificate("mac"));
            listen(bind);
        }

        void start() {
            thread = new Thread(this::acceptLoop, "fake-mac-reconnect");
            thread.setDaemon(true);
            thread.start();
        }

        void moveTo(int next) throws Exception {
            moved = true;
            try {
                server.close();
            } catch (Exception ignored) {
            }
            listen(next);
        }

        private void listen(int bind) throws Exception {
            server = (SSLServerSocket) context.getServerSocketFactory()
                    .createServerSocket(bind, 8, InetAddress.getByName("127.0.0.1"));
            port = server.getLocalPort();
        }

        @Override
        public void close() {
            open.set(false);
            try {
                server.close();
            } catch (Exception ignored) {
            }
        }

        private void acceptLoop() {
            while (open.get()) {
                try {
                    SSLSocket socket = (SSLSocket) server.accept();
                    socket.setSoTimeout(20_000);
                    try {
                        session(socket);
                    } finally {
                        try {
                            socket.close();
                        } catch (Exception ignored) {
                        }
                    }
                } catch (Exception error) {
                    if (open.get()) log.add("accept " + error.getClass().getSimpleName());
                }
            }
        }

        private void session(SSLSocket socket) throws Exception {
            socket.startHandshake();
            Frame.Parser parser = new Frame.Parser();
            byte[] buffer = new byte[8192];
            InputStream in = socket.getInputStream();
            int count;
            while (open.get() && (count = in.read(buffer)) >= 0) {
                if (count == 0) continue;
                for (Frame frame : parser.push(java.util.Arrays.copyOf(buffer, count))) {
                    if (frame.type != Frame.JSON) continue;
                    Envelope message = Envelope.parse(new String(frame.payload, StandardCharsets.UTF_8));
                    if ("hello".equals(message.type)) onHello(socket, message);
                    else if ("ping".equals(message.type)) write(socket, Envelope.make("pong", "mac", new JsonObject()));
                    else if ("sas".equals(message.type) || "sas_reveal".equals(message.type) || "sas_confirm".equals(message.type)) {
                        if (moved) sasAfterMove++;
                    }
                }
            }
        }

        private void onHello(SSLSocket socket, Envelope message) throws Exception {
            String proof = message.text("proof");
            String token = message.text("token");
            if (!proof.isEmpty()) {
                if (!Proof.matches(PIN, fingerprint, proof)) return;
                sendPaired(socket, true);
                return;
            }
            if (!token.isEmpty()) {
                if (!token.equals(lastToken)) return;
                tokenHellos++;
                sendPaired(socket, false);
            }
        }

        private void sendPaired(SSLSocket socket, boolean fresh) throws Exception {
            if (fresh || lastToken.isEmpty()) lastToken = randomHex(32);
            JsonObject payload = new JsonObject();
            payload.addProperty("token", lastToken);
            payload.addProperty("deviceId", UUID.randomUUID().toString());
            write(socket, Envelope.make("paired", "mac", payload));
        }

        private static void write(SSLSocket socket, Envelope envelope) throws Exception {
            byte[] frame = Frame.encode(Frame.JSON, envelope.toJsonString().getBytes(StandardCharsets.UTF_8));
            socket.getOutputStream().write(frame);
            socket.getOutputStream().flush();
        }

        private static String fingerprintOf(X509Certificate certificate) throws Exception {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded());
            StringBuilder builder = new StringBuilder();
            for (byte value : digest) builder.append(String.format(Locale.US, "%02x", value));
            return builder.toString();
        }

        private static String randomHex(int bytes) {
            byte[] raw = new byte[bytes];
            new SecureRandom().nextBytes(raw);
            StringBuilder builder = new StringBuilder(raw.length * 2);
            for (byte value : raw) builder.append(String.format(Locale.US, "%02x", value));
            return builder.toString();
        }
    }
}
