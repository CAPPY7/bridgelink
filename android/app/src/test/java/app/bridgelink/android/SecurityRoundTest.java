package app.bridgelink.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import app.bridgelink.android.protocol.PairGate;

import java.io.File;
import java.util.Arrays;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Security round (B5, B6): the test-only activity is closed to other apps, and the pair question shows everything. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class SecurityRoundTest {
    private static final String KEY = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90";

    @Test
    public void pairQuestionShowsEveryAddressTheWholeKeyAndTheWarning() {
        PairGate gate = PairGate.offer("", "", KEY.toUpperCase(java.util.Locale.US), "192.168.1.5",
                Arrays.asList("192.168.1.5", "10.0.0.7"));
        assertFalse(gate.differentMac);
        assertEquals(64, KEY.length());
        assertTrue(gate.detail, gate.detail.contains(KEY));
        assertTrue(gate.detail, gate.detail.contains("Mac address: 192.168.1.5, 10.0.0.7"));
        assertTrue(gate.detail, gate.detail.contains("Only pair with a Mac you are looking at right now."));
        assertFalse("no shortened key", gate.detail.contains("…"));
    }

    @Test
    public void differentMacQuestionAlsoShowsTheWholeKeyAndWarning() {
        String old = "ff".repeat(32);
        PairGate gate = PairGate.offer(old, "0123456789abcdef0123", KEY, "192.168.1.5", Arrays.asList("192.168.1.5"));
        assertTrue(gate.differentMac);
        assertTrue(gate.detail, gate.detail.contains(KEY));
        assertTrue(gate.detail, gate.detail.contains("192.168.1.5"));
        assertTrue(gate.detail, gate.detail.contains(PairGate.LOOK_WARNING));
    }

    @Test
    public void pairingLinkOnThePhoneShowsTheWholeKeyAndAllAddresses() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).create().get();
        activity.getModel().setPair("bridgelink://pair?v=1&host=192.168.1.5&port=8787&fp=" + KEY
                + "&pin=123456&hosts=192.168.1.5,10.0.0.7");
        activity.getWork().stagePair();
        assertTrue(activity.getModel().getAskPair());
        String detail = activity.getModel().getPairDetail();
        assertTrue(detail, detail.contains(KEY));
        assertTrue(detail, detail.contains("192.168.1.5"));
        assertTrue(detail, detail.contains("10.0.0.7"));
        assertTrue(detail, detail.contains(PairGate.LOOK_WARNING));
    }

    @Test
    public void releaseTestActivityIsNotOpenToOtherApps() throws Exception {
        File manifest = file("src/release/AndroidManifest.xml");
        assertTrue("release manifest must exist: " + manifest, manifest.exists());
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        NodeList activities = factory.newDocumentBuilder().parse(manifest).getElementsByTagName("activity");
        assertTrue(activities.getLength() > 0);
        for (int i = 0; i < activities.getLength(); i++) {
            Element activity = (Element) activities.item(i);
            assertEquals(activity.getAttribute("android:name") + " must not be exported",
                    "false", activity.getAttribute("android:exported"));
            assertEquals(0, activity.getElementsByTagName("intent-filter").getLength());
        }
    }

    private static File file(String path) {
        File here = new File(path);
        return here.exists() ? here : new File("app", path);
    }
}
