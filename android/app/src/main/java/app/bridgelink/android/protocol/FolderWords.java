package app.bridgelink.android.protocol;

/** What each side says when the other side's shared folder is off. */
public final class FolderWords {
    public static final String PHONE_OFF =
            "Turn on Shared folder on the phone too. Open Files on the phone and tap Turn shared folder on.";

    /** How often a picked folder is checked for new files while the link is up. */
    public static final long TREE_POLL_MS = 30_000;

    private FolderWords() {}
}
