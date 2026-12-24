package app.bridgelink.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Page(val label: String, val title: String) {
    Home("Home", "Home"),
    Send("Send", "Send"),
    Notifications("Alerts", "Notifications"),
    Messages("Texts", "Messages"),
    Files("Files", "Files"),
    History("History", "History"),
    Remote("Remote", "Remote"),
    Mirror("Mirror", "Mirror"),
    Settings("Settings", "Settings"),
    More("More", "More"),
}

/** What the screen shows. The activity owns this object and writes it from the link service. */
class PhoneModel {
    var page by mutableStateOf(Page.Home)
    private var statusText by mutableStateOf("Not connected")

    /**
     * The status line. Round feedback2: a button's answer also pops up at the bottom of the screen.
     * Lines set here come from buttons on this screen. Lines from the link go through onStatus,
     * which pops up only the ones ToastWords picks.
     */
    var status: String
        get() = statusText
        set(value) {
            statusText = value
            app.bridgelink.android.protocol.ToastWords.fromButton(value)?.let { showToast(it) }
        }

    /** "Sending x to the Mac" or "Receiving x from the Mac" over the file card. */
    var transferTitle by mutableStateOf("")
    var linked by mutableStateOf(false)
    var linkPhase by mutableStateOf("IDLE")
    var macAllows by mutableStateOf(false)
    var macAccess by mutableStateOf(false)
    var lines by mutableStateOf(listOf<String>())
    var host by mutableStateOf("")
    var port by mutableStateOf("8787")
    var pin by mutableStateOf("")
    var pair by mutableStateOf("")
    var message by mutableStateOf("")
    var link by mutableStateOf("")
    var phoneBattery by mutableStateOf("—")
    var macBattery by mutableStateOf("—")
    var restricted by mutableStateOf(false)
    var version by mutableStateOf("")
    var macName by mutableStateOf("")
    /** True while this phone holds a pairing token for a Mac. Forget and "reconnects by itself" depend on it. */
    var macSaved by mutableStateOf(false)
    /** A match code is on screen now, so "Codes match" can be used (1.3.4). */
    var matchShown by mutableStateOf(false)
    /** The phone's own name for the Home hero, like "OnePlus 9". Empty shows "This phone". */
    var phoneName by mutableStateOf("")
    var blockApp by mutableStateOf("")
    var installedApps by mutableStateOf(listOf<AppChoice>())
    var blockedApps by mutableStateOf(setOf<String>())
    var appQuery by mutableStateOf("")
    var nowPlaying by mutableStateOf("Nothing is playing")
    var clips by mutableStateOf(listOf<ClipRow>())
    var clipHistory by mutableStateOf(false)
    var clipQuery by mutableStateOf("")
    var lockOn by mutableStateOf(false)
    var atDesk by mutableStateOf(false)
    var lockFar by mutableStateOf("70")
    var lockDelay by mutableStateOf("30")
    var volume by mutableStateOf("40")
    var messages by mutableStateOf(listOf<SmsRow>())
    var smsTo by mutableStateOf("")
    var smsBody by mutableStateOf("")
    var smsOn by mutableStateOf(false)
    /** The open Texts conversation: null shows the list, "" a new message, otherwise the number. */
    var smsThread by mutableStateOf<String?>(null)
    var sim by mutableStateOf("0")
    var simCount by mutableStateOf(1)
    var folderOn by mutableStateOf(false)
    var folderPaused by mutableStateOf(false)
    var folderLabel by mutableStateOf("Documents/BridgeLink Shared")
    var typeText by mutableStateOf("")
    var trackpadOn by mutableStateOf(false)
    var dragMode by mutableStateOf(false)
    var mirrorQuality by mutableStateOf("medium")
    var mirrorStatus by mutableStateOf("The Mac window shows this phone after you allow the screen.")
    var camFacing by mutableStateOf("back")
    var camZoom by mutableStateOf("1")
    var camFlash by mutableStateOf(false)
    var camMic by mutableStateOf(false)
    var setupDone by mutableStateOf(true)
    var askPair by mutableStateOf(false)
    var pairTitle by mutableStateOf("")
    var pairDetail by mutableStateOf("")
    var pairButton by mutableStateOf("Pair")
    var pairDifferent by mutableStateOf(false)
    var pendingFp by mutableStateOf("")
    var pendingHosts by mutableStateOf("")
    var history by mutableStateOf(listOf<HistoryRow>())
    var received by mutableStateOf(listOf<ReceivedRow>())
    var historyQuery by mutableStateOf("")
    var callsOn by mutableStateOf(false)
    var photosOn by mutableStateOf(false)
    var screenShareOn by mutableStateOf(false)
    var cameraAskOn by mutableStateOf(false)
    var phoneControlOn by mutableStateOf(false)
    var setupIndex by mutableStateOf(0)
    var permLines by mutableStateOf(listOf<String>())
    var ocrText by mutableStateOf("")
    var ocrWarn by mutableStateOf(false)
    var partialPhotos by mutableStateOf(false)
    var transferDetail by mutableStateOf("")
    var loading by mutableStateOf("")
    var failed by mutableStateOf("")
    /** A short confirmation at the bottom of the screen, like "Notification mirroring is on". */
    var toast by mutableStateOf("")
    var toastSeq by mutableStateOf(0)

