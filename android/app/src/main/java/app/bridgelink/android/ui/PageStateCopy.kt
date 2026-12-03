package app.bridgelink.android.ui

/** Empty, loading, and error sentences the pages show. Loading and error reuse PageCopy. */
object PageStateCopy {
    fun sentence(loading: Boolean, failed: Boolean): String =
        app.bridgelink.android.protocol.PageCopy.sentence(loading, failed)

    fun empty(page: String): String = when (page) {
        "messages" -> "No texts yet."
        "photos" -> "No photos yet."
        "received" -> "No files from the Mac yet."
        "history" -> "Nothing in the last 24 hours."
        "files" -> "Files you send and receive will show here."
        else -> "Nothing here yet."
    }
}
