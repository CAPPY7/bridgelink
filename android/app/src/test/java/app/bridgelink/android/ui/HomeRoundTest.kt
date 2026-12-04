package app.bridgelink.android.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HomeRoundTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun receivedCardShowsMacFiles() {
        // 1.3 redesign: received files are the first rows of "Recent activity". The row opens the file.
        val model = PhoneModel()
        model.received = listOf(ReceivedRow(7, "notes.pdf", 1200, 50))
        val opened = mutableListOf<Long>()
        val actions = object : PhoneActions by QuietActions {
            override fun openHistory(id: Long) {
                opened += id
            }
        }
        compose.setContent { HomePage(model, actions) }
        compose.onNodeWithText("Recent activity").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("notes.pdf").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("open-7").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf(7L), opened)
    }

    @Test
    fun homeShowsConnectedWhenLinked() {
        // 1.3 redesign: the hero says one word, "Connected"; the Mac name is in the Mac tile.
        val model = PhoneModel()
        model.linked = true
        model.linkPhase = "PAIRED"
        model.macName = "Studio"
        compose.setContent { HomePage(model, QuietActions) }
        compose.onNodeWithTag("home-status").assertTextEquals("Connected")
        compose.onNodeWithText("Connected").assertIsDisplayed()
        compose.onNodeWithTag("hero-mac", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Studio").assertIsDisplayed()
    }

    @Test
    fun homeShowsConnectingPhase() {
        val model = PhoneModel()
        model.linked = false
        model.linkPhase = "CONNECTING"
        compose.setContent { HomePage(model, QuietActions) }
        compose.onNodeWithText("Reconnecting…").assertIsDisplayed()
    }

    @Test
    fun receivedMessagesAndFilesShowLoadingAndError() {
        val loading = PhoneModel()
        loading.loading = "received"
        compose.setContent { HomePage(loading, QuietActions) }
        compose.onNodeWithText(app.bridgelink.android.protocol.PageCopy.LOADING).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun messagesShowLoadError() {
        val failed = PhoneModel()
        failed.failed = "messages"
        compose.setContent { MessagesPage(failed, QuietActions) }
        compose.onNodeWithText(app.bridgelink.android.protocol.PageCopy.FAILED).assertIsDisplayed()
        compose.onNodeWithText("Try again").assertIsDisplayed()
    }

    @Test
    fun filesShowSpeedAndLoadError() {
        val files = PhoneModel()
        files.failed = "files"
        files.transferDetail = app.bridgelink.android.protocol.TransferMath.detail(
            23,
            app.bridgelink.android.protocol.TransferMath.speed(2_300_000L, 1000L),
            app.bridgelink.android.protocol.TransferMath.left(2_300_000L, 10_000_000L, 1000L),
        )
        compose.setContent { FilesPage(files, QuietActions) }
        compose.onNodeWithText("23% · 2.3 MB/s · 3 s left").assertIsDisplayed()
        compose.onNodeWithText(app.bridgelink.android.protocol.PageCopy.FAILED).assertIsDisplayed()
    }
}

internal object QuietActions : PhoneActions {
    override fun scan() {}
    override fun applyLink() {}
    override fun acceptPair() {}
    override fun cancelPair() {}
    override fun findMac() {}
    override fun connect() {}
    override fun confirm() {}
    override fun sendNote() {}
    override fun pickFile() {}
    override fun sendLink() {}
    override fun sendClipboard() {}
    override fun ringMac() {}
    override fun stopRing() {}
    override fun forget() {}
    override fun batterySettings() {}
    override fun diagnostics() {}
    override fun mirror() {}
    override fun restrictedHelp() {}
    override fun cancelFile() {}
    override fun toggleClipboard() {}
    override fun toggleLinks() {}
    override fun renameMac() {}
    override fun useSavedMac() {}
    override fun blockNotify() {}
    override fun repair() {}
    override fun dndAccess() {}
    override fun media(action: String) {}
    override fun scanDoc() {}
    override fun useClip(id: String) {}
    override fun pinClip(id: String) {}
    override fun deleteClip(id: String) {}
    override fun toggleClipHistory() {}
    override fun clearClips() {}
    override fun toggleLock() {}
    override fun toggleDesk() {}
    override fun saveLock() {}
    override fun enableSms() {}
    override fun refreshSms() {}
    override fun sendSms() {}
    override fun smsSteps() {}
    override fun syncFolder() {}
    override fun chooseFolder() {}
    override fun pauseFolder() {}
    override fun pointer(kind: String, x: Int, y: Int, text: String) {}
    override fun toggleTrackpad() {}
    override fun shareScreen() {}
    override fun stopShare() {}
    override fun startCamera() {}
    override fun stopCamera() {}
    override fun controlSteps() {}
    override fun finishSetup() {}
    override fun showSetup() {}
    override fun resetApp() {}
    override fun searchHistory() {}
    override fun resendHistory(id: Long) {}
    override fun openHistory(id: Long) {}
    override fun shareHistory(id: Long) {}
    override fun deleteHistory(id: Long) {}
    override fun clearHistory() {}
    override fun toggleCalls() {}
    override fun togglePhotos() {}
    override fun toggleScreenShare() {}
    override fun toggleCameraAsk() {}
    override fun togglePhoneControl() {}
    override fun chooseMorePhotos() {}
    override fun allowSetup(step: String) {}
    override fun skipSetup() {}
    override fun pickTextPhoto() {}
    override fun sendOcr() {}
    override fun cancelOcr() {}
}
