package dev.buildpali.api.platform;

import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight reflection-based permission helper usable from extensions without a compile-time
 * dependency on core. Tries known core entrypoints, then falls back to ServerCommandSource.hasPermissionLevel
 * (invoked by reflection).
 */
public final class PermissionUtil {
    private PermissionUtil() {}

    // Simple in-memory cache: key = sourceIdentity + '\\0' + node -> expiry timestamp / boolean
    private static final ConcurrentHashMap<String, CacheEntry> CACHE = new ConcurrentHashMap<>();
    private static final long DEFAULT_TTL_MS = Long.getLong("bp.perm.cache.ttl_ms", 2000L);

    public static boolean hasPermission(Object source, String node, int fallbackLevel) {
        if (source == null) return false;
        String key = System.identityHashCode(source) + "\u0000" + node;
        long now = System.currentTimeMillis();
        CacheEntry ce = CACHE.get(key);
        if (ce != null && ce.expiry >= now) return ce.value;

        boolean result = tryCoreThenFallback(source, node, fallbackLevel);
        CACHE.put(key, new CacheEntry(result, now + DEFAULT_TTL_MS));
        return result;
    }

    private static boolean tryCoreThenFallback(Object source, String node, int fallbackLevel) {
        // Try known core class names (fabric + forge). If core provides a static hasPermission, prefer it.
        String[] candidates = new String[] {
            "dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod",
            "dev.buildpali.buildpali_core.platform.forge.v1_21_1.BuildPaliCoreForgeMod",
            "dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreMod"
        };
        for (String clsName : candidates) {
            try {
                Class<?> cls = Class.forName(clsName);
                for (Method m : cls.getMethods()) {
                    if (m.getName().equals("hasPermission") && m.getParameterCount() == 3) {
                        try {
                            Object r = m.invoke(null, source, node, fallbackLevel);
                            if (r instanceof Boolean) return (Boolean) r;
                        } catch (Throwable ignored) {}
                    }
                }
            } catch (Throwable ignored) {}
        }

        // Fallback to calling hasPermissionLevel(int) on the source (ServerCommandSource)
        try {
            Method m = findHasPermissionLevelMethod(source.getClass());
            if (m != null) {
                Object r = m.invoke(source, fallbackLevel);
                if (r instanceof Boolean) return (Boolean) r;
            }
        } catch (Throwable ignored) {}

        // As a last resort, deny
        return false;
    }

    private static Method findHasPermissionLevelMethod(Class<?> cls) {
        while (cls != null) {
            try {
                return cls.getMethod("hasPermissionLevel", int.class);
            } catch (NoSuchMethodException ignored) {}
            cls = cls.getSuperclass();
        }
        return null;
    }

    private static final class CacheEntry { final boolean value; final long expiry; CacheEntry(boolean v, long e) { value = v; expiry = e; } }
}
