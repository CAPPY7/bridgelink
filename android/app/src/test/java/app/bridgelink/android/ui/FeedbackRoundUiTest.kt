package app.bridgelink.android.ui

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.bridgelink.android.protocol.SharedFolderGate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Round feedback2 on the phone: Shared Folder hidden, the progress card everywhere, and pop-ups for buttons. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FeedbackRoundUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun count(tag: String): Int =
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size

    private fun recorder(): PhoneActions = object : PhoneActions by QuietActions {
        override fun cancelFile() {
            calls += "cancelFile"
        }
    }

    @After
    fun hideAgain() {
        SharedFolderGate.ON = false
    }

    @Test
    fun filesPageHidesSharedFolderWhileTheSwitchIsOff() {
        SharedFolderGate.ON = false
        compose.setContent { FilesPage(PhoneModel(), recorder()) }
        assertEquals("Shared tile still shows", 0, count("folder-on"))
        assertEquals("Shared folder card still shows", 0, count("shared-folder"))
        compose.onNodeWithTag("files-send").assertExists()
        compose.onNodeWithTag("scan-doc").assertExists()
    }

    @Test
    fun theOneSwitchBringsSharedFolderBack() {
        SharedFolderGate.ON = true
        compose.setContent { FilesPage(PhoneModel(), recorder()) }
        assertEquals(1, count("folder-on"))
        assertEquals(1, count("shared-folder"))
    }

    @Test
    fun homeShowsTheFileCardWithNameDirectionAndCancel() {
        val model = PhoneModel()
        model.transferDetail = "40% · 1.0 MB/s · 2 s left\n16.0 MB of 40.0 MB · 24.0 MB left"
        model.transferTitle = "Receiving film.mov from the Mac"
        compose.setContent { HomePage(model, recorder()) }
        compose.onNodeWithTag("home-progress").performScrollTo()
        compose.onNodeWithTag("transfer-word", useUnmergedTree = true).assertTextContains("Receiving film.mov from the Mac")
        compose.onNodeWithTag("transfer-detail", useUnmergedTree = true).assertTextContains("24.0 MB left", substring = true)
        compose.onNodeWithTag("files-cancel").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("cancelFile"), calls)
    }

    @Test
    fun homeHasNoFileCardWhenNothingIsMoving() {
        compose.setContent { HomePage(PhoneModel(), recorder()) }
        assertEquals(0, count("home-progress"))
    }

    @Test
    fun buttonStatusesPopUpButIncomingOnesStayQuiet() {
        val model = PhoneModel()
        val before = model.toastSeq
        model.status = "Clipboard sync is on"
        assertEquals("Clipboard sync is on", model.toast)
        assertEquals(before + 1, model.toastSeq)
        model.status = "Cancelling the file send"
        assertEquals("Cancelling the send…", model.toast)
        val seq = model.toastSeq
        model.status = "Paired with the Mac"
        assertEquals("a link event is not a button pop-up", seq, model.toastSeq)
    }
}
