package app.bridgelink.android.protocol;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Shared-folder bytes on disk. Decisions stay in StageFive and FolderSync. */
public final class FolderFiles {
    public interface ChunkOut {
        void chunk(long offset, long size, long mtime, String sha, String data) throws Exception;
    }

    private final File root;
    private final Map<String, Partial> incoming = new HashMap<>();

    public FolderFiles(File root) {
        this.root = root;
        if (!root.isDirectory() && !root.mkdirs()) {
            root.mkdirs();
        }
        dropLeftovers();
    }

    public File root() {
        return root;
    }

    public long sizeOf(String path) {
        File file = resolve(Features.safeRelative(path));
        if (file == null || !file.isFile()) return -1;
        return file.length();
    }

    /** True when the shared file is on disk. A file missing from a scan is only "deleted" when this is false. */
    public boolean exists(String path) {
        return sizeOf(path) >= 0;
    }

    /** Move a finished chunked file into the shared folder. The caller already checked the sha256. */
    public String storeFile(String path, File tmp) {
        return storeFile(path, tmp, null, null);
    }

    /** base: the last version both devices agreed on. Only an unchanged local file is overwritten. */
    public String storeFile(String path, File tmp, String base, FolderSync.Stored[] landed) {
        String safe = Features.safeRelative(path);
        if (safe == null || tmp == null || !tmp.isFile()) return "Refused a shared file.";
        try {
            File dest = resolve(safe);
            if (dest == null) {
                tmp.delete();
                return "Refused a shared file.";
            }
            return land(safe, dest, tmp, sha(tmp), base, 0, landed);
        } catch (Exception error) {
            return "Could not store the shared file.";
        }
    }

    public List<StageFive.Entry> scan() {
        return scan(java.util.Collections.emptyMap());
    }

    public List<StageFive.Entry> scan(Map<String, StageFive.Entry> prior) {
        return scanFull(prior).items;
    }

