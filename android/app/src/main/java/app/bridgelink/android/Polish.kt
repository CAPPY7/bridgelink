package app.bridgelink.android

/** First-run and reset. The link itself stays in LinkService. */
class Polish(private val activity: MainActivity) {
    fun load() {
        val prefs = Prefs.open(activity)
        activity.model.setupDone = prefs.contains("setup_done") && prefs.getBoolean("setup_done", false)
    }

    fun finishSetup() {
        Prefs.open(activity).edit().putBoolean("setup_done", true).apply()
        activity.model.setupDone = true
        activity.model.status = "Setup finished. Scan the Mac QR to pair."
    }

    fun showSetup() {
        activity.model.setupDone = false
        activity.model.showToast("Setup will show again")
        activity.model.page = app.bridgelink.android.ui.Page.Home
    }

    fun reset() {
        activity.work.forget()
        Prefs.open(activity).edit().clear().apply()
        activity.model.setupDone = false
        activity.model.page = app.bridgelink.android.ui.Page.Home
        activity.model.status = "BridgeLink was reset. Pair again."
    }
}
