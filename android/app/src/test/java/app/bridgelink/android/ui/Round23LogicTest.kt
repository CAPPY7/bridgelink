package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Round 2 logic. Each new symbol is missing on 1.2.2. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Round23LogicTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun themeDoesNotEnableDynamicColour() {
        assertFalse(BridgeScheme.DYNAMIC)
    }

    @Test
    fun railStartsAt600() {
        assertFalse(ShellWidth.usesRail(359))
        assertFalse(ShellWidth.usesRail(599))
        assertTrue(ShellWidth.usesRail(600))
        assertTrue(ShellWidth.usesRail(840))
    }

    @Test
    fun linkFaceMapsTheFourStates() {
        assertEquals(LinkLook.CONNECTED, LinkFace.look(true, "PAIRED", "Not connected"))
        assertEquals("Connected", LinkFace.label(LinkLook.CONNECTED))
        assertEquals(LinkLook.CONNECTING, LinkFace.look(false, "CONNECTING", "Reconnecting…"))
        assertEquals("Connecting", LinkFace.label(LinkLook.CONNECTING))
        assertEquals(LinkLook.FAILED, LinkFace.look(false, "FATAL", "Could not reach the Mac"))
        assertEquals("Could not reach the Mac", LinkFace.explain(LinkLook.FAILED, "Could not reach the Mac"))
        assertEquals(LinkLook.DISCONNECTED, LinkFace.look(false, "IDLE", "Not connected"))
        assertEquals("Disconnected", LinkFace.label(LinkLook.DISCONNECTED))
        assertFalse(LinkFace.label(LinkLook.DISCONNECTED) == "Not connected")
    }

    @Test
    fun twoStripsReadTheSameLinkFace() {
        val model = PhoneModel()
        model.linked = false
        model.linkPhase = "FATAL"
        model.status = "Could not reach the Mac"
        compose.setContent {
            Column {
                LinkStrip(model, "link-state")
                LinkStrip(model, "link-settings")
            }
        }
        val failed = compose.onAllNodes(hasText("Failed", substring = false)).fetchSemanticsNodes().size
        val reason = compose.onAllNodes(hasText("Could not reach the Mac", substring = false)).fetchSemanticsNodes().size
        assertEquals(2, failed)
        assertEquals(2, reason)
    }

    @Test
    fun messagesEmptyUsesPageStateCopy() {
        assertEquals("No text messages yet.", PageStateCopy.empty("messages"))
        val model = PhoneModel()
        compose.setContent { MessagesPage(model, QuietActions) }
        compose.onNodeWithText(PageStateCopy.empty("messages")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun historyLoadingUsesTheRealPage() {
        val loading = PhoneModel()
        loading.loading = "history"
        compose.setContent { HistoryPage(loading, QuietActions) }
        compose.onNodeWithText(PageStateCopy.sentence(true, false)).assertIsDisplayed()
    }

    @Test
    fun historyErrorUsesTheRealPage() {
        val failed = PhoneModel()
        failed.failed = "history"
        compose.setContent { HistoryPage(failed, QuietActions) }
        compose.onNodeWithText(PageStateCopy.sentence(false, true)).assertIsDisplayed()
        compose.onNodeWithText("Try again").assertIsDisplayed()
    }

    @Test
    fun longFileNameTruncatesInTheMiddleAndSizesUseUnits() {
        val name = "quarterly-report-final-version.pdf"
        val cut = FileRowText.middle(name, 16)
        assertTrue(cut.length <= 16)
        assertTrue(cut.contains("…"))
        assertTrue(cut.startsWith("quarter"))
        assertTrue(cut.endsWith(".pdf"))
        assertEquals("2.0 KB", FileRowText.units(2048))
        assertEquals("1.0 MB", FileRowText.units(1024L * 1024L))
        assertEquals("Done", FileRowText.word("done"))
        assertEquals("Failed", FileRowText.word("failed"))
        assertEquals("Sending", FileRowText.word("sending"))
        val model = PhoneModel()
        model.history = listOf(HistoryRow(9, "file", "out", name, "", "done", 2048, System.currentTimeMillis()))
        compose.setContent { HistoryPage(model, QuietActions) }
        compose.onNodeWithText(FileRowText.middle(name, 32)).assertIsDisplayed()
        compose.onNodeWithText("Done").assertIsDisplayed()
    }

    @Test
    fun reducedMotionIsScaleZero() {
        assertTrue(MotionGate.reduced(0f))
        assertFalse(MotionGate.allows(0f))
        assertTrue(MotionGate.allows(1f))
    }

    @Test
    fun contrastFloorComesFromTheTokenHex() {
        val onPrimary = Contrast.ratio("FFFFFF", "0E6B66")
        val lowest = Contrast.lowestText()
        val icon = Contrast.lowestIcon()
        println("CONTRAST onPrimary $onPrimary")
        println("CONTRAST lowestText $lowest")
        println("CONTRAST lowestIcon $icon")
        assertTrue(onPrimary >= 4.5)
        assertTrue(lowest >= 4.5)
        assertTrue(icon >= 3.0)
    }

    @Test
    fun announcementsNameTheChange() {
        assertTrue(Announce.link(LinkLook.FAILED).startsWith("Failed"))
        assertEquals("Transfer finished.", Announce.transfer("Done"))
        assertEquals("Transfer failed.", Announce.transfer("Failed"))
        assertEquals("Transfer sending.", Announce.transfer("Sending"))
    }
}
