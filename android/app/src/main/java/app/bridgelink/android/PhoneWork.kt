package app.bridgelink.android

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.ActivityCompat
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import app.bridgelink.android.protocol.Features
import app.bridgelink.android.protocol.HostMerge
import app.bridgelink.android.protocol.MacList
import app.bridgelink.android.protocol.MacTokens
import app.bridgelink.android.protocol.PairGate
import app.bridgelink.android.protocol.PairingLink
import app.bridgelink.android.protocol.RestrictedHelp
import app.bridgelink.android.protocol.StageRules
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.LinkedHashSet

/** Pairing, send, and diagnostics. The service still moves the bytes. */
class PhoneWork(private val activity: MainActivity) {
    private val model get() = activity.model

    fun load() {
        val prefs = Prefs.open(activity)
        model.host = prefs.getString("host", "") ?: ""
        model.port = prefs.getString("port", "8787") ?: "8787"
        model.pin = ""
        val flags = prefs.getString("flags", "") ?: ""
        model.screenShareOn = Features.enabled(flags, "mirror", false)
        model.cameraAskOn = Features.enabled(flags, "camera", false)
        model.phoneControlOn = Features.enabled(flags, "control", false)
        model.version = try {
            activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: ""
        } catch (_: Exception) {
            ""
        }
        HistoryDatabase.readLatest(activity) { lines ->
            activity.runOnUiThread {
                showHistory(lines)
                if (Prefs.keystoreFailed()) rememberOnce(Prefs.WARNING)
                if (Prefs.tokenUnreadable()) rememberOnce(Prefs.UNREADABLE)
                val macs = MacList.names(prefs.getString("macs", "[]"))
                if (macs.isNotEmpty()) rememberOnce(activity.getString(R.string.saved_macs, macs))
            }
        }
        model.restricted = restrictedBlocked()
        refreshMacName()
        searchHistory()
    }

    /** Fill the Mac name from the saved list, so Settings shows it. A name you are typing is kept. */
    fun refreshMacName() {
        val prefs = Prefs.open(activity)
        model.macSaved = app.bridgelink.android.protocol.PairState.tokenSaved(prefs.getString("token", ""))
        if (model.macName.isNotBlank()) return
        val host = (prefs.getString("host", "") ?: "").ifBlank { model.host }
        model.macName = MacList.nameFor(prefs.getString("macs", "[]"), host)
    }

    fun openLink(intent: Intent?) {
        openPage(intent)
        val data = intent?.data ?: return
        if (data.scheme != "bridgelink") return
        model.pair = data.toString()
        stagePair()
    }

    fun openPage(intent: Intent?) {
        when (intent?.getStringExtra("page")) {
            "received" -> {
                model.page = app.bridgelink.android.ui.Page.History
                model.historyQuery = "file"
                searchHistory()
            }
            // The "Your Mac wants ..." notification opens the switches it talks about.
            "settings" -> model.page = app.bridgelink.android.ui.Page.Settings
        }
    }

    fun connect() {
        val host = model.host.trim()
        val portText = model.port.trim()
        val prefs = Prefs.open(activity)
        val merged = HostMerge.merge(prefs.getString("hosts", "") ?: "", host)
        prefs.edit()
            .putString("host", host)
            .putString("hosts", merged)
            .putString("port", portText)
            .remove("pin")
            .apply()
        startLink(LinkService.ACTION_CONNECT, null)
        model.showToast("Connecting to the Mac…")
    }

    fun applyLink() {
        stagePair()
    }

    /** Show the pair question. Does not write the key and does not connect. */
    fun stagePair() {
        val link = PairingLink.parse(model.pair)
        if (link == null) {
            model.status = activity.getString(R.string.bad_link)
            return
        }
        val prefs = Prefs.open(activity)
        val savedFp = prefs.getString("fp", "") ?: ""
        val savedToken = prefs.getString("token", "") ?: ""
        val offer = PairGate.offer(savedFp, savedToken, link.fingerprint, link.host, link.hosts)
        model.host = link.host
        model.port = link.port.toString()
        model.pin = link.pin
        model.pendingFp = link.fingerprint ?: ""
        model.pendingHosts = link.hosts.joinToString(",")
        model.pairTitle = offer.title
        model.pairDetail = offer.detail
        model.pairButton = offer.button
        model.pairDifferent = offer.differentMac
        model.askPair = true
        model.status = offer.title
    }