    /** Sorted by name and capped at FOLDER_CAP, so the same files make the list every time. */
    public FolderSync.Scan scanFull(Map<String, StageFive.Entry> prior) {
        ArrayList<StageFive.Entry> items = new ArrayList<>();
        if (!root.isDirectory()) return new FolderSync.Scan(items, false, false);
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
                discard(slot);
                File dir = new File(root, ".incoming");
                if (!dir.isDirectory() && !dir.mkdirs()) return "Could not store the shared file.";
                File tmp = new File(dir, safe.replace('/', '_') + "-" + Long.toHexString(System.nanoTime()));
                if (tmp.exists() && !tmp.delete()) return "Could not store the shared file.";
                slot = new Partial(tmp, size, mtime, sha, safe, MessageDigest.getInstance("SHA-256"));
                incoming.put(safe, slot);
            }
            if (offset != slot.written || size != slot.size || !sha.equalsIgnoreCase(slot.sha)) {
                discard(slot);
                incoming.remove(safe);
                return "Refused a shared file.";
            }
            if (raw.length > 0) {
                slot.out.write(raw);
                slot.digest.update(raw);
            }
            slot.written += raw.length;
            if (slot.written < size) return null;
            slot.out.close();
            slot.out = null;
            String got = hex(slot.digest.digest());
            incoming.remove(safe);
            if (!got.equalsIgnoreCase(sha)) {
                slot.tmp.delete();
                return "A shared file did not match.";
            }
            File dest = resolve(safe);
            if (dest == null) {
                slot.tmp.delete();
                return "Refused a shared file.";
            }
            return land(safe, dest, slot.tmp, sha, base, mtime, landed);
        } catch (Exception error) {
            discard(incoming.remove(safe));
            return "Could not store the shared file.";
        }
    }

    /** Close and delete every unfinished incoming file. */
    public void dropPartials() {
        for (Partial slot : new ArrayList<>(incoming.values())) discard(slot);
        incoming.clear();
    }

    public String send(String path, ChunkOut out) throws Exception {
        String safe = Features.safeRelative(path);
        File file = resolve(safe);
        if (safe == null || file == null || !file.isFile()) return "That shared file is gone.";
        String sha = sha(file);
        long size = file.length();
        long mtime = file.lastModified();
        if (size == 0) {
            out.chunk(0, 0, mtime, sha, "");
            return null;
        }
        try (InputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[StageFive.PART];
            long offset = 0;
            while (offset < size) {
                int n = in.read(buf);
                if (n < 0) break;
                out.chunk(offset, size, mtime, sha, Base64.getEncoder().encodeToString(java.util.Arrays.copyOf(buf, n)));
                offset += n;
            }
        }
        return null;
    }

    public boolean remove(String path, String sha) {
        File file = resolve(Features.safeRelative(path));
        if (file == null || !file.isFile() || sha == null) return false;
        if (!sha.equalsIgnoreCase(sha(file))) return false;
        return file.delete();
    }

    /** Put a checked file in place. Overwrites only the agreed version; a real conflict keeps both. */
    private String land(String safe, File dest, File tmp, String sha, String base, long mtime,
                        FolderSync.Stored[] landed) throws Exception {
        boolean exists = dest.isFile();
        String local = exists ? sha(dest) : "";
        File target;
        switch (FolderSync.place(exists, local, base, sha)) {
            case SAME -> {
                tmp.delete();
                mark(landed, safe, sha);
                return null;
            }
            case WRITE, OVERWRITE -> target = dest;
            case MOVE_LOCAL -> {
                File aside = freeCopy(safe);
                if (aside == null) {
                    tmp.delete();
                    return "Refused a shared file.";
                }
                if (!dest.renameTo(aside)) {
                    tmp.delete();
                    return "Could not store the shared file.";
                }
                target = dest;
            }
            default -> {
                if (copyWith(safe, sha)) {
                    tmp.delete();
                    return null;
                }
                target = freeCopy(safe);
                if (target == null) {
                    tmp.delete();
                    return "Refused a shared file.";
                }
            }
        }
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            tmp.delete();
            return "Could not store the shared file.";
        }
        if (target.exists() && !target.delete()) {
            tmp.delete();
            return "Could not store the shared file.";
        }
        if (!tmp.renameTo(target)) {
            Files.copy(tmp.toPath(), target.toPath());
            tmp.delete();
        }
        if (mtime > 0) target.setLastModified(mtime);
        if (target.equals(dest)) mark(landed, safe, sha);
        return null;
    }

    private static void mark(FolderSync.Stored[] landed, String safe, String sha) {
        if (landed != null && landed.length > 0) landed[0] = new FolderSync.Stored(safe, sha);
    }

    /** A conflict copy that already holds these bytes, so the same conflict is never saved twice. */
    private boolean copyWith(String safe, String sha) {
        for (String name : FolderSync.conflictNames(safe)) {
            File copy = resolve(name);
            if (copy == null) return false;
            if (!copy.exists()) continue;
            if (copy.isFile() && sha != null && sha.equalsIgnoreCase(sha(copy))) return true;
        }
        return false;
    }

    /** The first conflict name that is free. Never an existing copy. */
    private File freeCopy(String safe) {
        for (String name : FolderSync.conflictNames(safe)) {
            File copy = resolve(name);
            if (copy == null) return null;
            if (!copy.exists()) return copy;
        }
        return null;
    }

    /** "notes/a.txt" with n=2 becomes "notes/a (conflict 2).txt". */
    static String conflictPath(String safe, int n) {
        return FolderSync.conflictPath(safe, n);
    }

    private void walk(File dir, String prefix, List<StageFive.Entry> items, Map<String, StageFive.Entry> prior, boolean[] state) {
        File[] kids = dir.listFiles();
        if (kids == null) {
            state[0] = true;
            return;
        }
        Arrays.sort(kids, Comparator.comparing(File::getName));
        for (File kid : kids) {
            if (state[1]) return;
            String name = kid.getName();
            if (name.startsWith(".")) continue;
            String path = prefix.isEmpty() ? name : prefix + "/" + name;
            if (kid.isDirectory()) {
                walk(kid, path, items, prior, state);
            } else if (kid.isFile()) {
                // A name the other device would change (tab, colon, direction mark) can never sync. Leave it out.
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

    private void dropLeftovers() {
        File[] old = new File(root, ".incoming").listFiles();
        if (old == null) return;
        for (File file : old) {
            if (file.isFile()) file.delete();
        }
    }

    private String sha(File file) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new FileInputStream(file)) {
                byte[] buf = new byte[StageFive.PART];
                int n;
                while ((n = in.read(buf)) > 0) digest.update(buf, 0, n);
            }
            return hex(digest.digest());
        } catch (Exception error) {
            return "";
        }
    }

    private File resolve(String safe) {
        if (safe == null) return null;
        File file = new File(root, safe);
        try {
            if (!SafePath.inside(root, file)) return null;
            File parent = file.getParentFile();
            if (parent != null && !SafePath.inside(root, parent)) return null;
            return file;
        } catch (Exception error) {
            return null;
        }
    }

    private static void discard(Partial slot) {
        if (slot == null) return;
        if (slot.out != null) {
            try {
                slot.out.close();
            } catch (Exception ignored) {
            }
            slot.out = null;
        }
        slot.tmp.delete();
    }

    private static String hex(byte[] raw) {
        StringBuilder out = new StringBuilder();
        for (byte value : raw) out.append(String.format(Locale.US, "%02x", value & 0xff));
        return out.toString();
    }

    private static final class Partial {
        final File tmp;
        final long size;
        final long mtime;
        final String sha;
        final String path;
        final MessageDigest digest;
        FileOutputStream out;
        long written;

        Partial(File tmp, long size, long mtime, String sha, String path, MessageDigest digest) throws Exception {
            this.tmp = tmp;
            this.size = size;
            this.mtime = mtime;
            this.sha = sha;
            this.path = path;
            this.digest = digest;
            this.out = new FileOutputStream(tmp);
        }
    }
}
