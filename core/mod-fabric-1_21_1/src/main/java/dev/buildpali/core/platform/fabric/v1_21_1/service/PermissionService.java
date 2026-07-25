package dev.buildpali.core.platform.fabric.v1_21_1.service;
import java.lang.reflect.Method;
import java.util.UUID;


import net.minecraft.server.command.ServerCommandSource;
import java.util.concurrent.ConcurrentHashMap;

public final class PermissionService {

    private static final class PermCacheEntry {
        final boolean allowed;
        final long expiresAt;

        PermCacheEntry(boolean allowed, long expiresAt) {
            this.allowed = allowed;
            this.expiresAt = expiresAt;
        }
    }

    // Simple TTL cache: key = node + '|' + uuid(or 'console') -> PermCacheEntry
    private static final ConcurrentHashMap<String, PermCacheEntry> PERM_CACHE = new ConcurrentHashMap<>();

    private PermissionService() {}

    public static boolean hasPermission(ServerCommandSource source, String node, int fallbackLevel) {
        if (source == null) return false;
        // If no node specified, fallback to level
        if (node == null || node.isBlank()) {
            try { return source.hasPermissionLevel(fallbackLevel); } catch (Throwable t) { return false; }
        }

        // Build cache key
        String actor = "console";
        try {
            var player = source.getPlayer();
            if (player != null) actor = player.getUuidAsString();
        } catch (Throwable ignored) {}
        String key = node + "|" + actor;

        // TTL from system property (ms) or default 2000ms
        long ttlMs = 2000L;
        try { ttlMs = Long.parseLong(System.getProperty("bp.perm.cache.ttl_ms", "2000")); } catch (Throwable ignored) {}

        // Check cache
        PermCacheEntry e = PERM_CACHE.get(key);
        long now = System.currentTimeMillis();
        if (e != null && e.expiresAt > now) return e.allowed;

        boolean result = false;

        // 1) Try Fabric Permissions API (me.lucko.fabric.api.permissions.v0.Permissions.hasPermission)
        try {
            Class<?> permCls = Class.forName("me.lucko.fabric.api.permissions.v0.Permissions");
            Method m = permCls.getMethod("hasPermission", ServerCommandSource.class, String.class);
            Object r = m.invoke(null, source, node);
            if (r instanceof Boolean) result = (Boolean) r;
        } catch (Throwable ignored) {}

        // 2) Try LuckPerms API (net.luckperms.api.LuckPermsProvider.get()) if not yet determined
        if (!result) {
            try {
                Class<?> lpProv = Class.forName("net.luckperms.api.LuckPermsProvider");
                Method getLp = lpProv.getMethod("get");
                Object lp = getLp.invoke(null);
                if (lp != null) {
                    Method getUserManager = lp.getClass().getMethod("getUserManager");
                    Object userManager = getUserManager.invoke(lp);
                    if (userManager != null) {
                        UUID uuid = null;
                        try {
                            Object player = source.getPlayer();
                            if (player != null) {
                                Method getUuid = player.getClass().getMethod("getUuid");
                                Object uo = getUuid.invoke(player);
                                if (uo instanceof UUID) uuid = (UUID) uo;
                            }
                        } catch (Throwable ignored) {}
                        if (uuid != null) {
                            Method getUser = userManager.getClass().getMethod("getUser", UUID.class);
                            Object user = getUser.invoke(userManager, uuid);
                            if (user != null) {
                                Method getCached = user.getClass().getMethod("getCachedData");
                                Object cached = getCached.invoke(user);
                                if (cached != null) {
                                    Method getPermData = cached.getClass().getMethod("getPermissionData");
                                    Object permData = getPermData.invoke(cached);
                                    if (permData != null) {
                                        try {
                                            Method check = permData.getClass().getMethod("checkPermission", String.class);
                                            Object res = check.invoke(permData, node);
                                            if (res instanceof Boolean) result = (Boolean) res;
                                            else {
                                                try {
                                                    Method asBoolean = res.getClass().getMethod("asBoolean");
                                                    Object b = asBoolean.invoke(res);
                                                    if (b instanceof Boolean) result = (Boolean) b;
                                                } catch (Throwable ignored2) {}
                                            }
                                        } catch (Throwable ignored3) {}
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }

        // 3) Fallback to server op-level check if still undetermined
        if (!result) {
            try { result = source.hasPermissionLevel(fallbackLevel); } catch (Throwable t) { result = false; }
        }

        // Store in cache
        PERM_CACHE.put(key, new PermCacheEntry(result, now + Math.max(100L, ttlMs)));
        return result;
    }
}
