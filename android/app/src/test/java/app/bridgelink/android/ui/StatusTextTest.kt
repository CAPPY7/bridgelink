package app.bridgelink.android.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusTextTest {
    @Test
    fun dotTitleAndBatteries() {
        assertEquals("on", StatusText.dot("Paired with the Mac"))
        assertEquals("the Mac", StatusText.title("Paired with the Mac"))
        assertEquals("off", StatusText.dot("Not connected"))
        assertEquals("off", StatusText.dot("Forgot this Mac"))
        assertEquals("wait", StatusText.dot("Match code 123456"))
        assertEquals("80%", StatusText.macBattery(listOf("Sent", "Mac battery 80%", "Mac battery 10%")))
        assertEquals("—", StatusText.macBattery(emptyList()))
        assertEquals("40% charging", StatusText.phoneBattery(40, true))
        assertEquals("—", StatusText.phoneBattery(-1, false))
        val bare = listOf("192.168.1.20", "10.0.0.2:8787", "Found 10.0.0.2", "[fe80::1]", "fe80::1")
        for (line in bare) {
            val linked = StatusText.detail(true, "PAIRED", line)
            val idle = StatusText.detail(false, "IDLE", line)
            assertFalse(line, StatusText.addressOnly(linked))
            assertFalse(line, StatusText.addressOnly(idle))
            assertNotEquals(line, linked)
            assertNotEquals(line, idle)
            assertTrue(linked.contains(" "))
            assertTrue(idle.contains(" "))
        }
        assertFalse(StatusText.addressOnly("Found the Mac on this Wi-Fi. Connecting…"))
        assertEquals("Paired with the kitchen Mac", StatusText.detail(true, "PAIRED", "Paired with the kitchen Mac"))
    }
}
