package app.bridgelink.android.protocol;

import java.io.File;
import java.util.function.Predicate;

/** One history row is usable only when that one file can still be opened. */
public final class HistorySource {
    private HistorySource() {}

    /**
     * A content URI is usable when uriReadable says it can be opened.
     * A plain path is usable when fileExists says the file is there and it stays inside the cache.
     * The fileExists check is the caller's "this path is a real file". Cache membership is checked here
     * only when the caller also passes a cache root through {@link #inCache}.
     */
    public static boolean usable(String body, Predicate<String> uriReadable, Predicate<String> fileExists) {
        if (body == null) return false;
        String text = body.trim();
        if (text.isEmpty() || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) return false;
        if (text.startsWith("content://")) {
            return uriReadable != null && uriReadable.test(text);
        }
        if (text.contains("://") || text.startsWith("file:")) return false;
        if (text.contains("..")) return false;
        return fileExists != null && fileExists.test(text);
    }

    /** True when the path is a real file inside the app cache. */
    public static boolean inCache(File cache, String path) {
        if (cache == null || path == null || path.isEmpty()) return false;
        File file = new File(path);
        return file.isFile() && SafePath.inside(cache, file);
    }
}
