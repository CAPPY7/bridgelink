package app.bridgelink.android;

import android.util.Log;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.LargeTest;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.Until;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.FileOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;

import app.bridgelink.android.protocol.Frame;

/** Timed instrumented checks. Each line is "PERF name N.N ms". Limits fail a real stall. */
@RunWith(AndroidJUnit4.class)
@LargeTest
public class PerfDeviceTest {
    private static final double HOME_LIMIT_MS = 12000;
    private static final double ROUND_TRIP_LIMIT_MS = 2000;
    private static final double FILE_LIMIT_MS = 15000;

    @Test
    public void homeOpen() {
        android.content.Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Prefs.open(target).edit().putBoolean("setup_done", true).commit();
        long start = System.nanoTime();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
            boolean saw = device.wait(Until.hasObject(By.text("BridgeLink")), (long) HOME_LIMIT_MS);
            double ms = (System.nanoTime() - start) / 1_000_000.0;
            report("android.homeOpen", ms);
            Assert.assertTrue(saw);
            Assert.assertTrue(ms < HOME_LIMIT_MS);
        }
    }

    @Test
    public void pairingFrameRoundTrip() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            Thread peer = new Thread(() -> {
                try (Socket accepted = server.accept()) {
                    byte[] buf = new byte[64];
                    int n = accepted.getInputStream().read(buf);
                    if (n > 0) accepted.getOutputStream().write(buf, 0, n);
                } catch (Exception ignored) {
                }
            });
            peer.start();
            try (Socket client = new Socket("127.0.0.1", server.getLocalPort())) {
                byte[] frame = Frame.encode(Frame.JSON, "{\"type\":\"ping\"}".getBytes(StandardCharsets.UTF_8));
                long start = System.nanoTime();
                client.getOutputStream().write(frame);
                client.getOutputStream().flush();
                byte[] back = new byte[frame.length];
                int got = 0;
                while (got < back.length) {
                    int n = client.getInputStream().read(back, got, back.length - got);
                    if (n < 0) break;
                    got += n;
                }
                double ms = (System.nanoTime() - start) / 1_000_000.0;
                report("android.frameRoundTrip", ms);
                Assert.assertEquals(frame.length, got);
                Assert.assertTrue(ms < ROUND_TRIP_LIMIT_MS);
            }
            peer.join(2000);
        }
    }

    @Test
    public void receiveOneMegabyte() throws Exception {
        android.content.Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();
        FileBridge bridge = new FileBridge(target);
        String id = "0123456789abcdef0123456789abcdef";
        int chunk = 32 * 1024;
        int chunks = (1024 * 1024) / chunk;
        byte[] block = new byte[chunk];
        Arrays.fill(block, (byte) 7);
        String encoded = Base64.getEncoder().encodeToString(block);
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        long start = System.nanoTime();
        String began = bridge.begin(id, "one.bin", 1024L * 1024L);
        Assert.assertTrue(began, began != null && began.startsWith("Receiving"));
        long offset = 0;
        for (int i = 0; i < chunks; i++) {
            String error = bridge.chunk(id, offset, encoded);
            Assert.assertNull(error);
            digest.update(block);
            offset += block.length;
        }
        String sha = hex(digest.digest());
        String saved = bridge.finish(id, sha);
        double ms = (System.nanoTime() - start) / 1_000_000.0;
        report("android.fileReceive1MB", ms);
        Assert.assertNotNull(saved);
        Assert.assertFalse(saved.startsWith("The file") || saved.startsWith("Could not") || saved.startsWith("That file"));
        Assert.assertTrue(ms < FILE_LIMIT_MS);
    }

    private static void report(String name, double ms) {
        String line = String.format(Locale.US, "PERF %s %.1f ms", name, ms);
        System.out.println(line);
        Log.i("PERF", line);
        try (FileOutputStream out = new FileOutputStream("/data/local/tmp/bridgelink-perf.txt", true)) {
            out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static String hex(byte[] digest) {
        StringBuilder builder = new StringBuilder(digest.length * 2);
        for (byte value : digest) builder.append(String.format(Locale.US, "%02x", value));
        return builder.toString();
    }
}
