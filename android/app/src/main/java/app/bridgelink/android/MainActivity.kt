package app.bridgelink.android

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import app.bridgelink.android.ui.BridgeApp
import app.bridgelink.android.ui.PhoneActions
import app.bridgelink.android.ui.PhoneModel
import app.bridgelink.android.ui.StatusText
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

/** Compose shell. LinkService still owns the socket. */
class MainActivity : AppCompatActivity(), PhoneActions {
    val model = PhoneModel()
    val work by lazy { PhoneWork(this) }
    val easy by lazy { EasyWork(this) }
    val five by lazy { FiveWork(this) }
    val six by lazy { SixWork(this) }
    val polish by lazy { Polish(this) }
    var browser: MacBrowser? = null

    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (!uris.isNullOrEmpty()) work.sendMany(uris)
    }

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@registerForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: SecurityException) {
            model.status = "That folder was not kept."
            return@registerForActivityResult
        }
        Prefs.open(this).edit().putString("folderTree", uri.toString()).apply()
        model.folderLabel = FolderPlace.label(this)
        model.status = "Shared folder is " + model.folderLabel
        five.chooseFolder()
    }

    private val scanPhoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) easy.sendScan(uri)
    }

    private val scanPdf = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val uri = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pdf?.uri
            ?: GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pages?.firstOrNull()?.imageUri
        if (uri != null) easy.sendScan(uri) else model.status = "No scan was saved"
    }

    private val blePermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) easy.saveLock(true) else model.status = "Bluetooth was not allowed, so the Mac will not lock when you leave."
    }

    private val textPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        model.status = "Reading the photo…"
        TextFromPhoto.read(this, uri, object : TextFromPhoto.Done {
            override fun text(value: String) {
                runOnUiThread {
                    model.ocrText = value
                    model.ocrWarn = app.bridgelink.android.protocol.Features.looksSensitive(value)
                    model.status = if (value.isEmpty()) "No words were found in that photo." else "Check the words, then send or cancel."
                }
            }

            override fun failed(message: String) {
                runOnUiThread { model.status = message }
            }
        })
    }

    private val featurePermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        work.refreshPermissions()
        AppBlockStore.refresh(this, model)
        val allowed = granted.values.all { it }
        if (!allowed) model.status = "That permission was not allowed. You can try again in Settings."
        else model.status = "Permission saved."
        model.showToast(app.bridgelink.android.protocol.ToastWords.permission(allowed))
    }

    val screenConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        six.onScreen(result.resultCode, result.data)
    }

    val camPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) six.openCamera() else model.status = "Camera was not allowed."
    }

    private val events = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val next = intent?.getStringExtra(LinkService.EXTRA_STATUS)
            val line = intent?.getStringExtra(LinkService.EXTRA_LINE)
            if (intent?.hasExtra(LinkService.EXTRA_LINKED) == true) {
                model.linked = intent.getBooleanExtra(LinkService.EXTRA_LINKED, false)
            }
            val phase = intent?.getStringExtra(LinkService.EXTRA_PHASE)
            // "Codes match" in Settings shows only while a match code is on screen.
            if (intent?.hasExtra(LinkCore.EXTRA_MATCH) == true) {
                model.matchShown = intent.getBooleanExtra(LinkCore.EXTRA_MATCH, false)
            }
            if (!phase.isNullOrEmpty()) model.linkPhase = phase
            val prefs = Prefs.open(this@MainActivity)
            model.macAllows = prefs.getBoolean("trackpadMac", false)
            model.macAccess = prefs.getBoolean("trackpadAccess", false)
            val macBattery = StatusText.macBatteryFromStatus(next)
            if (macBattery != null) {
                // The Mac battery belongs on its card. It must not replace the connection line.
                refreshMacBattery()
            } else if (next != null) {
                model.onStatus(next)
                six.onAsk(next)
                if (next.startsWith("Playing ") || next.startsWith("Paused ") || next == "Nothing is playing") {
                    model.nowPlaying = next
                }
                if (next.startsWith("Could not send") || next.startsWith("Could not store") || next.startsWith("That file")) {
                    model.fail("files")
                }
            }
            if (!line.isNullOrEmpty()) work.remember(line)
            if (intent?.hasExtra(LinkService.EXTRA_LINKED) == true) refreshMacBattery()
            if (model.linked) work.refreshMacName()
            // The Mac forgot this phone (or a pairing was refused): the old Mac name must not stay on screen.
            val saved = app.bridgelink.android.protocol.PairState.tokenSaved(prefs.getString("token", ""))
            if (app.bridgelink.android.protocol.PairState.dropName(model.macSaved, saved, model.linked)) model.macName = ""
            model.macSaved = saved
            val macVolume = app.bridgelink.android.protocol.VolumeStep.parse(prefs.getString("macVolume", ""))
            if (macVolume != null && macVolume != seenMacVolume) {
                seenMacVolume = macVolume
                model.volume = macVolume
            }
            val transfer = intent?.getStringExtra(LinkService.EXTRA_TRANSFER)
            if (transfer != null) {
                model.transferDetail = transfer
                model.transferTitle = if (transfer.isEmpty()) "" else app.bridgelink.android.protocol.TransferWords.title(next) ?: model.transferTitle
            }
            easy.refreshClips()
            five.refresh()
        }
    }

    private var seenMacVolume = ""

    private val batteryWatch = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            readBattery(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        work.load()
        easy.load()
        five.refresh()
        six.load()
        polish.load()
        model.phoneName = android.provider.Settings.Global.getString(contentResolver, "device_name")
            ?.takeIf { it.isNotBlank() } ?: android.os.Build.MODEL.orEmpty()
        setContent { BridgeApp(model, this) }
        work.openLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        work.openLink(intent)
    }

    override fun onStart() {
        super.onStart()
        model.linked = LinkService.linked()
        if (model.linked) model.linkPhase = "PAIRED"
        // The app may open while a match code is already on screen.
        model.matchShown = app.bridgelink.android.protocol.MatchShown.fromStatus(model.status, model.linked)
        ContextCompat.registerReceiver(this, events, IntentFilter(LinkService.EVENT), ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(
            this,
            batteryWatch,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )
        model.restricted = work.restrictedBlocked()
        work.refreshPermissions()
        AppBlockStore.refresh(this, model)
        refreshMacBattery()
        if (model.linked && StatusText.detail(true, "PAIRED", model.status) != model.status) model.status = "Paired with the Mac"
        work.autoConnect()
        work.afterNotifyAsk()
    }

    /** The saved Mac battery, shown only while linked. */
    fun refreshMacBattery() {
        val saved = Prefs.open(this).getString(app.bridgelink.android.protocol.MacBatteryLine.PREF, "")
        model.macBattery = app.bridgelink.android.protocol.MacBatteryLine.shown(model.linked, saved)
    }

    override fun onResume() {
        super.onResume()
        visible = true
    }

    override fun onPause() {
        visible = false
        super.onPause()
    }

    companion object {
        /** True while this screen is in front. A file from the Mac opens the save picker only then. */
        @JvmField
        @Volatile
        var visible = false
    }

    override fun onStop() {
        unregisterReceiver(events)
        unregisterReceiver(batteryWatch)
        super.onStop()
    }

    override fun onDestroy() {
        browser?.stop()
        super.onDestroy()
    }

    fun launchPicker() {
        picker.launch(arrayOf("*/*"))
    }

    fun uiSendNote(text: String) {
        model.message = text
        sendNote()
    }

    fun uiForget() = forget()

    fun uiConnectWithPin(value: String) {
        model.pin = value
        connect()
    }

    fun uiConfirm() = confirm()

    override fun scan() = work.scan()
    override fun applyLink() = work.applyLink()
    override fun acceptPair() = work.acceptPair()
    override fun cancelPair() = work.cancelPair()
    override fun findMac() = work.findMac()
    override fun connect() = work.connect()
    override fun confirm() = work.confirm()
    override fun sendNote() = work.sendNote()
    override fun pickFile() = launchPicker()
    override fun sendLink() = work.sendLink()
    override fun sendClipboard() = work.sendClipboard()
    override fun ringMac() = work.ringMac()
    override fun stopRing() = work.stopRing()
    override fun forget() = work.forget()
    override fun batterySettings() = work.batterySettings()
    override fun diagnostics() = work.diagnostics()
    override fun mirror() = work.mirror()
    override fun restrictedHelp() = work.restrictedHelp()
    override fun cancelFile() = work.cancelFile()
    override fun toggleClipboard() = work.toggleClipboard()
    override fun toggleLinks() = work.toggleLinks()
    override fun renameMac() = work.renameMac()
    override fun useSavedMac() = work.useSavedMac()
    override fun blockNotify() = work.blockNotify()
    override fun toggleBlockedApp(pkg: String) = AppBlockStore.toggle(this, model, pkg)
    override fun repair() = work.repair()
    override fun dndAccess() = work.dndAccess()
    override fun media(action: String) = easy.media(action)
    override fun scanDoc() = startScan()
    override fun useClip(id: String) = easy.useClip(id)
    override fun pinClip(id: String) = easy.pinClip(id)
    override fun deleteClip(id: String) = easy.deleteClip(id)
    override fun toggleClipHistory() = easy.toggleClipHistory()
    override fun clearClips() = easy.clearClips()
    override fun toggleLock() = requestLock()
    override fun toggleDesk() = easy.toggleDesk()
    override fun saveLock() = easy.saveLock()
    override fun enableSms() = five.enableSms()
    override fun refreshSms() = five.refreshSms()
    override fun sendSms() = five.sendSms()
    override fun smsSteps() = five.smsSteps()
    override fun syncFolder() = five.syncFolder()
    override fun chooseFolder() = folderPicker.launch(FolderPlace.pickerStart())
    override fun pauseFolder() = five.pauseFolder()
    override fun pointer(kind: String, x: Int, y: Int, text: String) = five.pointer(kind, x, y, text)
    override fun toggleTrackpad() = five.toggleTrackpad()
    override fun shareScreen() = six.shareScreen()
    override fun stopShare() = six.stopShare()
    override fun startCamera() = six.startCamera()
    override fun stopCamera() = six.stopCamera()
    override fun controlSteps() = six.controlSteps()
    override fun finishSetup() = polish.finishSetup()
    override fun showSetup() = polish.showSetup()
    override fun resetApp() = polish.reset()
    override fun searchHistory() = work.searchHistory()
    override fun resendHistory(id: Long) = work.resendHistory(id)
    override fun openHistory(id: Long) = work.openHistory(id)
    override fun shareHistory(id: Long) = work.shareHistory(id)
    override fun deleteHistory(id: Long) = work.deleteHistory(id)
    override fun clearHistory() = work.clearHistory()
    override fun toggleCalls() = work.toggleCalls(featurePermission)
    override fun togglePhotos() = work.togglePhotos(featurePermission)
    override fun toggleScreenShare() = work.toggleScreenShare()
    override fun toggleCameraAsk() = work.toggleCameraAsk()
    override fun togglePhoneControl() = work.togglePhoneControl()
    override fun chooseMorePhotos() = work.chooseMorePhotos()
    override fun allowSetup(step: String) = work.allowSetup(step, featurePermission)
    override fun skipSetup() = work.skipSetup()
    override fun pickTextPhoto() = textPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    override fun sendOcr() = work.sendOcr()
    override fun cancelOcr() = work.cancelOcr()

    private fun startScan() {
        try {
            val options = GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(8)
                .setResultFormats(
                    GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                    GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                )
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()
            GmsDocumentScanning.getClient(options).getStartScanIntent(this)
                .addOnSuccessListener { sender ->
                    scanPdf.launch(IntentSenderRequest.Builder(sender).build())
                }
                .addOnFailureListener {
                    model.status = "Document scanner is not on this phone. Pick a photo instead."
                    scanPhoto.launch("image/*")
                }
        } catch (_: Throwable) {
            model.status = "Document scanner is not on this phone. Pick a photo instead."
            scanPhoto.launch("image/*")
        }
    }

    private fun requestLock() {
        if (model.lockOn) {
            easy.saveLock(false)
            return
        }
        val needed = if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.BLUETOOTH,
            )
        }
        val missing = needed.any {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing) blePermission.launch(needed) else easy.saveLock(true)
    }

    private fun readBattery(intent: Intent?) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return
        val percent = (level * 100) / scale
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        model.phoneBattery = StatusText.phoneBattery(percent, charging)
    }
}