    fun acceptPair() {
        val prefs = Prefs.open(activity)
        val savedFp = prefs.getString("fp", "") ?: ""
        val savedToken = prefs.getString("token", "") ?: ""
        val offer = PairGate.offer(savedFp, savedToken, model.pendingFp, model.host)
        val editor = prefs.edit()
            .putString("host", model.host.trim())
            .putString("hosts", mergeHosts(prefs.getString("hosts", "") ?: "", model.pendingHosts))
            .putString("port", model.port.trim())
            .remove("pin")
        if (offer.differentMac) {
            var book = prefs.getString("macTokens", "") ?: ""
            if (offer.parkFingerprint.isNotEmpty() && savedToken.length >= 16) {
                book = MacTokens.put(book, offer.parkFingerprint, savedToken)
            }
            editor.putString("macTokens", book).remove("token")
        }
        if (model.pendingFp.isNotEmpty()) {
            editor.putString("fp", model.pendingFp).remove("pendingFp")
        }
        if (!editor.commit()) {
            model.status = activity.getString(R.string.bad_link)
            return
        }
        model.askPair = false
        model.status = activity.getString(R.string.link_saved)
        startLink(LinkService.ACTION_CONNECT, null)
    }

    fun cancelPair() {
        model.askPair = false
        model.pin = ""
        model.status = "Pairing cancelled. The saved Mac was not changed."
    }

    private fun mergeHosts(saved: String, extra: String): String {
        val ordered = LinkedHashSet<String>()
        for (part in (saved + "," + extra).split(",")) {
            val host = part.trim()
            if (host.isNotEmpty()) ordered.add(host)
        }
        return ordered.joinToString(",")
    }

    fun findMac() {
        if (activity.browser == null) {
            activity.browser = MacBrowser(activity, object : MacBrowser.Callback {
                override fun onHost(found: String, port: Int) {
                    activity.runOnUiThread {
                        model.host = found
                        if (port > 0) model.port = port.toString()
                    }
                }

                override fun onStatus(text: String) {
                    activity.runOnUiThread { model.status = text }
                }
            })
        }
        activity.browser?.start()
    }

