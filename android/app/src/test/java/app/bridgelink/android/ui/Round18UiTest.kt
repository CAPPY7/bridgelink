package app.bridgelink.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.1.8 phone screens, drawn with the real composables. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Round18UiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun homeNeverSaysConnectedAndNotConnectedTogether() {
        val model = PhoneModel()
        model.linked = true
        model.linkPhase = "PAIRED"
        model.macName = "Studio"
        model.status = "Not connected"
        compose.setContent { HomePage(model, QuietActions) }
        compose.onNodeWithText("Connected").assertIsDisplayed()
        compose.onNodeWithText("Studio").assertIsDisplayed()
        compose.onNodeWithTag("home-detail").assertTextContains("Encrypted link on this Wi-Fi.")
        assertEquals(0, compose.onAllNodesWithTextCount("Not connected"))
    }

    @Test
    fun unlinkedHomeDropsAStalePairedLine() {
        val model = PhoneModel()
        model.linked = false
        model.linkPhase = "IDLE"
        model.status = "Paired with the Mac"
        compose.setContent { HomePage(model, QuietActions) }
        compose.onNodeWithText("Not connected").assertIsDisplayed()
        assertEquals(0, compose.onAllNodesWithTextCount("Paired with the Mac"))
    }

    @Test
    fun historyRowsReadLikeAnApp() {
        val model = PhoneModel()
        val now = System.currentTimeMillis()
        model.history = listOf(HistoryRow(4, "file", "out", "report.pdf", "", "done", 2048, now - 5 * 60_000))
        compose.setContent { HistoryPage(model, QuietActions) }
        compose.onNodeWithText("report.pdf").assertIsDisplayed()
        compose.onNodeWithTag("history-sub-4").assertTextContains("Sent to the Mac · File · 2.0 KB · 5 min ago")
        assertEquals(0, compose.onAllNodesWithTextCount("out file · report.pdf"))
    }

    @Test
    fun remotePageHasVolumeButtonsThatSend() {
        val model = PhoneModel()
        model.volume = "40"
        val sent = mutableListOf<String>()
        val actions = object : PhoneActions by QuietActions {
            override fun media(action: String) {
                sent += action
            }
        }
        compose.setContent { VolumeControl(model, actions) }
        compose.onNodeWithTag("volume-label").assertTextContains("Mac volume · 40%")
        compose.onNodeWithTag("volume-up").performClick()
        compose.waitForIdle()
        assertEquals(listOf("volume:50"), sent)
        assertEquals("50", model.volume)
        compose.onNodeWithTag("volume-down").performClick()
        compose.waitForIdle()
        assertEquals("volume:40", sent.last())
    }

    @Test
    fun toastShowsAtTheBottom() {
        val model = PhoneModel()
        compose.setContent { BridgeApp(model, QuietActions) }
        model.showToast("Notification mirroring is on")
        compose.waitForIdle()
        compose.onNodeWithText("Notification mirroring is on").assertIsDisplayed()
        assertFalse(model.toast.isEmpty())
    }

    @Test
    fun notificationDismissStatusShowsTheSnackbar() {
        val model = PhoneModel()
        compose.setContent { BridgeApp(model, QuietActions) }
        val line = app.bridgelink.android.protocol.ToastWords.fromStatus("Dismissed a notification")
        model.showToast(line!!)
        compose.waitForIdle()
        compose.onNodeWithText("Notification dismissed").assertIsDisplayed()
        compose.onNodeWithTag("toast").assertIsDisplayed()
    }

    @Test
    fun dismissStatusGoesThroughOnStatus() {
        val model = PhoneModel()
        compose.setContent { BridgeApp(model, QuietActions) }
        model.onStatus("Dismissed a notification")
        compose.waitForIdle()
        compose.onNodeWithTag("toast").assertIsDisplayed()
        compose.onNodeWithText("Notification dismissed").assertIsDisplayed()
    }

    @Test
    fun sharedFolderPermissionGoesThroughOnStatus() {
        val model = PhoneModel()
        compose.setContent { BridgeApp(model, QuietActions) }
        model.onStatus("Turn on Shared folder on the phone, then try again.")
        compose.waitForIdle()
        compose.onNodeWithTag("toast").assertIsDisplayed()
        // The status line and the snackbar both show this sentence.
        assertEquals(2, compose.onAllNodesWithTextCount("Turn on Shared folder on the phone, then try again."))
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String): Int =
        onAllNodes(androidx.compose.ui.test.hasText(text, substring = false)).fetchSemanticsNodes().size
}
