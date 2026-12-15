package app.bridgelink.android;

import android.content.Context;
import android.content.UriPermission;
import android.net.Uri;

import androidx.documentfile.provider.DocumentFile;

import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import app.bridgelink.android.protocol.Features;
import app.bridgelink.android.protocol.FolderFiles;
import app.bridgelink.android.protocol.FolderSync;
import app.bridgelink.android.protocol.StageFive;

/** Shared-folder bytes in a folder the user picked. The rules stay in StageFive and FolderSync. */
public final class FolderTree {
    private interface Source {
        void writeTo(OutputStream out) throws Exception;
    }

    private final Context context;
    private final Uri tree;
    private final Map<String, Partial> incoming = new HashMap<>();

    public FolderTree(Context context, Uri tree) {
        this.context = context.getApplicationContext();
        this.tree = tree;
    }

    public Uri tree() {
        return tree;
    }

    public long sizeOf(String path) {
        DocumentFile file = find(Features.safeRelative(path));
        if (file == null || !file.isFile()) return -1;
        return file.length();
    }

    public boolean exists(String path) {
        return sizeOf(path) >= 0;
    }

    /** Copy a finished chunked file into the chosen folder. The caller already checked the sha256. */
    public String storeFile(String path, java.io.File tmp) {
        return storeFile(path, tmp, null, null);
    }

