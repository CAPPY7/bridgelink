package app.bridgelink.android;

import android.content.Context;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

import app.bridgelink.android.protocol.FolderSync;

/**
 * What the shared folder remembers between scans, kept in the app's private files (never in the shared folder):
 * the last list this phone sent (to spot real deletes) and the last version both devices agreed on, per file.
 * Both are tied to this folder (and, for the agreed versions, to the Mac's folder), so picking another folder
 * starts fresh instead of reporting every old file as deleted.
 */
final class FolderMemory {
    private final File seenFile;
    private final File baseFile;
    private Map<String, String> base;
    private String baseLocal;
    private String basePeer;
    private boolean dirty;

    FolderMemory(Context context) {
        this(context.getFilesDir());
    }

    FolderMemory(File dir) {
        seenFile = new File(dir, "folder-seen.txt");
        baseFile = new File(dir, "folder-base.txt");
    }

    synchronized String seen(String root) {
        return FolderSync.seenBody(read(seenFile), root);
    }

    synchronized void saveSeen(String root, String body) {
        write(seenFile, FolderSync.wrapSeen(root, body));
    }

    synchronized String baseOf(String local, String peer, String path) {
        return load(local, peer).get(path);
    }

    synchronized void agree(String local, String peer, String path, String sha) {
        if (path == null || sha == null || sha.isEmpty()) return;
        String old = load(local, peer).put(path, sha);
        if (!sha.equals(old)) dirty = true;
    }

    synchronized void forget(String local, String peer, String path) {
        if (load(local, peer).remove(path) != null) dirty = true;
    }

    synchronized Map<String, String> snapshot(String local, String peer) {
        return new HashMap<>(load(local, peer));
    }

    synchronized void save() {
        if (!dirty || base == null) return;
        write(baseFile, FolderSync.encodeBase(baseLocal, basePeer, base));
        dirty = false;
    }

    /** Forget everything, for example when the phone switches to another folder. */
    synchronized void reset() {
        seenFile.delete();
        baseFile.delete();
        base = null;
        baseLocal = null;
        basePeer = null;
        dirty = false;
    }

    private Map<String, String> load(String local, String peer) {
        String l = local == null ? "" : local;
        String p = peer == null ? "" : peer;
        if (base != null && l.equals(baseLocal) && p.equals(basePeer)) return base;
        save();
        base = FolderSync.decodeBase(read(baseFile), l, p);
        baseLocal = l;
        basePeer = p;
        dirty = false;
        return base;
    }

    private static String read(File file) {
        try {
            if (!file.isFile()) return "";
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (Exception error) {
            return "";
        }
    }

    private static void write(File file, String text) {
        try {
            File tmp = new File(file.getPath() + ".tmp");
            Files.write(tmp.toPath(), text.getBytes(StandardCharsets.UTF_8));
            if (!tmp.renameTo(file)) {
                Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
                tmp.delete();
            }
        } catch (Exception ignored) {
        }
    }
}
