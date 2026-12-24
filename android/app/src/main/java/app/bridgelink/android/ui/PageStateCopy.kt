package app.bridgelink.android.ui

/** Empty, loading, and error sentences the pages show. Loading and error reuse PageCopy. */
object PageStateCopy {
    fun sentence(loading: Boolean, failed: Boolean): String =
        app.bridgelink.android.protocol.PageCopy.sentence(loading, failed)

    fun empty(page: String): String = when (page) {
        "messages" -> "No text messages yet."
        "photos" -> "No photos yet."
        "received" -> "No recent activity yet. Send a file or note to see it here."
        "history" -> "No transfers in the last 24 hours. Files and notes you send or receive will appear here."
        "files" -> "No files yet. Tap Send files or Scan above to get started."
        else -> "Nothing here yet."
    }
}
