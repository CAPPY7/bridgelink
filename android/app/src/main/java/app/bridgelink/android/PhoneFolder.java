package app.bridgelink.android;

import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Build;
import android.os.FileObserver;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.JsonObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.bridgelink.android.protocol.Envelope;
import app.bridgelink.android.protocol.Features;
import app.bridgelink.android.protocol.FolderFiles;
import app.bridgelink.android.protocol.FolderSync;
import app.bridgelink.android.protocol.StageFive;
import app.bridgelink.android.protocol.Transfers;

/** Shared folder and big-file send and receive. PhoneFive keeps the public names. */
public final class PhoneFolder {
    public interface Host {
        boolean flag(String name);
        void setFlag(String name, boolean on);
    }

    private final Context context;
    private final PhoneFive.Out out;
    private final Host host;
    private volatile FolderFiles folder;
    private volatile FolderTree tree;
    private volatile boolean paused;
    private volatile boolean linked;
    private final FolderMemory memory;
    /** The Mac's folder id from its last list. A new Mac folder starts fresh agreed versions. */
    private volatile String peerRoot = "";
    private boolean capTold;
    private boolean unreadTold;
    private final Map<String, FolderIn> folderIn = new HashMap<>();
    private final List<FileObserver> folderWatches = new ArrayList<>();
    private ContentObserver treeWatch;
    private long watchDue;
    private final Handler watchHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService folderSend = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "bridgelink-folder-send");
        thread.setDaemon(true);
        return thread;
    });
    /** Scans, hashing, and small shared files. Never the main thread or the link reader (SF7). */
    private final ExecutorService folderWork = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "bridgelink-folder-work");
        thread.setDaemon(true);
        return thread;
    });
    private final Runnable watchTick = this::onWatchTick;

    /** Index after a file change, and the poll that also catches a file that keeps changing. Must stay under the 35 s test. */
    static final long INDEX_PUSH_MS = 10_000L;

    private void onWatchTick() {
        if (!StageFive.folderWatchDue(linked, host.flag("folder"), paused, watchDue, System.currentTimeMillis())) return;
        watchDue = 0;
        pushIndex();
    }

    public PhoneFolder(Context context, PhoneFive.Out out, Host host) {
        this.context = context;
        this.out = out;
        this.host = host;
        memory = new FolderMemory(context);
        folder = new FolderFiles(FolderPlace.defaultDir(context));
        Uri granted = FolderPlace.grantedTree(context);
        tree = granted == null ? null : new FolderTree(context, granted);
        paused = Prefs.open(context).getBoolean("folderPaused", false);
    }

    public void onLinked() {
        linked = true;
        armWatch();
    }

    void onUnlinked() {
        linked = false;
        watchDue = 0;
        watchHandler.removeCallbacks(watchTick);
        stopWatch();
        for (String id : new ArrayList<>(folderIn.keySet())) dropFolderFile(id);
        folderWork.execute(this::dropPartials);
    }

    /** The Mac may only turn the shared folder off. */
    void setSwitchFromMac(boolean on) {
        if (!app.bridgelink.android.protocol.RemoteSwitch.allowOn(on)) {
            out.status(app.bridgelink.android.protocol.RemoteSwitch.ONLY_HERE);
            return;
        }
        setSwitch(false);
    }

    /** The phone asked to turn the shared folder on or off. */
    void setSwitch(boolean on) {
        host.setFlag("folder", on);
        if (on && !paused) armWatch();
        else disarmWatch();
    }

    /** The phone asked to sync now. */
    void syncNow() {
        host.setFlag("folder", true);
        paused = false;
        Prefs.open(context).edit().putBoolean("folderPaused", false).apply();
        armWatch();
        pushIndex();
    }

    boolean paused() {
        return paused;
    }

    void onIndex(String body) {
        onIndex(body, "");
    }

    void onIndex(String body, String macRoot) {
        if (!host.flag("folder")) {
            // Tell the Mac why nothing happens, instead of dropping its list without a word.
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("code", "feature_off");
                payload.addProperty("body", app.bridgelink.android.protocol.FolderWords.PHONE_OFF);
                out.frame("error", payload);
            } catch (Exception ignored) {
            }
            return;
        }
        if (paused) return;
        String peer = macRoot == null ? "" : macRoot;
        folderWork.execute(() -> onIndexNow(body, peer));
    }

    /** Three-way: the last agreed version decides who changed a file. A failed or capped scan never deletes. */
    void onIndexNow(String body, String peer) {
        if (paused || !host.flag("folder")) return;
        peerRoot = peer;
        String mine = rootId();
        FolderSync.Scan scan = scanFolder();
        Map<String, StageFive.Entry> local = new HashMap<>();
        for (StageFive.Entry item : scan.items) local.put(item.path, item);
        boolean full = scan.complete && !scan.capped && !scan.items.isEmpty();
        java.util.Set<String> listed = new java.util.HashSet<>();
        List<StageFive.Entry> remotes = StageFive.decodeIndex(body);
        boolean tooBig = false;
        for (StageFive.Entry remote : remotes) {
            listed.add(remote.path);
            if (!remote.deleted && remote.size > Transfers.MAX_BYTES) {
                tooBig = true;
                continue;
            }
            StageFive.Entry have = local.get(remote.path);
            boolean exists = have != null || (!full && existsShared(remote.path));
            String base = memory.baseOf(mine, peer, remote.path);
            StageFive.Choice choice = FolderSync.decide(false, exists, have == null ? "" : have.sha, base, remote.deleted, remote.sha);
            if (remote.deleted) {
                if (choice == StageFive.Choice.DELETE && removeFolder(remote.path, remote.sha)) {
                    memory.forget(mine, peer, remote.path);
                    out.status("Removed a shared file");
                } else if (!exists) {
                    memory.forget(mine, peer, remote.path);
                }
                continue;
            }
            if (have != null && remote.sha != null && remote.sha.equalsIgnoreCase(have.sha)) {
                memory.agree(mine, peer, remote.path, have.sha);
                continue;
            }
            if (choice == StageFive.Choice.TAKE || choice == StageFive.Choice.CONFLICT) {
                frame("folder_want", "path", remote.path, null, null);
            } else if (full && FolderSync.deletedHere(exists, base, remote.sha) && !existsShared(remote.path)) {
                // You deleted it here after both sides agreed. Ask again; the Mac deletes only an unchanged copy.
                frame("folder_delete", "path", remote.path, "sha", remote.sha);
            }
        }
        if (full && remotes.size() < StageFive.FOLDER_CAP) {
            for (String path : memory.snapshot(mine, peer).keySet()) {
                if (!listed.contains(path) && !local.containsKey(path)) memory.forget(mine, peer, path);
            }
        }
        memory.save();
        if (tooBig) out.status(FolderSync.TOO_BIG);
    }

    void onPart(Envelope message) {
        if (paused || !host.flag("folder")) return;
        String path = message.text("path");
        long offset = parseLong(message.text("offset"));
        long size = parseLong(message.text("size"));
        long mtime = parseLong(message.text("mtime"));
        String sha = message.text("sha");
        String data = message.text("data");
        folderWork.execute(() -> onPartNow(path, offset, size, mtime, sha, data));
    }

    private void onPartNow(String path, long offset, long size, long mtime, String sha, String data) {
        if (paused || !host.flag("folder")) return;
        String mine = rootId();
        String peer = peerRoot;
        String safe = Features.safeRelative(path);
        String base = safe == null ? null : memory.baseOf(mine, peer, safe);
        FolderSync.Stored[] landed = new FolderSync.Stored[1];
        String status = putFolder(path, offset, size, mtime, sha, data, base, landed);
        if (landed[0] != null) {
            memory.agree(mine, peer, landed[0].path, landed[0].sha);
            memory.save();
        }
        if (status != null) out.status(status);
        else if (offset + decodeLen(data) >= size) {
            out.status("Shared folder updated");
        }
    }

    void onDelete(String path, String sha) {
        if (paused || !host.flag("folder")) return;
        folderWork.execute(() -> {
            if (paused || !host.flag("folder")) return;
            if (removeFolder(path, sha)) {
                String safe = Features.safeRelative(path);
                if (safe != null) {
                    memory.forget(rootId(), peerRoot, safe);
                    memory.save();
                }
                out.status("Removed a shared file");
            }
        });
    }

    public void pushIndex() {
        pushIndex(false);
    }

    /** quiet: the timer check does not post "Shared folder checked" every 10 seconds. Runs on the folder thread. */
    void pushIndex(boolean quiet) {
        if (!host.flag("folder")) return;
        if (paused) {
            out.status("Shared folder is paused");
            return;
        }
        folderWork.execute(() -> pushIndexNow(quiet));
    }

    void pushIndexNow(boolean quiet) {
        if (!host.flag("folder") || paused) return;
        try {
            String mine = rootId();
            FolderSync.Scan scan = scanFolder();
            List<StageFive.Entry> seen = StageFive.decodeIndex(memory.seen(mine));
            for (StageFive.Entry gone : FolderSync.deletes(seen, scan, this::existsShared)) {
                frame("folder_delete", "path", gone.path, "sha", gone.sha);
            }
            boolean held = FolderSync.heldBack(seen, scan);
            if (scan.complete && !held) memory.saveSeen(mine, StageFive.encodeIndex(scan.items));
            JsonObject index = new JsonObject();
            index.addProperty("body", StageFive.encodeIndex(scan.items));
            index.addProperty("paused", "0");
            index.addProperty("root", mine);
            out.frame("folder_index", index);
            if (scan.capped) {
                if (!quiet || !capTold) out.status(FolderSync.CAP_LINE);
                capTold = true;
            } else {
                capTold = false;
            }
            if (held) {
                if (!quiet || !unreadTold) out.status(FolderSync.UNREADABLE_LINE);
                unreadTold = true;
            } else {
                unreadTold = false;
                if (!quiet && !scan.capped) out.status("Shared folder checked");
            }
        } catch (Exception error) {
            out.status("Could not sync the shared folder.");
        }
    }

    /** Wait for queued folder work. Tests use this; it is never called on the main thread by the app. */
    void drainWork() throws Exception {
        folderWork.submit(() -> { }).get(30, java.util.concurrent.TimeUnit.SECONDS);
    }

    private void frame(String type, String k1, String v1, String k2, String v2) {
        try {
            JsonObject payload = new JsonObject();
            payload.addProperty(k1, v1);
            if (k2 != null) payload.addProperty(k2, v2);
            out.frame(type, payload);
        } catch (Exception error) {
            out.status("Could not reach the Mac for the shared folder.");
        }
    }

    String rootId() {
        FolderTree picked = tree;
        return picked != null ? FolderSync.rootId(picked.tree().toString()) : FolderSync.rootId(folder.root().getAbsolutePath());
    }

    private boolean existsShared(String path) {
        FolderTree picked = tree;
        return picked != null ? picked.exists(path) : folder.exists(path);
    }

    private void dropPartials() {
        FolderTree picked = tree;
        if (picked != null) picked.dropPartials();
        folder.dropPartials();
    }

    void sendShared(String path) throws Exception {
        if (paused || !host.flag("folder")) return;
        long size = tree != null ? tree.sizeOf(path) : folder.sizeOf(path);
        if (size > StageFive.FOLDER_FILE_CAP && !StageFive.folderUsesChunks(size)) {
            // Over 4 GB: the Mac would refuse it after the whole file was read and sent.
            out.status(FolderSync.TOO_BIG);
            return;
        }
        if (StageFive.folderUsesChunks(size)) {
            folderSend.execute(() -> {
                try {
                    sendFolderChunks(path, size);
                } catch (Exception error) {
                    out.status("Could not send the shared file.");
                }
            });
            return;
        }
        String problem = sendFolder(path, (offset, fileSize, mtime, sha, data) -> {
            JsonObject payload = new JsonObject();
            payload.addProperty("path", Features.safeRelative(path));
            payload.addProperty("offset", Long.toString(offset));
            payload.addProperty("size", Long.toString(fileSize));
            payload.addProperty("mtime", Long.toString(mtime));
            payload.addProperty("sha", sha);
            payload.addProperty("data", data);
            out.frame("folder_part", payload);
        });
        if (problem != null) out.status(problem);
    }

    private void sendFolderChunks(String path, long size) throws Exception {
        String safe = Features.safeRelative(path);
        if (safe == null) {
            out.status("Refused a shared file.");
            return;
        }
        String name = safe.contains("/") ? safe.substring(safe.lastIndexOf('/') + 1) : safe;
        String id = Transfers.sha256Hex((safe + "\n" + size).getBytes(StandardCharsets.UTF_8));
        if (id.length() > 32) id = id.substring(0, 32);
        JsonObject begin = new JsonObject();
        begin.addProperty("id", id);
        begin.addProperty("name", name);
        begin.addProperty("path", safe);
        begin.addProperty("dest", "folder");
        begin.addProperty("size", Long.toString(size));
        begin.addProperty("from", "0");
        out.dropAck(id);
        out.frame("file_begin", begin);
        long skip = waitHave(id);
        if (skip < 0 || skip > size) skip = 0;
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = openShared(safe)) {
            if (in == null) {
                cancelSend(id);
                out.status("That shared file is gone.");
                return;
            }
            byte[] buf = new byte[Transfers.CHUNK];
            long offset = 0;
            while (offset < skip) {
                if (!out.linkedNow()) {
                    cancelSend(id);
                    return;
                }
                int want = (int) Math.min(buf.length, skip - offset);
                int count = in.read(buf, 0, want);
                if (count < 0) {
                    cancelSend(id);
                    out.status("The file changed while it was sending.");
                    return;
                }
                if (count == 0) continue;
                digest.update(buf, 0, count);
                offset += count;
            }
            int count;
            while ((count = in.read(buf)) >= 0) {
                if (!out.linkedNow()) {
                    cancelSend(id);
                    return;
                }
                if (count == 0) continue;
                waitWindow(id, offset);
                if (!out.linkedNow()) {
                    cancelSend(id);
                    return;
                }
                digest.update(buf, 0, count);
                JsonObject chunk = new JsonObject();
                chunk.addProperty("id", id);
                chunk.addProperty("offset", Long.toString(offset));
                chunk.addProperty("data", java.util.Base64.getEncoder().encodeToString(java.util.Arrays.copyOf(buf, count)));
                out.frame("file_chunk", chunk);
                offset += count;
            }
            if (offset != size) {
                cancelSend(id);
                out.status("The file changed while it was sending.");
                return;
            }
        }
        JsonObject end = new JsonObject();
        end.addProperty("id", id);
        end.addProperty("sha256", hex(digest.digest()));
        out.frame("file_end", end);
        out.dropAck(id);
        out.status("Sent " + name);
    }

    private long waitHave(String id) {
        long end = System.currentTimeMillis() + 800;
        while (System.currentTimeMillis() < end) {
            if (!out.linkedNow()) return 0;
            long value = out.have(id);
            if (value >= 0) return value;
            try {
                Thread.sleep(40);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                return 0;
            }
        }
        long value = out.have(id);
        return value < 0 ? 0 : value;
    }

    /** Keep at most 6 chunks ahead of the Mac, the same limit as a normal file send. */
    private void waitWindow(String id, long sent) {
        long cap = 6L * Transfers.CHUNK;
        long end = System.currentTimeMillis() + 30_000L;
        while (out.linkedNow() && System.currentTimeMillis() < end) {
            long ack = out.have(id);
            if (app.bridgelink.android.protocol.WindowWait.ready(sent, ack, cap)) return;
            try {
                Thread.sleep(40);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void cancelSend(String id) {
        try {
            JsonObject cancel = new JsonObject();
            cancel.addProperty("id", id);
            out.frame("file_cancel", cancel);
            out.dropAck(id);
        } catch (Exception ignored) {
        }
    }

    private InputStream openShared(String safe) throws Exception {
        if (tree != null) {
            androidx.documentfile.provider.DocumentFile file = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, tree.tree());
            if (file == null) return null;
            for (String part : safe.split("/")) {
                file = file.findFile(part);
                if (file == null) return null;
            }
            return context.getContentResolver().openInputStream(file.getUri());
        }
        File file = new File(folder.root(), safe);
        if (!file.isFile()) return null;
        return new FileInputStream(file);
    }

    public boolean takeFolderFile(String id, String path, long size) {
        if (!StageFive.folderAccept(linked, host.flag("folder"), paused)) return false;
        if (id == null || id.isEmpty() || !StageFive.folderUsesChunks(size)) return false;
        Transfers.Incoming incoming = Transfers.Incoming.begin(id, path, size);
        if (incoming == null) return false;
        try {
            File dir = new File(context.getCacheDir(), "folder-in");
            if (!dir.isDirectory() && !dir.mkdirs()) return false;
            File tmp = new File(dir, id);
            if (tmp.exists() && !tmp.delete()) return false;
            folderIn.put(id, new FolderIn(incoming, path, tmp, new FileOutputStream(tmp)));
            return true;
        } catch (Exception error) {
            return false;
        }
    }

    public boolean hasFolderFile(String id) {
        return id != null && folderIn.containsKey(id);
    }

    public String chunkFolderFile(String id, long offset, String data) {
        FolderIn slot = folderIn.get(id);
        if (slot == null) return null;
        byte[] raw = slot.incoming.accept(offset, data);
        if (raw == null) {
            dropFolderFile(id);
            return "A file chunk was rejected.";
        }
        try {
            slot.out.write(raw);
            return null;
        } catch (Exception error) {
            dropFolderFile(id);
            return "Could not store the shared file.";
        }
    }

    public String finishFolderFile(String id, String sha) {
        FolderIn slot = folderIn.remove(id);
        if (slot == null) return null;
        try {
            slot.out.close();
        } catch (Exception ignored) {
        }
        if (!slot.incoming.matches(sha)) {
            slot.tmp.delete();
            return "A shared file did not match.";
        }
        String mine = rootId();
        String peer = peerRoot;
        String safe = Features.safeRelative(slot.path);
        String base = safe == null ? null : memory.baseOf(mine, peer, safe);
        FolderSync.Stored[] landed = new FolderSync.Stored[1];
        String problem = tree != null
                ? tree.storeFile(slot.path, slot.tmp, base, landed)
                : folder.storeFile(slot.path, slot.tmp, base, landed);
        if (landed[0] != null) {
            memory.agree(mine, peer, landed[0].path, landed[0].sha);
            memory.save();
        }
        if (problem != null) return problem;
        return "Shared folder updated";
    }

    public void dropFolderFile(String id) {
        FolderIn slot = folderIn.remove(id);
        if (slot == null) return;
        try {
            slot.out.close();
        } catch (Exception ignored) {
        }
        slot.tmp.delete();
    }

    private static String hex(byte[] raw) {
        StringBuilder out = new StringBuilder(raw.length * 2);
        for (byte value : raw) out.append(String.format(java.util.Locale.US, "%02x", value & 0xff));
        return out.toString();
    }

    private static final class FolderIn {
        final Transfers.Incoming incoming;
        final String path;
        final File tmp;
        final OutputStream out;

        FolderIn(Transfers.Incoming incoming, String path, File tmp, OutputStream out) {
            this.incoming = incoming;
            this.path = path;
            this.tmp = tmp;
            this.out = out;
        }
    }

    public void setPaused(boolean on, boolean fromPeer) {
        paused = on;
        Prefs.open(context).edit().putBoolean("folderPaused", on).apply();
        out.status(on ? "Shared folder is paused" : "Shared folder sync is on");
        if (!fromPeer) {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("on", on ? "1" : "0");
                out.frame("folder_pause", payload);
            } catch (Exception ignored) {
            }
        }
        if (!on) {
            armWatch();
            pushIndex();
        } else {
            disarmWatch();
        }
    }

    public void reloadFolder() {
        disarmWatch();
        // A new folder starts fresh: the old list must never turn into deletes on the Mac (SF1).
        folderWork.execute(() -> {
            dropPartials();
            memory.reset();
        });
        folder = new FolderFiles(FolderPlace.defaultDir(context));
        android.net.Uri granted = FolderPlace.grantedTree(context);
        tree = granted == null ? null : new FolderTree(context, granted);
        if (linked) armWatch();
    }

    private FolderSync.Scan scanFolder() {
        FolderTree picked = tree;
        return picked != null ? picked.scanFull(remembered()) : folder.scanFull(remembered());
    }

    private String putFolder(String path, long offset, long size, long mtime, String sha, String data,
                             String base, FolderSync.Stored[] landed) {
        FolderTree picked = tree;
        return picked != null
                ? picked.part(path, offset, size, mtime, sha, data, base, landed)
                : folder.part(path, offset, size, mtime, sha, data, base, landed);
    }

    private String sendFolder(String path, app.bridgelink.android.protocol.FolderFiles.ChunkOut out) throws Exception {
        return tree != null ? tree.send(path, out) : folder.send(path, out);
    }

    private boolean removeFolder(String path, String sha) {
        return tree != null ? tree.remove(path, sha) : folder.remove(path, sha);
    }

    void armWatch() {
        stopWatch();
        if (!linked || paused || !host.flag("folder")) return;
        if (tree != null) {
            treeWatch = new ContentObserver(watchHandler) {
                @Override
                public void onChange(boolean selfChange) {
                    bumpWatch(null);
                }
            };
            context.getContentResolver().registerContentObserver(tree.tree(), true, treeWatch);
            // A file manager writing into a picked folder often sends no change signal, so check on a timer too.
            watchHandler.removeCallbacks(treePoll);
            watchHandler.postDelayed(treePoll, INDEX_PUSH_MS);
            return;
        }
        File root = folder.root();
        if (root == null || (!root.isDirectory() && !root.mkdirs())) return;
        int mask = FileObserver.CLOSE_WRITE | FileObserver.DELETE | FileObserver.CREATE
                | FileObserver.MOVED_FROM | FileObserver.MOVED_TO | FileObserver.MODIFY;
        watchFolder(root, mask);
        watchHandler.removeCallbacks(treePoll);
        watchHandler.postDelayed(treePoll, INDEX_PUSH_MS);
    }

    private final Runnable treePoll = new Runnable() {
        @Override
        public void run() {
            if (!linked || paused || !host.flag("folder")) return;
            folderWork.execute(() -> pushIndexNow(true));
            watchHandler.postDelayed(this, INDEX_PUSH_MS);
        }
    };

    void disarmWatch() {
        watchDue = 0;
        watchHandler.removeCallbacks(watchTick);
        stopWatch();
    }

    private void stopWatch() {
        watchHandler.removeCallbacks(treePoll);
        if (!folderWatches.isEmpty()) {
            for (FileObserver observer : folderWatches) observer.stopWatching();
            folderWatches.clear();
        }
        if (treeWatch != null) {
            context.getContentResolver().unregisterContentObserver(treeWatch);
            treeWatch = null;
        }
    }

    private void bumpWatch(String path) {
        if (path != null && (path.startsWith(".") || path.contains("/."))) return;
        watchHandler.post(() -> {
            if (!linked || paused || !host.flag("folder")) return;
            watchDue = System.currentTimeMillis() + INDEX_PUSH_MS;
            watchHandler.removeCallbacks(watchTick);
            watchHandler.postDelayed(watchTick, INDEX_PUSH_MS);
        });
    }

    private void watchFolder(File dir, int mask) {
        if (dir == null || !dir.isDirectory() || dir.getName().startsWith(".")) return;
        if (folderWatches.size() >= 200) return;
        FileObserver observer = Build.VERSION.SDK_INT >= 29 ? watchTree(dir, mask) : watchPath(dir.getAbsolutePath(), mask);
        observer.startWatching();
        folderWatches.add(observer);
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory()) watchFolder(child, mask);
        }
    }

    @androidx.annotation.RequiresApi(29)
    private FileObserver watchTree(File root, int mask) {
        return new FileObserver(root, mask) {
            @Override
            public void onEvent(int event, String path) {
                if (path != null && (event & FileObserver.CREATE) != 0) {
                    File created = new File(root, path);
                    if (created.isDirectory()) watchHandler.post(() -> watchFolder(created, mask));
                }
                bumpWatch(path);
            }
        };
    }

    @SuppressWarnings("deprecation")
    private FileObserver watchPath(String directory, int mask) {
        return new FileObserver(directory, mask) {
            @Override
            public void onEvent(int event, String relative) {
                if (relative != null && (event & FileObserver.CREATE) != 0) {
                    File created = new File(directory, relative);
                    if (created.isDirectory()) watchHandler.post(() -> watchFolder(created, mask));
                }
                bumpWatch(relative);
            }
        };
    }

    private Map<String, StageFive.Entry> remembered() {
        Map<String, StageFive.Entry> prior = new HashMap<>();
        try {
            for (StageFive.Entry old : StageFive.decodeIndex(memory.seen(rootId()))) {
                if (!old.deleted) prior.put(old.path, old);
            }
        } catch (Exception ignored) {
        }
        return prior;
    }

    private static long parseLong(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (Exception error) {
            return -1;
        }
    }

    private static int decodeLen(String data) {
        if (data == null || data.isEmpty()) return 0;
        try {
            return java.util.Base64.getDecoder().decode(data).length;
        } catch (IllegalArgumentException error) {
            return 0;
        }
    }

}
