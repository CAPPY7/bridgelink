package app.bridgelink.android.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.3.2 owner bugs on the real screens: the send row goes away, Settings names the Mac. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OwnerBugsUiTest {
    @get:Rule
    val compose = createComposeRule()

    private fun tagCount(tag: String): Int =
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size

    @Test
    fun cancelSendShowsOnlyWhileAFileIsGoing() {
        val model = PhoneModel()
        compose.setContent { SendPage(model, QuietActions) }
        compose.waitForIdle()
        assertEquals(0, tagCount("cancel-file"))
        compose.runOnIdle { model.transferDetail = "40% · 1.0 MB/s · 9 s left" }
        compose.waitForIdle()
        assertEquals(1, tagCount("cancel-file"))
        // LinkDesk sends TransferEnd.CLEAR (an empty line) when the file is done or cancelled.
        compose.runOnIdle { model.transferDetail = "" }
        compose.waitForIdle()
        assertEquals(0, tagCount("cancel-file"))
    }

    @Test
    fun connectedSettingsNeverSaysNoMacPaired() {
        val model = PhoneModel()
        model.linked = true
        model.macName = ""
        compose.setContent { SettingsPage(model, QuietActions) }
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasText("No Mac paired yet")).fetchSemanticsNodes().size)
        assertTrue(compose.onAllNodes(hasText("Your Mac")).fetchSemanticsNodes().isNotEmpty())
        compose.runOnIdle { model.macName = "Kazuto's MacBook" }
        compose.waitForIdle()
        assertTrue(compose.onAllNodes(hasText("Kazuto's MacBook")).fetchSemanticsNodes().isNotEmpty())
        assertEquals(0, compose.onAllNodes(hasText("No Mac paired yet")).fetchSemanticsNodes().size)
    }
}
