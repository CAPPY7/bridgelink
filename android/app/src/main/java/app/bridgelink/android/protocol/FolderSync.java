package app.bridgelink.android.protocol;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Shared-folder safety rules (1.3.2). Pure Java so the tests and the Mac port (FolderSync.swift) match.
 * The guiding rule: never delete or overwrite a file on the other device unless we are sure the user
 * deleted or changed it. "Base" is the last version both devices agreed on, per file.
 */
public final class FolderSync {
    public static final String BASE_HEAD = "#bridgelink-base";
    public static final String SEEN_HEAD = "#bridgelink-seen";
    public static final String CAP_LINE =
            "Only the first " + StageFive.FOLDER_CAP + " shared files sync. Move some files out of the shared folder.";
    public static final String UNREADABLE_LINE =
            "Could not read the whole shared folder. Nothing was deleted on the other device.";
    public static final String TOO_BIG = "A shared file over 4 GB was skipped.";

    /** Where an arriving file goes. */
    public enum Place { WRITE, SAME, OVERWRITE, MOVE_LOCAL, COPY_INCOMING }

    /** One folder scan. complete=false means some part could not be read: treat missing files as unknown. */
    public static final class Scan {
        public final List<StageFive.Entry> items;
        public final boolean complete;
        public final boolean capped;

        public Scan(List<StageFive.Entry> items, boolean complete, boolean capped) {
            this.items = items == null ? Collections.emptyList() : items;
            this.complete = complete;
            this.capped = capped;
        }
    }

    /** Where an arriving file landed. Only a file stored under its own name updates the base. */
    public static final class Stored {
        public final String path;
        public final String sha;

        public Stored(String path, String sha) {
            this.path = path;
            this.sha = sha;
        }
    }

    private FolderSync() {}

    /**
     * Three-way choice for one entry of the other device's list.
     * TAKE asks for the file; whether it overwrites or becomes a copy is decided again when it arrives.
     */
    public static StageFive.Choice decide(boolean paused, boolean localExists, String localSha, String baseSha,
                                          boolean remoteDeleted, String remoteSha) {
        if (paused) return StageFive.Choice.SKIP;
        if (remoteDeleted) return StageFive.decide(false, localExists, localSha, true, remoteSha);
        if (empty(remoteSha)) return StageFive.Choice.SKIP;
        if (!localExists) return same(baseSha, remoteSha) ? StageFive.Choice.KEEP : StageFive.Choice.TAKE;
        if (empty(localSha)) return StageFive.Choice.SKIP;
        if (same(localSha, remoteSha)) return StageFive.Choice.SKIP;
        if (same(localSha, baseSha)) return StageFive.Choice.TAKE;
        if (same(remoteSha, baseSha)) return StageFive.Choice.KEEP;
        return StageFive.Choice.CONFLICT;
    }

    /** True when this side deleted a file both sides had agreed on, so the other side may delete its unchanged copy. */
    public static boolean deletedHere(boolean localExists, String baseSha, String remoteSha) {
        return !localExists && !empty(baseSha) && same(baseSha, remoteSha);
    }

    /**
     * Where an arriving file goes. Overwrite only when the local file is still the agreed base.
     * On a real conflict both devices keep both versions, and both agree which one keeps the name:
     * the lower sha256 keeps it, the other becomes a numbered conflict copy. No copy ping-pong.
     */
    public static Place place(boolean exists, String localSha, String baseSha, String incomingSha) {
        if (!exists) return Place.WRITE;
        if (same(localSha, incomingSha)) return Place.SAME;
        if (!empty(baseSha) && same(localSha, baseSha)) return Place.OVERWRITE;
        if (empty(localSha) || empty(incomingSha)) return Place.COPY_INCOMING;
        return incomingSha.toLowerCase(Locale.US).compareTo(localSha.toLowerCase(Locale.US)) < 0
                ? Place.MOVE_LOCAL
                : Place.COPY_INCOMING;
    }

    /** Conflict names to try, in order: the 1.3.1 name, then "name (conflict 1).ext" up to 99. */
    public static List<String> conflictNames(String path) {
        ArrayList<String> names = new ArrayList<>();
        String safe = Features.safeRelative(path);
        if (safe == null) return names;
        String legacy = StageFive.conflictName(safe);
        if (legacy != null) names.add(legacy);
        for (int n = 1; n < 100; n++) names.add(conflictPath(safe, n));
        return names;
    }

