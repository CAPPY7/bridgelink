package app.bridgelink.android.ui

import androidx.compose.ui.test.assertIsDisplayed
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
        val model = PhoneModel()
        model.received = listOf(ReceivedRow(7, "notes.pdf", 1200, 50))
        compose.setContent { HomePage(model, QuietActions) }
        compose.onNodeWithText("Received from the Mac").assertIsDisplayed()
        compose.onNodeWithText("notes.pdf").assertIsDisplayed()
    }

    @Test
    fun homeShowsConnectedWhenLinked() {
        val model = PhoneModel()
        model.linked = true
        model.linkPhase = "PAIRED"
        model.macName = "Studio"
        compose.setContent { HomePage(model, QuietActions) }
        compose.onNodeWithText("Connected to Studio").assertIsDisplayed()
    }

    @Test
    fun homeShowsConnectingPhase() {
        val model = PhoneModel()
        model.linked = false
        model.linkPhase = "CONNECTING"
        compose.setContent { HomePage(model, QuietActions) }
        compose.onNodeWithText("Reconnecting…").assertIsDisplayed()
    }
}

private object QuietActions : PhoneActions {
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
    override fun checkUpdate() {}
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
