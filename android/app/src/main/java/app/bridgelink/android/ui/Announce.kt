package app.bridgelink.android.ui

/** Sentences TalkBack reads when the link or a transfer changes. */
object Announce {
    fun link(look: LinkLook): String = LinkFace.label(look) + ". " + LinkFace.explain(look, "")

    fun transfer(word: String): String = when (word) {
        "Failed" -> "Transfer failed."
        "Done" -> "Transfer finished."
        "Sending" -> "Transfer sending."
        else -> word
    }
}
