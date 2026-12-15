package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.net.Uri;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowContentResolver;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

/** 1.3.2 audit 2 fixes, driven through the real LinkDesk send line and the shipped manifest. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class AuditTwoTest {
    private static final String[] DOMAINS = {
            "root", "file", "database", "sharedpref", "external",
            "device_root", "device_file", "device_database", "device_sharedpref"};

    // M-A2: two sends in a row go one after the other. Before, each had its own thread and they mixed.
    @Test
    public void twoSendsGoOneAtATime() throws Exception {
        LinkService core = attachedService();
        core.files = new FileBridge(core);
        core.paired = true;
        java.io.ByteArrayOutputStream wire = connectFakeMac(core);
        try {
            Uri first = Uri.parse("content://app.bridgelink.test/first");
            Uri second = Uri.parse("content://app.bridgelink.test/second");
            ShadowContentResolver resolver = Shadows.shadowOf(core.getContentResolver());
            resolver.registerInputStream(first, new ByteArrayInputStream(new byte[300 * 1024]));
            byte[] other = new byte[300 * 1024];
            other[0] = 1;
            resolver.registerInputStream(second, new ByteArrayInputStream(other));
            core.desk.sendFiles(first.toString());
            core.desk.sendFiles(second.toString());
            long end = System.currentTimeMillis() + 60_000;
            List<String> order = new ArrayList<>();
            while (System.currentTimeMillis() < end) {
                order = order(wire);
                if (order.size() >= 4) break;
                Thread.sleep(50);
            }
            assertEquals("each file must finish before the next one starts",
                    List.of("file_begin", "file_end", "file_begin", "file_end"), order);
        } finally {
            core.closeSocket();
            for (int i = 0; i < 40 && app.bridgelink.android.protocol.FrameChannel.deadlineThreads() > 0; i++) {
                Thread.sleep(50);
            }
        }
    }

    // M-A2: a send that waits in line still gets a fresh Cancel, and the line is one background thread.
    @Test
    public void sendLineIsOneBackgroundThread() throws Exception {
        LinkService core = attachedService();
        java.util.concurrent.atomic.AtomicReference<String> name = new java.util.concurrent.atomic.AtomicReference<>();
        core.desk.sendLine.submit(() -> name.set(Thread.currentThread().getName())).get();
        assertEquals("bridgelink-file", name.get());
        java.util.concurrent.atomic.AtomicReference<String> again = new java.util.concurrent.atomic.AtomicReference<>();
        core.desk.sendLine.submit(() -> again.set(Thread.currentThread().getName() + "@" + Thread.currentThread().getId())).get();
        java.util.concurrent.atomic.AtomicReference<String> third = new java.util.concurrent.atomic.AtomicReference<>();
        core.desk.sendLine.submit(() -> third.set(Thread.currentThread().getName() + "@" + Thread.currentThread().getId())).get();
        assertEquals("the same thread runs every send", again.get(), third.get());
    }

    // M-A3: Android 12+ phone-to-phone transfer and cloud backup leave out all BridgeLink data.
    @Test
    public void manifestLeavesEverythingOutOfBackupAndTransfer() throws Exception {
        Element application = (Element) parse(file("src/main/AndroidManifest.xml")).getElementsByTagName("application").item(0);
        assertEquals("false", application.getAttribute("android:allowBackup"));
        assertEquals("@xml/data_extraction_rules", application.getAttribute("android:dataExtractionRules"));
        Document rules = parse(file("src/main/res/xml/data_extraction_rules.xml"));
        for (String section : new String[] {"cloud-backup", "device-transfer"}) {
            NodeList found = rules.getElementsByTagName(section);
            assertEquals(section + " must be there once", 1, found.getLength());
            NodeList excludes = ((Element) found.item(0)).getElementsByTagName("exclude");
            Set<String> left = new HashSet<>();
            for (int i = 0; i < excludes.getLength(); i++) {
                Element exclude = (Element) excludes.item(i);
                if (".".equals(exclude.getAttribute("path"))) left.add(exclude.getAttribute("domain"));
            }
            for (String domain : DOMAINS) assertTrue(section + " must leave out " + domain, left.contains(domain));
            assertEquals(section + " must include nothing", 0, ((Element) found.item(0)).getElementsByTagName("include").getLength());
        }
    }

    private static List<String> order(java.io.ByteArrayOutputStream wire) {
        String sent;
        synchronized (wire) {
            sent = new String(wire.toByteArray(), StandardCharsets.ISO_8859_1);
        }
        List<String> out = new ArrayList<>();
        int at = 0;
        while (true) {
            int begin = sent.indexOf("\"file_begin\"", at);
            int end = sent.indexOf("\"file_end\"", at);
            if (begin < 0 && end < 0) break;
            if (end < 0 || (begin >= 0 && begin < end)) {
                out.add("file_begin");
                at = begin + 1;
            } else {
                out.add("file_end");
                at = end + 1;
            }
        }
        return out;
    }

    private static File file(String path) {
        File here = new File(path);
        return here.exists() ? here : new File("app", path);
    }

    private static Document parse(File file) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        return factory.newDocumentBuilder().parse(file);
    }

    /** A real FrameChannel over an in-memory socket, as OwnerBugsTest does. */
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
}