    /** "notes/a.txt" with n=2 becomes "notes/a (conflict 2).txt". */
    public static String conflictPath(String safe, int n) {
        int slash = safe.lastIndexOf('/');
        String dir = slash < 0 ? "" : safe.substring(0, slash + 1);
        String file = slash < 0 ? safe : safe.substring(slash + 1);
        int dot = file.lastIndexOf('.');
        String stem = dot <= 0 ? file : file.substring(0, dot);
        String ext = dot <= 0 ? "" : file.substring(dot);
        return dir + stem + " (conflict " + n + ")" + ext;
    }

    /**
     * folder_delete messages to send after a scan. None when the scan was not complete, none when the folder
     * suddenly looks empty (storage gone, permission lost), and never for a file that is still there.
     */
    public static List<StageFive.Entry> deletes(List<StageFive.Entry> seen, Scan scan, Predicate<String> stillThere) {
        ArrayList<StageFive.Entry> out = new ArrayList<>();
        if (scan == null || !scan.complete) return out;
        if (scan.items.isEmpty() && hadFiles(seen)) return out;
        for (StageFive.Entry gone : StageFive.removed(seen, scan.items)) {
            if (stillThere != null && stillThere.test(gone.path)) continue;
            out.add(gone);
        }
        return out;
    }

    /** True when deletes were held back because the folder looked empty or unreadable. */
    public static boolean heldBack(List<StageFive.Entry> seen, Scan scan) {
        if (scan == null) return true;
        if (!scan.complete) return hadFiles(seen);
        return scan.items.isEmpty() && hadFiles(seen);
    }

    public static String rootId(String where) {
        if (where == null || where.isEmpty()) return "";
        return Transfers.sha256Hex(where.getBytes(StandardCharsets.UTF_8)).substring(0, 16);
    }

    public static String wrapSeen(String root, String body) {
        return SEEN_HEAD + "\t" + (root == null ? "" : root) + "\n" + (body == null ? "" : body);
    }

    /** The saved list for this folder, or "" when it was saved for another folder (or by 1.3.1, with no header). */
    public static String seenBody(String raw, String root) {
        if (raw == null || raw.isEmpty()) return "";
        int end = raw.indexOf('\n');
        String head = end < 0 ? raw : raw.substring(0, end);
        if (!head.equals(SEEN_HEAD + "\t" + (root == null ? "" : root))) return "";
        return end < 0 ? "" : raw.substring(end + 1);
    }

    public static String encodeBase(String localRoot, String peerRoot, Map<String, String> base) {
        StringBuilder out = new StringBuilder();
        out.append(BASE_HEAD).append('\t').append(clean(localRoot)).append('\t').append(clean(peerRoot));
        if (base != null) {
            ArrayList<String> paths = new ArrayList<>(base.keySet());
            Collections.sort(paths);
            for (String path : paths) {
                String sha = base.get(path);
                if (path == null || empty(sha)) continue;
                out.append('\n').append(StageFive.escapeField(path)).append('\t').append(sha);
            }
        }
        return out.toString();
    }

    /** The agreed versions, or an empty map when they were saved for another folder or another Mac. */
    public static Map<String, String> decodeBase(String raw, String localRoot, String peerRoot) {
        HashMap<String, String> base = new HashMap<>();
        if (raw == null || raw.isEmpty()) return base;
        String[] lines = raw.split("\n", -1);
        if (!lines[0].equals(BASE_HEAD + "\t" + clean(localRoot) + "\t" + clean(peerRoot))) return base;
        for (int i = 1; i < lines.length; i++) {
            String[] parts = lines[i].split("\t", 2);
            if (parts.length < 2 || parts[1].isEmpty()) continue;
            String path = Features.safeRelative(StageFive.unescapeField(parts[0]));
            if (path != null) base.put(path, parts[1]);
        }
        return base;
    }

    private static boolean hadFiles(List<StageFive.Entry> seen) {
        if (seen == null) return false;
        for (StageFive.Entry item : seen) {
            if (item != null && !item.deleted) return true;
        }
        return false;
    }

    private static String clean(String root) {
        if (root == null) return "";
        return root.replace('\t', ' ').replace('\n', ' ');
    }

    private static boolean empty(String text) {
        return text == null || text.isEmpty();
    }

    private static boolean same(String a, String b) {
        return !empty(a) && !empty(b) && a.equalsIgnoreCase(b);
    }
}
