package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import dev.buildpali.core.logic.permission.PermissionMapper;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.server.command.ServerCommandSource;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Whether a command source may use a BuildPali permission node, through the Fabric Permissions API every permission
 * mod answers on Fabric (LuckPerms and others; the API is bundled in BuildPali, so it is there without one):
 * <ul>
 *   <li>a permission mod's TRUE or FALSE is the answer - a node denied stays denied for an operator too;</li>
 *   <li>no value set (or no permission mod): the operator level given ({@code fallbackLevel}).</li>
 * </ul>
 * A server can rename BuildPali's nodes to its own (config/buildpali/permissions.csv, "buildpali.node,their.node" a
 * line), e.g. to the nodes it already gives for another editor.
 *
 * <p>It called a method the API does not have (hasPermission: always failed, skipped), then read LuckPerms directly,
 * and fell back to the operator level whenever either said no - a node denied was still granted to every operator.
 */
public final class PermissionService {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-permissions");

    private record Cached(boolean allowed, long expiresAt) {}

    // node|level|uuid (or console) -> answer, for a moment: the command tree asks for every node often
    private static final ConcurrentHashMap<String, Cached> CACHE = new ConcurrentHashMap<>();
    private static volatile PermissionMapper mapper = new PermissionMapper(Map.of());

    private PermissionService() {}

    /** The node renames from permissions.csv (CoreLifecycleBootstrap loads it at start). */
    public static void setMapper(PermissionMapper m) {
        mapper = m == null ? new PermissionMapper(Map.of()) : m;
        CACHE.clear();
    }

    /** The node as the server names it (permissions.csv), else BuildPali's own. */
    public static String serverNode(String node) {
        return mapper.getPermission(node).orElse(node);
    }

    public static boolean hasPermission(ServerCommandSource source, String node, int fallbackLevel) {
        if (source == null) return false;
        if (node == null || node.isBlank()) {
            try {
                return source.hasPermissionLevel(fallbackLevel);
            } catch (Throwable t) {
                return false;
            }
        }
        String actor = "console";
        var player = source.getPlayer();
        if (player != null) actor = player.getUuidAsString();
        String key = node + "|" + fallbackLevel + "|" + actor;

        long ttlMs = 2000L;
        try {
            ttlMs = Long.parseLong(System.getProperty("bp.perm.cache.ttl_ms", "2000"));
        } catch (NumberFormatException ignored) {
        }
        long now = System.currentTimeMillis();
        Cached c = CACHE.get(key);
        if (c != null && c.expiresAt() > now) return c.allowed();

        boolean allowed;
        try {
            allowed = Permissions.check(source, serverNode(node), fallbackLevel);
        } catch (Throwable t) {
            // the API missing would be a broken install (it is bundled): the operator level, said once in debug
            LOG.debug("Permission check for {} failed; operator level {} used", node, fallbackLevel, t);
            allowed = source.hasPermissionLevel(fallbackLevel);
        }
        CACHE.put(key, new Cached(allowed, now + Math.max(100L, ttlMs)));
        return allowed;
    }

    /** Forgets the cached answers (a permission changed and must apply now). */
    public static void clearCache() {
        CACHE.clear();
    }
}