    public String storeFile(String path, java.io.File tmp, String base, FolderSync.Stored[] landed) {
        String safe = Features.safeRelative(path);
        if (safe == null || tmp == null || !tmp.isFile()) return "Refused a shared file.";
        try {
            String sha = fileSha(tmp);
            return land(safe, sha, base, landed, out -> {
                try (InputStream in = new java.io.FileInputStream(tmp)) {
                    byte[] buf = new byte[StageFive.PART];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
            });
        } catch (Exception error) {
            return "Could not store the shared file.";
        } finally {
            tmp.delete();
        }
    }

    public List<StageFive.Entry> scan(Map<String, StageFive.Entry> prior) {
        return scanFull(prior).items;
    }

    /**
     * Sorted and capped. A lost permission or a missing folder is "could not read", never "empty".
     */
    public FolderSync.Scan scanFull(Map<String, StageFive.Entry> prior) {
        ArrayList<StageFive.Entry> items = new ArrayList<>();
        DocumentFile root = granted() ? DocumentFile.fromTreeUri(context, tree) : null;
        if (root == null || !root.exists() || !root.canRead()) return new FolderSync.Scan(items, false, false);
        boolean[] state = new boolean[2];
        walk(root, "", items, prior == null ? java.util.Collections.emptyMap() : prior, state);
        return new FolderSync.Scan(items, !state[0], state[1]);
    }

    public String part(String path, long offset, long size, long mtime, String sha, String data) {
        return part(path, offset, size, mtime, sha, data, null, null);
    }

    public String part(String path, long offset, long size, long mtime, String sha, String data,
                       String base, FolderSync.Stored[] landed) {
        byte[] raw;
        try {
            raw = data == null || data.isEmpty() ? new byte[0] : Base64.getDecoder().decode(data);
        } catch (IllegalArgumentException error) {
            return "Refused a shared file.";
        }
        if (!StageFive.partOk(path, offset, raw.length, size)) return "Refused a shared file.";
        String safe = Features.safeRelative(path);
        if (safe == null || sha == null || sha.isEmpty()) return "Refused a shared file.";
        try {
            Partial slot = incoming.get(safe);
            if (slot == null || offset == 0) {
                close(slot);
                slot = new Partial(size, mtime, sha, safe, MessageDigest.getInstance("SHA-256"));
                incoming.put(safe, slot);
            }
            if (offset != slot.written || size != slot.size || !sha.equalsIgnoreCase(slot.sha)) {
                close(incoming.remove(safe));
                return "Refused a shared file.";
            }
            slot.digest.update(raw);
            slot.pending.write(raw);
            slot.written += raw.length;
            if (slot.written < size) return null;
            slot.pending.close();
            String got = hex(slot.digest.digest());
            incoming.remove(safe);
            if (!got.equalsIgnoreCase(sha)) return "A shared file did not match.";
            Partial done = slot;
            return land(safe, sha, base, landed, done.pending::writeTo);
        } catch (Exception error) {
            close(incoming.remove(safe));
            return "Could not store the shared file.";
        }
    }

    public void dropPartials() {
        for (Partial slot : new ArrayList<>(incoming.values())) close(slot);
        incoming.clear();
    }

    public String send(String path, FolderFiles.ChunkOut out) throws Exception {
        String safe = Features.safeRelative(path);
        DocumentFile file = find(safe);
        if (safe == null || file == null || !file.isFile()) return "That shared file is gone.";
        String sha = sha(file);
        long size = file.length();
        long mtime = file.lastModified();
        if (size == 0) {
            out.chunk(0, 0, mtime, sha, "");
            return null;
        }
        try (InputStream in = context.getContentResolver().openInputStream(file.getUri())) {
            if (in == null) return "Could not read the shared file.";
            byte[] buf = new byte[StageFive.PART];
            long offset = 0;
            int n;
            while (offset < size && (n = in.read(buf)) >= 0) {
                if (n == 0) continue;
                out.chunk(offset, size, mtime, sha, Base64.getEncoder().encodeToString(java.util.Arrays.copyOf(buf, n)));
                offset += n;
            }
        }
        return null;
    }

    public boolean remove(String path, String sha) {
        DocumentFile file = find(Features.safeRelative(path));
        if (file == null || !file.isFile() || sha == null) return false;
        if (!sha.equalsIgnoreCase(sha(file))) return false;
        return file.delete();
    }

    /** Same placement as FolderFiles: overwrite only the agreed version, never an existing conflict copy. */
    private String land(String safe, String sha, String base, FolderSync.Stored[] landed, Source source) throws Exception {
        DocumentFile existing = find(safe);
        boolean exists = existing != null && existing.isFile();
        String local = exists ? sha(existing) : "";
        DocumentFile target;
        boolean own = true;
        switch (FolderSync.place(exists, local, base, sha)) {
            case SAME -> {
                mark(landed, safe, sha);
                return null;
            }
            case WRITE -> target = create(safe);
            case OVERWRITE -> target = existing;
            case MOVE_LOCAL -> {
                String aside = freeCopy(safe);
                if (aside == null || !existing.renameTo(aside.substring(aside.lastIndexOf('/') + 1))) {
                    return "Could not store the shared file.";
                }
                target = create(safe);
            }
            default -> {
                if (copyWith(safe, sha)) return null;
                String name = freeCopy(safe);
                target = name == null ? null : create(name);
                own = false;
            }
        }
        if (target == null) return "Refused a shared file.";
        try (OutputStream out = context.getContentResolver().openOutputStream(target.getUri(), "wt")) {
            if (out == null) return "Could not store the shared file.";
            source.writeTo(out);
        }
        if (own) mark(landed, safe, sha);
        return null;
    }

    private static void mark(FolderSync.Stored[] landed, String safe, String sha) {
        if (landed != null && landed.length > 0) landed[0] = new FolderSync.Stored(safe, sha);
    }

    private boolean copyWith(String safe, String sha) {
        for (String name : FolderSync.conflictNames(safe)) {
            DocumentFile copy = find(name);
            if (copy != null && copy.isFile() && sha.equalsIgnoreCase(sha(copy))) return true;
        }
        return false;
    }

    private String freeCopy(String safe) {
        for (String name : FolderSync.conflictNames(safe)) {
            if (find(name) == null) return name;
        }
        return null;
    }

    private boolean granted() {
        try {
            for (UriPermission grant : context.getContentResolver().getPersistedUriPermissions()) {
                if (tree.equals(grant.getUri()) && grant.isReadPermission()) return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private DocumentFile create(String safe) {
        int slash = safe.lastIndexOf('/');
        String dir = slash < 0 ? "" : safe.substring(0, slash);
        String name = slash < 0 ? safe : safe.substring(slash + 1);
        DocumentFile parent = dir.isEmpty() ? DocumentFile.fromTreeUri(context, tree) : mkdir(dir);
        if (parent == null || name.startsWith(".")) return null;
        return parent.createFile("application/octet-stream", name);
    }

    private DocumentFile mkdir(String dir) {
        DocumentFile current = DocumentFile.fromTreeUri(context, tree);
        if (current == null) return null;
        for (String part : dir.split("/")) {
            if (part.isEmpty() || part.startsWith(".")) return null;
            DocumentFile next = current.findFile(part);
            if (next == null) next = current.createDirectory(part);
            if (next == null || !next.isDirectory()) return null;
            current = next;
        }
        return current;
    }

    private DocumentFile find(String safe) {
        if (safe == null) return null;
        DocumentFile current = DocumentFile.fromTreeUri(context, tree);
        if (current == null) return null;
        for (String part : safe.split("/")) {
            if (part.isEmpty() || part.startsWith(".")) return null;
            current = current.findFile(part);
            if (current == null) return null;
        }
        return current;
    }

    private void walk(DocumentFile dir, String prefix, List<StageFive.Entry> items, Map<String, StageFive.Entry> prior, boolean[] state) {
        DocumentFile[] kids = dir.listFiles();
        Arrays.sort(kids, (a, b) -> String.valueOf(a.getName()).compareTo(String.valueOf(b.getName())));
        for (DocumentFile kid : kids) {
            if (state[1]) return;
            String name = kid.getName();
            if (name == null || name.startsWith(".")) continue;
            String path = prefix.isEmpty() ? name : prefix + "/" + name;
            if (kid.isDirectory()) {
                walk(kid, path, items, prior, state);
            } else if (kid.isFile()) {
                if (!path.equals(Features.safeRelative(path))) continue;
                if (items.size() >= StageFive.FOLDER_CAP) {
                    state[1] = true;
                    return;
                }
                long size = kid.length();
                long mtime = kid.lastModified();
                StageFive.Entry old = prior.get(path);
                String hash = old != null && old.size == size && old.mtime == mtime && old.sha != null && !old.sha.isEmpty()
                        ? old.sha
                        : sha(kid);
                items.add(new StageFive.Entry(path, size, mtime, hash, false));
            }
        }
    }

    private String sha(DocumentFile file) {
        try (InputStream in = context.getContentResolver().openInputStream(file.getUri())) {
            if (in == null) return "";
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[StageFive.PART];
            int n;
            while ((n = in.read(buf)) > 0) digest.update(buf, 0, n);
            return hex(digest.digest());
        } catch (Exception error) {
            return "";
        }
    }

    private static String fileSha(java.io.File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new java.io.FileInputStream(file)) {
            byte[] buf = new byte[StageFive.PART];
            int n;
            while ((n = in.read(buf)) > 0) digest.update(buf, 0, n);
        }
        return hex(digest.digest());
    }

    private static void close(Partial slot) {
        if (slot == null) return;
        try {
            slot.pending.close();
        } catch (Exception ignored) {
        }
    }

    private static String hex(byte[] raw) {
        StringBuilder out = new StringBuilder();
        for (byte value : raw) out.append(String.format(Locale.US, "%02x", value & 0xff));
        return out.toString();
    }

    private static final class Partial {
        final long size;
        final long mtime;
        final String sha;
        final String safe;
        final MessageDigest digest;
        final java.io.ByteArrayOutputStream pending = new java.io.ByteArrayOutputStream();
        long written;

        Partial(long size, long mtime, String sha, String safe, MessageDigest digest) {
            this.size = size;
            this.mtime = mtime;
            this.sha = sha;
            this.safe = safe;
            this.digest = digest;
        }
    }
}
