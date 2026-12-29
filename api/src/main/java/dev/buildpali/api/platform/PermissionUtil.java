package dev.buildpali.api.platform;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Permission checks for the extension modules, answered by the core (which installs its checker at start) and kept for a
 * moment, since a command tree asks for the same node many times.
 */
public final class PermissionUtil {
    private PermissionUtil() {}

    /** Answers whether a command source has a permission node; {@code fallbackLevel} is the OP level used without an answer. */
    public interface Checker {
        boolean hasPermission(Object source, String node, int fallbackLevel);
    }

    private static volatile Checker checker;

    // key = sourceIdentity + '\0' + node -> expiry timestamp / boolean
    private static final ConcurrentHashMap<String, CacheEntry> CACHE = new ConcurrentHashMap<>();
    private static final long DEFAULT_TTL_MS = Long.getLong("bp.perm.cache.ttl_ms", 2000L);

    /** Called once by the core of the running platform. */
    public static void install(Checker c) {
        checker = c;
        CACHE.clear();
    }

    /** False while no core has installed a checker. */
    public static boolean hasPermission(Object source, String node, int fallbackLevel) {
        Checker c = checker;
        if (source == null || c == null) return false;
        String key = System.identityHashCode(source) + "\u0000" + node;
        long now = System.currentTimeMillis();
        CacheEntry ce = CACHE.get(key);
        if (ce != null && ce.expiry >= now) return ce.value;

        boolean result = c.hasPermission(source, node, fallbackLevel);
        CACHE.put(key, new CacheEntry(result, now + DEFAULT_TTL_MS));
        return result;
    }

    private static final class CacheEntry { final boolean value; final long expiry; CacheEntry(boolean v, long e) { value = v; expiry = e; } }
}