    fun showToast(text: String) {
        if (text.isBlank()) return
        toast = text
        toastSeq += 1
    }

    /** MainActivity calls this for every link status. The snackbar uses the same words. */
    fun onStatus(next: String?) {
        if (next == null) return
        statusText = next
        app.bridgelink.android.protocol.ToastWords.fromStatus(next)?.let { showToast(it) }
    }
    private val pace = app.bridgelink.android.protocol.PointerPace()
    private var paceNow = 0L

    /** Home trackpad. Fractions are kept until a whole pixel is ready. */
    fun dragDelta(dx: Double, dy: Double): IntArray? {
        paceNow += 16
        return pace.add(dx, dy, paceNow)
    }

    fun dragUp(): IntArray? = pace.flush()

    fun beginLoad(page: String) {
        loading = page
        if (failed == page) failed = ""
    }

    fun ready(page: String) {
        if (loading == page) loading = ""
        if (failed == page) failed = ""
    }

    fun fail(page: String) {
        loading = ""
        failed = page
    }
}

data class AppChoice(val label: String, val pkg: String)

data class ClipRow(val id: String, val text: String, val pinned: Boolean)

data class HistoryRow(
    val id: Long,
    val kind: String,
    val direction: String,
    val title: String,
    val body: String,
    val status: String,
    val size: Long = 0,
    val at: Long = 0,
)

data class ReceivedRow(val id: Long, val name: String, val size: Long, val at: Long)

data class SmsRow(val id: String, val address: String, val body: String, val incoming: Boolean, val at: Long = 0)

/** Buttons on the screen. MainActivity does the real work. */
interface PhoneActions {
    fun scan()
    fun applyLink()
    fun acceptPair()
    fun cancelPair()
    fun findMac()
    fun connect()
    fun confirm()
    fun sendNote()
    fun pickFile()
    fun sendLink()
    fun sendClipboard()
    fun ringMac()
    fun stopRing()
    fun forget()
    fun batterySettings()
    fun diagnostics()
    fun mirror()
    fun restrictedHelp()
    fun cancelFile()
    fun toggleClipboard()
    fun toggleLinks()
    fun renameMac()
    fun useSavedMac()
    fun blockNotify()
    fun toggleBlockedApp(pkg: String) {}
    fun repair()
    fun dndAccess()
    fun media(action: String)
    fun scanDoc()
    fun useClip(id: String)
    fun pinClip(id: String)
    fun deleteClip(id: String)
    fun toggleClipHistory()
    fun clearClips()
    fun toggleLock()
    fun toggleDesk()
    fun saveLock()
    fun enableSms()
    fun refreshSms()
    fun sendSms()
    fun smsSteps()
    fun syncFolder()
    fun chooseFolder()
    fun pauseFolder()
    fun pointer(kind: String, x: Int, y: Int, text: String)
    fun toggleTrackpad()
    fun shareScreen()
    fun stopShare()
    fun startCamera()
    fun stopCamera()
    fun controlSteps()
    fun finishSetup()
    fun showSetup()
    fun resetApp()
    fun searchHistory()
    fun resendHistory(id: Long)
    fun openHistory(id: Long)
    fun shareHistory(id: Long)
    fun deleteHistory(id: Long)
    fun clearHistory()
    fun toggleCalls()
    fun togglePhotos()
    fun toggleScreenShare()
    fun toggleCameraAsk()
    fun togglePhoneControl()
    fun chooseMorePhotos()
    fun allowSetup(step: String)
    fun skipSetup()
    fun pickTextPhoto()
    fun sendOcr()
    fun cancelOcr()
}
