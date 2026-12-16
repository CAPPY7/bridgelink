package app.bridgelink.android.protocol;

/**
 * One switch for the Shared Folder feature (round feedback2). Off hides it on every screen and stops
 * all folder sync, without deleting any code. Set ON to true to bring it back.
 */
public final class SharedFolderGate {
    private SharedFolderGate() {}

    public static boolean ON = false;
}