    fun scan() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        GmsBarcodeScanning.getClient(activity, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue
                if (raw.isNullOrEmpty()) {
                    model.status = activity.getString(R.string.scan_failed)
                    return@addOnSuccessListener
                }
                model.pair = raw
                applyLink()
            }
            .addOnFailureListener {
                model.status = activity.getString(R.string.scan_failed)
            }
    }

    fun confirm() {
        val confirm = Intent(activity, LinkService::class.java)
        confirm.action = LinkService.ACTION_CONFIRM
        ContextCompat.startForegroundService(activity, confirm)
        model.showToast("Waiting for the Mac to confirm the same code")
    }

    fun sendNote() {
        if (model.message.isBlank()) {
            model.showToast("Write a note first")
            return
        }
        startLink(LinkService.ACTION_SEND, model.message)
        model.message = ""
    }

    fun sendLink() {
        if (model.link.isBlank()) {
            model.showToast("Paste a link first")
            return
        }
        val intent = Intent(activity, LinkService::class.java)
        intent.action = LinkService.ACTION_SEND
        intent.putExtra(LinkService.EXTRA_KIND, "link")
        intent.putExtra(LinkService.EXTRA_BODY, model.link.trim())
        ContextCompat.startForegroundService(activity, intent)
        model.link = ""
    }

    fun sendClipboard() {
        val clip = ClipRead.read(activity)
        if (clip.sensitive) {
            model.status = "Skipped a sensitive clipboard"
            return
        }
        val intent = Intent(activity, LinkService::class.java)
        intent.action = LinkService.ACTION_SEND
        intent.putExtra(LinkService.EXTRA_KIND, "clipboard")
        intent.putExtra(LinkService.EXTRA_BODY, clip.text)
        ContextCompat.startForegroundService(activity, intent)
    }

    fun sendPicked(uri: Uri) {
        sendMany(listOf(uri))
    }

    fun sendMany(uris: List<Uri>) {
        if (uris.isEmpty()) return
        for (uri in uris) {
            try {
                activity.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
        }
        val intent = Intent(activity, LinkService::class.java)
        intent.action = LinkService.ACTION_SEND
        intent.putExtra(LinkService.EXTRA_KIND, if (uris.size == 1) "file" else "files")
        intent.putExtra(LinkService.EXTRA_BODY, uris.joinToString("\n") { it.toString() })
        ContextCompat.startForegroundService(activity, intent)
    }

    fun cancelFile() {
        if (model.transferDetail.isEmpty()) {
            model.status = "Nothing is sending"
            return
        }
        val intent = Intent(activity, LinkService::class.java)
        intent.action = LinkService.ACTION_SEND
        intent.putExtra(LinkService.EXTRA_KIND, "cancel-file")
        ContextCompat.startForegroundService(activity, intent)
        model.status = "Cancelling the file send"
    }

    fun toggleClipboard() {
        val prefs = Prefs.open(activity)
        val flags = prefs.getString("flags", "") ?: ""
        val on = Features.enabled(flags, "clipboard", false)
        prefs.edit().putString("flags", StageRules.setFlag(flags, "clipboard", !on)).apply()
        model.status = if (on) "Clipboard sync is off" else "Clipboard sync is on. Sensitive text is skipped."
    }

    fun toggleLinks() {
        val prefs = Prefs.open(activity)
        val on = prefs.getString("linksAlways", "0") == "1"
        prefs.edit().putString("linksAlways", if (on) "0" else "1").apply()
        model.status = if (on) "Links open only while the screen is on" else "Links from the Mac open right away"
    }

    fun renameMac() {
        val prefs = Prefs.open(activity)
        val host = model.host.trim()
        if (host.isEmpty()) {
            model.status = "Connect a Mac before renaming it"
            return
        }
        val next = MacList.rename(prefs.getString("macs", "[]"), host, model.macName)
        prefs.edit().putString("macs", next).apply()
        model.status = "Renamed this Mac"
    }

    fun useSavedMac() {
        val prefs = Prefs.open(activity)
        val saved = MacList.findByName(prefs.getString("macs", "[]"), model.macName)
        if (saved == null) {
            model.status = "No saved Mac with that name"
            return
        }
        val token = MacTokens.tokenFor(prefs.getString("macTokens", ""), saved.fp)
        if (token.length < 16) {
            model.status = "That Mac needs to be paired again"
            return
        }
        prefs.edit()
            .putString("host", saved.host)
            .putString("hosts", HostMerge.merge(prefs.getString("hosts", "") ?: "", saved.host))
            .putString("port", saved.port.toString())
            .putString("fp", saved.fp)
            .putString("token", token)
            .putString("deviceId", saved.deviceId)
            .commit()
        model.host = saved.host
        model.port = saved.port.toString()
        model.status = "Switching to ${saved.name}"
        startLink(LinkService.ACTION_CONNECT, null)
    }

    fun blockNotify() {
        val name = model.blockApp.trim()
        if (name.isEmpty()) {
            model.status = "Type the app package name to block"
            return
        }
        val prefs = Prefs.open(activity)
        val current = prefs.getString("notifyOff", "") ?: ""
        val next = if (current.isEmpty()) name else "$current,$name"
        prefs.edit().putString("notifyOff", next).apply()
        model.blockApp = ""
        model.status = "That app will not be mirrored"
    }

    fun repair() {
        forget()
        scan()
    }

    fun dndAccess() {
        val prefs = Prefs.open(activity)
        val flags = prefs.getString("flags", "") ?: ""
        prefs.edit().putString("flags", StageRules.setFlag(flags, "dnd", true)).apply()
        activity.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        model.status = "Allow Do Not Disturb access, then come back"
    }

    fun ringMac() {
        val find = Intent(activity, LinkService::class.java)
        find.action = LinkService.ACTION_FIND_MAC
        ContextCompat.startForegroundService(activity, find)
        model.showToast("Asking the Mac to ring")
    }

    fun stopRing() {
        val stop = Intent(activity, LinkService::class.java)
        stop.action = LinkService.ACTION_STOP_RING
        ContextCompat.startForegroundService(activity, stop)
        model.showToast("Asked the Mac to stop ringing")
    }

    fun forget() {
        val forget = Intent(activity, LinkService::class.java)
        forget.action = LinkService.ACTION_FORGET
        ContextCompat.startForegroundService(activity, forget)
        model.macName = ""
        model.macSaved = false
        model.status = activity.getString(R.string.forgot_mac)
    }

    fun batterySettings() {
        activity.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    fun mirror() {
        val prefs = Prefs.open(activity)
        var flags = prefs.getString("flags", "") ?: ""
        flags = StageRules.setFlag(flags, "notify", true)
        flags = StageRules.setFlag(flags, "otp", true)
        prefs.edit().putString("flags", flags).apply()
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.RECEIVE_SMS), 2)
        }
        if (restrictedBlocked()) {
            restrictedHelp()
            return
        }
        notifyAsked = true
        activity.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    /** Set when the user went to Android's notification access page, so coming back can say On or Off. */
    var notifyAsked = false

    fun notifyAccessOn(): Boolean =
        androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(activity).contains(activity.packageName)

    /** Called from onStart. Tells the user what happened on the notification access page. */
    fun afterNotifyAsk() {
        if (!notifyAsked) return
        notifyAsked = false
        model.showToast(app.bridgelink.android.protocol.ToastWords.notifyAccess(notifyAccessOn()))
    }

    fun restrictedHelp() {
        AlertDialog.Builder(activity)
            .setTitle("Allow restricted settings")
            .setMessage(RestrictedHelp.stepsText())
            .setPositiveButton("Open app info") { _, _ ->
                val settings = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + activity.packageName),
                )
                activity.startActivity(settings)
            }
            .setNegativeButton("Not now", null)
            .show()
    }

    fun diagnostics() {
        var number = 8787
        try {
            number = model.port.trim().toInt()
        } catch (_: NumberFormatException) {
        }
        val text = app.bridgelink.android.protocol.DiagFile.compose(
            model.version,
            "Android " + Build.VERSION.RELEASE,
            model.status.startsWith("Paired"),
            model.host.trim().isNotEmpty(),
            number,
            model.status,
            app.bridgelink.android.protocol.LinkLog.text(),
        )
        try {
            val dir = File(activity.getExternalFilesDir(null), "diagnostics")
            if (!dir.mkdirs() && !dir.isDirectory) {
                model.status = "Could not save the diagnostics file."
                return
            }
            val file = File(dir, "bridgelink-diagnostics.txt")
            Files.write(file.toPath(), text.toByteArray(StandardCharsets.UTF_8))
            val uri = FileProvider.getUriForFile(activity, activity.packageName + ".files", file)
            val share = Intent(Intent.ACTION_SEND)
            share.type = "text/plain"
            share.putExtra(Intent.EXTRA_STREAM, uri)
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            activity.startActivity(Intent.createChooser(share, "Send diagnostics"))
        } catch (_: Exception) {
            model.status = "Could not save the diagnostics file."
        }
    }

    fun restrictedBlocked(): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        return try {
            val ops = activity.getSystemService(AppOpsManager::class.java) ?: return false
            val mode = ops.unsafeCheckOpNoThrow("android:access_restricted_settings", Process.myUid(), activity.packageName)
            RestrictedHelp.blocked(Build.VERSION.SDK_INT, mode)
        } catch (_: RuntimeException) {
            false
        }
    }

    fun remember(line: String) {
        HistoryDatabase.addLine(activity, line) { lines ->
            activity.runOnUiThread {
                if (lines == null) {
                    model.lines = app.bridgelink.android.protocol.ActivityTidy.tidyLines(listOf(line) + model.lines)
                } else {
                    showHistory(lines)
                }
            }
        }
    }

    private fun rememberOnce(line: String) {
        if (model.lines.any { it.contains(line) }) return
        remember(line)
    }

    private fun showHistory(lines: List<String>) {
        // Round feedback2: no progress or "Cancelling" rows, and no repeats, in the Recent lists.
        model.lines = app.bridgelink.android.protocol.ActivityTidy.tidyLines(lines)
    }

    /**
     * Opening the app reconnects to the saved Mac. After the app is swiped away Android may stop the
     * link service, and nothing else would start it again until the user tapped Connect.
     */
    fun autoConnect(prefs: android.content.SharedPreferences = Prefs.open(activity)): Boolean {
        val host = prefs.getString("host", "") ?: ""
        val token = prefs.getString("token", "") ?: ""
        if (!app.bridgelink.android.protocol.AutoConnect.should(host, token, LinkService.linked(), LinkService.phase())) return false
        model.host = host
        model.port = prefs.getString("port", "8787") ?: "8787"
        model.pin = ""
        model.status = "Reconnecting to the Mac…"
        startLink(LinkService.ACTION_CONNECT, null)
        return true
    }

    private fun startLink(action: String, body: String?) {
        var number = 8787
        try {
            number = model.port.trim().toInt()
        } catch (_: NumberFormatException) {
        }
        val intent = Intent(activity, LinkService::class.java)
        intent.action = action
        intent.putExtra(LinkService.EXTRA_HOST, model.host.trim())
        intent.putExtra(LinkService.EXTRA_PORT, number)
        intent.putExtra(LinkService.EXTRA_PIN, model.pin.trim())
        intent.putExtra(LinkService.EXTRA_KIND, "text")
        intent.putExtra(LinkService.EXTRA_BODY, body)
        ContextCompat.startForegroundService(activity, intent)
    }

    fun refreshPermissions() {
        val sdk = Build.VERSION.SDK_INT
        val steps = app.bridgelink.android.protocol.SetupSteps.forSdk(sdk)
        val flags = Prefs.open(activity).getString("flags", "") ?: ""
        model.callsOn = Features.enabled(flags, "calls", false)
        model.photosOn = Features.enabled(flags, "photos", false)
        model.screenShareOn = Features.enabled(flags, "mirror", false)
        model.cameraAskOn = Features.enabled(flags, "camera", false)
        model.phoneControlOn = Features.enabled(flags, "control", false)
        model.partialPhotos = sdk >= 34 && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) && !granted(Manifest.permission.READ_MEDIA_IMAGES)
        model.permLines = steps.map { step ->
            val word = when {
                !app.bridgelink.android.protocol.SetupSteps.applies(step, sdk) -> "Not needed on this phone"
                permissionOn(step) -> "On"
                else -> "Off"
            }
            app.bridgelink.android.protocol.SetupSteps.title(step) + ": " + word
        }
    }

    private fun permissionOn(step: String): Boolean {
        return when (step) {
            "pair" -> (Prefs.open(activity).getString("token", "") ?: "").length >= 16
            "notifications" -> Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS)
            "alerts" -> notificationListenerOn()
            "battery" -> batteryIgnored()
            "texts" -> granted(Manifest.permission.READ_SMS) && granted(Manifest.permission.READ_PHONE_STATE)
            "decline" -> Build.VERSION.SDK_INT < 28 || granted(Manifest.permission.ANSWER_PHONE_CALLS)
            "photos" -> if (Build.VERSION.SDK_INT >= 33) granted(Manifest.permission.READ_MEDIA_IMAGES) || granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) else granted(Manifest.permission.READ_EXTERNAL_STORAGE)
            "dnd" -> activity.getSystemService(android.app.NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true
            "bluetooth" -> if (Build.VERSION.SDK_INT >= 31) granted(Manifest.permission.BLUETOOTH_SCAN) else granted(Manifest.permission.ACCESS_FINE_LOCATION)
            "accessibility" -> {
                val flat = Settings.Secure.getString(activity.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
                flat.contains(activity.packageName)
            }
            "fullscreen" -> if (Build.VERSION.SDK_INT >= 34) activity.getSystemService(android.app.NotificationManager::class.java)?.canUseFullScreenIntent() == true else true
            else -> false
        }
    }

    private fun granted(name: String): Boolean {
        return ContextCompat.checkSelfPermission(activity, name) == PackageManager.PERMISSION_GRANTED
    }

    private fun notificationListenerOn(): Boolean {
        val flat = android.provider.Settings.Secure.getString(activity.contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(activity.packageName)
    }

    private fun batteryIgnored(): Boolean {
        val manager = activity.getSystemService(android.os.PowerManager::class.java) ?: return false
        return manager.isIgnoringBatteryOptimizations(activity.packageName)
    }

    fun allowSetup(step: String, launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>) {
        when (step) {
            "pair" -> scan()
            "notifications" -> if (Build.VERSION.SDK_INT >= 33) launcher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            "alerts" -> activity.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
            "battery" -> batterySettings()
            "texts" -> launcher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS, Manifest.permission.READ_PHONE_STATE))
            "decline" -> if (Build.VERSION.SDK_INT >= 28) launcher.launch(arrayOf(Manifest.permission.ANSWER_PHONE_CALLS, Manifest.permission.READ_PHONE_STATE))
            "photos" -> askPhotos(launcher)
            "dnd" -> dndAccess()
            "bluetooth" -> requestLockBits(launcher)
            "accessibility" -> activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            "fullscreen" -> if (Build.VERSION.SDK_INT >= 34) activity.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + activity.packageName)))
        }
        model.setupIndex += 1
    }

    fun skipSetup() {
        model.setupIndex += 1
    }

    fun toggleCalls(launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>) {
        val prefs = Prefs.open(activity)
        val flags = prefs.getString("flags", "") ?: ""
        val on = !Features.enabled(flags, "calls", false)
        prefs.edit().putString("flags", StageRules.setFlag(flags, "calls", on)).apply()
        model.callsOn = on
        if (on) {
            val need = mutableListOf(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= 28) need.add(Manifest.permission.ANSWER_PHONE_CALLS)
            launcher.launch(need.toTypedArray())
        }
        val intent = Intent(activity, LinkService::class.java)
        intent.action = LinkService.ACTION_SEND
        intent.putExtra(LinkService.EXTRA_KIND, "sync-calls")
        ContextCompat.startForegroundService(activity, intent)
        model.status = if (on) "Call alerts are on. A ringing call can show on the Mac." else "Call alerts are off."
        refreshPermissions()
    }

    fun togglePhotos(launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>) {
        val prefs = Prefs.open(activity)
        val flags = prefs.getString("flags", "") ?: ""
        val on = !Features.enabled(flags, "photos", false)
        prefs.edit().putString("flags", StageRules.setFlag(flags, "photos", on)).apply()
        model.photosOn = on
        if (on) askPhotos(launcher)
        model.status = if (on) "Phone photos are on. Open Photos on the Mac." else "Phone photos are off."
        refreshPermissions()
    }

    private fun askPhotos(launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>) {
        if (Build.VERSION.SDK_INT >= 34) {
            launcher.launch(arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED))
        } else if (Build.VERSION.SDK_INT >= 33) {
            launcher.launch(arrayOf(Manifest.permission.READ_MEDIA_IMAGES))
        } else {
            launcher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
        }
    }

    private fun requestLockBits(launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>) {
        if (Build.VERSION.SDK_INT >= 31) launcher.launch(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT))
        else launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.BLUETOOTH))
    }

    fun toggleScreenShare() = toggleAsk(app.bridgelink.android.protocol.ScreenAsk.MIRROR)
    fun toggleCameraAsk() = toggleAsk(app.bridgelink.android.protocol.ScreenAsk.CAMERA)
    fun togglePhoneControl() = toggleAsk(app.bridgelink.android.protocol.ScreenAsk.CONTROL)

    private fun toggleAsk(name: String) {
        val prefs = Prefs.open(activity)
        model.status = app.bridgelink.android.protocol.ScreenAsk.toggle(prefs, name)
        val flags = prefs.getString("flags", "") ?: ""
        model.screenShareOn = Features.enabled(flags, "mirror", false)
        model.cameraAskOn = Features.enabled(flags, "camera", false)
        model.phoneControlOn = Features.enabled(flags, "control", false)
    }

    fun chooseMorePhotos() {
        PhotoShelf.chooseMore(activity)
    }

    fun searchHistory() {
        model.beginLoad("received")
        HistoryDatabase.search(activity, model.historyQuery, 0) { rows ->
            val received = rows.filter { app.bridgelink.android.protocol.ReceivedFiles.fromMac(it.kind, it.direction) }
                .take(5)
                .map {
                    app.bridgelink.android.ui.ReceivedRow(
                        it.id,
                        if (it.title.isNullOrEmpty()) "File" else it.title,
                        it.size,
                        it.at,
                    )
                }
            activity.runOnUiThread {
                // Round feedback2: no progress or "Cancelling" rows, and no repeats, in History and Home Recent.
                model.history = app.bridgelink.android.protocol.ActivityTidy.tidyRows(
                    rows.map { toRow(it) },
                    { it.kind },
                    { it.title },
                )
                if (model.historyQuery.isEmpty() || model.historyQuery == "file") model.received = received
                model.ready("received")
            }
        }
    }

    fun resendHistory(id: Long) {
        // The file check runs on the history IO thread; this block runs on the main thread.
        HistoryLookup.load(activity, id) { row, usable ->
            run {
                if (row == null) {
                    model.status = "That row is gone."
                    return@run
                }
                val intent = Intent(activity, LinkService::class.java)
                intent.action = LinkService.ACTION_SEND
                when (row.kind) {
                    "file" -> {
                        val body = HistoryResend.body(row.kind, row.body, row.title)
                        if (!usable) {
                            model.status = app.bridgelink.android.protocol.HistoryReplay.GONE
                            return@run
                        }
                        intent.putExtra(LinkService.EXTRA_KIND, HistoryResend.kind(row.kind))
                        intent.putExtra(LinkService.EXTRA_BODY, body)
                    }
                    "link" -> {
                        intent.putExtra(LinkService.EXTRA_KIND, HistoryResend.kind(row.kind))
                        intent.putExtra(LinkService.EXTRA_BODY, HistoryResend.body(row.kind, row.body, row.title))
                    }
                    else -> {
                        intent.putExtra(LinkService.EXTRA_KIND, HistoryResend.kind(row.kind))
                        intent.putExtra(LinkService.EXTRA_BODY, HistoryResend.body(row.kind, row.body, row.title))
                    }
                }
                ContextCompat.startForegroundService(activity, intent)
                model.status = "Sending that again."
            }
        }
    }

    fun shareHistory(id: Long) {
        HistoryLookup.load(activity, id) { row, usable ->
            activity.runOnUiThread {
                if (row == null || !usable) {
                    model.status = "Could not share that file. It may have been deleted."
                    return@runOnUiThread
                }
                val body = row.body ?: ""
                if (!app.bridgelink.android.protocol.HistoryOpen.open(activity, body)) {
                    model.status = "Could not share that file. It may have been deleted."
                }
            }
        }
    }

    fun openHistory(id: Long) {
        // The file check runs on the history IO thread; this block runs on the main thread.
        HistoryLookup.load(activity, id) { row, usable ->
            run {
                if (row == null) return@run
                when (app.bridgelink.android.protocol.HistoryQuery.openPlan(row.kind)) {
                    "view" -> {
                        val body = row.body ?: ""
                        if (!usable) {
                            model.status = app.bridgelink.android.protocol.HistoryReplay.GONE
                            return@run
                        }
                        // The intent is built inside HistoryOpen.open's try: FileProvider throws for paths it does not map.
                        if (!app.bridgelink.android.protocol.HistoryOpen.open(activity, body)) {
                            model.status = "Could not open that file. It may have been deleted."
                        }
                    }
                    "browse" -> {
                        val body = row.body ?: ""
                        if (!app.bridgelink.android.protocol.HistoryOpen.webLink(body)) {
                            model.status = "Only web links (http or https) open from history."
                        } else if (!app.bridgelink.android.protocol.HistoryOpen.browse(activity, body)) {
                            model.status = "Could not open that link."
                        }
                    }
                    else -> {
                        val clip = android.content.ClipData.newPlainText("BridgeLink", row.body.ifEmpty { row.title })
                        val board = activity.getSystemService(android.content.ClipboardManager::class.java)
                        board?.setPrimaryClip(clip)
                        model.status = "Copied."
                    }
                }
            }
        }
    }

    fun deleteHistory(id: Long) {
        HistoryDatabase.delete(activity, id) { activity.runOnUiThread { searchHistory() } }
        model.showToast("Deleted from history")
    }

    fun clearHistory() {
        HistoryDatabase.clear(activity) { activity.runOnUiThread { model.history = emptyList() } }
        model.showToast("History cleared")
    }

    fun sendOcr() {
        if (model.ocrText.isEmpty()) return
        val intent = Intent(activity, LinkService::class.java)
        intent.action = LinkService.ACTION_SEND
        intent.putExtra(LinkService.EXTRA_KIND, "clipboard")
        intent.putExtra(LinkService.EXTRA_BODY, model.ocrText)
        ContextCompat.startForegroundService(activity, intent)
        model.ocrText = ""
        model.ocrWarn = false
        model.status = "Sent the words to the Mac clipboard."
    }

    fun cancelOcr() {
        if (model.ocrText.isNotEmpty()) model.showToast("Text from photo cleared")
        model.ocrText = ""
        model.ocrWarn = false
    }

    private fun toRow(row: HistoryEntry): app.bridgelink.android.ui.HistoryRow {
        return app.bridgelink.android.ui.HistoryRow(
            row.id, row.kind ?: "text", row.direction ?: "in", row.title ?: "", row.body ?: "", row.status ?: "", row.size, row.at,
        )
    }
}
