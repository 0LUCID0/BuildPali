package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import java.util.HashMap;
import dev.buildpali.core.platform.fabric.v1_21_1.command.OwnedBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.ServerBuilder;
import dev.buildpali.core.logic.permission.PermissionMapper;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Whether a command source may use a BuildPali permission node, through the Fabric Permissions API every permission
 * mod answers on Fabric (LuckPerms and others; the API is bundled in BuildPali, so it is there without one):
 * <ul>
 *   <li>a permission mod's TRUE or FALSE is the answer - a node denied stays denied for an operator too;</li>
 *   <li>no value set (or no permission mod): the operator level given ({@code fallbackLevel}).</li>
 * </ul>
 * BuildPali is a creative tool: a player in survival or adventure mode has none of its tool nodes, operator or world
 * host or not, without {@link #SURVIVAL_NODE}, which only a permission mod gives (no operator level does).
 * A server can rename BuildPali's nodes to its own (config/buildpali/permissions.csv, "buildpali.node,their.node" a
 * line), e.g. to the nodes it already gives for another editor.
 *
 * <p>It called a method the API does not have (hasPermission: always failed, skipped), then read LuckPerms directly,
 * and fell back to the operator level whenever either said no - a node denied was still granted to every operator.
 */
public final class PermissionService {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-permissions");

    /** Lets a player use BuildPali's tools in survival and adventure mode too. */
    public static final String SURVIVAL_NODE = "buildpali.survival";
    /** Changes the server's settings, or connects the bridge (whose commands run as the console). */
    public static final String CONFIG_NODE = "buildpali.config";
    /** Moves the player: {@code /bp navigate}, {@code /bp system speed}, the compass. */
    public static final String NAVIGATE_NODE = "buildpali.navigate";
    /** Above every operator level (and the world host's): only a permission mod's answer grants it. */
    public static final int NO_LEVEL = 5;
    /** What a node is named that manages the server or names things rather than building: the game mode doesn't matter. */
    private static final List<String> ANY_MODE = List.of(SURVIVAL_NODE, CONFIG_NODE, "buildpali.custom", "buildpali.alias.",
        "buildpali.args.", "buildpali.preset.", "buildpali.blockentity.", "buildpali.bypass.", "buildpali.tutorial.");

    private record Cached(boolean allowed, long expiresAt) {}

    // node|level|uuid (or console) -> answer, for a moment: the command tree asks for every node often
    private static final ConcurrentHashMap<String, Cached> CACHE = new ConcurrentHashMap<>();
    /** What was answered about players who left with edits still to run, as they left ({@link #leaving}). */
    private static final Map<UUID, Map<String, Boolean>> LEFT = new ConcurrentHashMap<>();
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

    /** Returns true when {@code player} is the integrated singleplayer world host. */
    public static boolean isSingleplayerHost(ServerPlayerEntity player) {
        return player != null
            && player.getServer() != null
            && player.getServer().isSingleplayer()
            && player.getServer().isHost(player.getGameProfile());
    }

    /**
     * Whether the source's game mode lets it use BuildPali's tools: always for the console and in creative and
     * spectator mode, in survival and adventure mode with {@link #SURVIVAL_NODE}. Without it an item bound to a tool
     * (the wand's wooden axe too) is the plain item.
     */
    public static boolean modeAllowsTools(ServerCommandSource source) {
        source = OwnedBuilder.asOwner(source);
        if (source == null) return false;
        var player = source.getPlayer();
        if (player == null || player.interactionManager == null || ServerBuilder.is(player)) return true;
        return !player.interactionManager.getGameMode().isSurvivalLike() || hasPermission(source, SURVIVAL_NODE, NO_LEVEL);
    }

    /** Whether {@code player} may use what {@code node} covers (else operator level 2): their clicks and packets ask this. */
    public static boolean mayUse(ServerPlayerEntity player, String node) {
        return player != null && hasPermission(player.getCommandSource(), node, 2);
    }

    public static boolean modeAllowsTools(ServerPlayerEntity player) {
        return player != null && modeAllowsTools(player.getCommandSource());
    }

    /** Whether the source may change the server's settings, not only its own ({@link #CONFIG_NODE}, else operator level 4). */
    public static boolean managesServer(ServerCommandSource source) {
        return hasPermission(source, CONFIG_NODE, 4);
    }

    /** Whether {@code node} is for building (refused in survival), not for managing the server. */
    static boolean isToolNode(String node) {
        return node.startsWith("buildpali.") && ANY_MODE.stream().noneMatch(node::startsWith);
    }

    public static boolean hasPermission(ServerCommandSource source, String node, int fallbackLevel) {
        source = OwnedBuilder.asOwner(source);   // an outside program has its owner's rights, asked each time
        if (source == null) return false;
        if (node != null && isToolNode(node) && !modeAllowsTools(source)) return false;
        var player = source.getPlayer();
        if (player != null && node != null && !ServerBuilder.is(player)) {
            Map<String, Boolean> kept = LEFT.get(player.getUuid());
            if (kept != null) return kept.getOrDefault(node, false);
            if (player.isDisconnected()) {   // a job of theirs from before they left and came back
                player = player.getServer().getPlayerManager().getPlayer(player.getUuid());
                if (player == null) return false;
                source = player.getCommandSource();
            }
        }
        if (node == null || node.isBlank()) {
            try {
                return (fallbackLevel <= 4 && isSingleplayerHost(player)) || source.hasPermissionLevel(fallbackLevel);
            } catch (Throwable t) {
                return false;
            }
        }
        // a command block or the console: a permission mod knows no such player, and each has a level of its own
        if (ServerBuilder.is(player)) return source.hasPermissionLevel(fallbackLevel);
        String actor = player != null ? player.getUuidAsString() : "console";
        // the level is part of it: a function or command block running as the player at a higher level gets its own
        // answer, which the player's next command must not inherit
        String key = node + "|" + fallbackLevel + "|" + source.hasPermissionLevel(fallbackLevel) + "|" + actor;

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
            TriState value = Permissions.getPermissionValue(source, serverNode(node));
            if (value != TriState.DEFAULT) {
                allowed = value.get();
            } else if (fallbackLevel <= 4 && isSingleplayerHost(player)) {
                allowed = true;
            } else {
                allowed = source.hasPermissionLevel(fallbackLevel);
            }
        } catch (Throwable t) {
            // the API missing would be a broken install (it is bundled): the operator level, said once in debug
            LOG.debug("Permission check for {} failed; operator level {} used", node, fallbackLevel, t);
            allowed = (fallbackLevel <= 4 && isSingleplayerHost(player)) || source.hasPermissionLevel(fallbackLevel);
        }
        CACHE.put(key, new Cached(allowed, now + Math.max(100L, ttlMs)));
        return allowed;
    }

    /**
     * To call as {@code player} leaves, before a permission mod forgets them: their edits still waiting are held to what
     * {@code nodes} (each with its operator level) answer now. Every other node is refused to them until they are back.
     */
    public static void leaving(ServerPlayerEntity player, Map<String, Integer> nodes) {
        Map<String, Boolean> answers = new HashMap<>();
        nodes.forEach((node, level) -> answers.put(node, hasPermission(player.getCommandSource(), node, level)));
        LEFT.put(player.getUuid(), Map.copyOf(answers));
    }

    /** They are here again, and a permission mod can be asked. */
    public static void back(UUID player) {
        LEFT.remove(player);
    }

    /** Whether nothing can tell what {@code source}'s player may do: they left, and {@link #leaving} kept no answers. */
    public static boolean unknown(ServerCommandSource source) {
        var player = source.getPlayer();
        return player != null && !ServerBuilder.is(player) && player.isDisconnected() && !LEFT.containsKey(player.getUuid())
            && player.getServer().getPlayerManager().getPlayer(player.getUuid()) == null;
    }

    /** Forgets the cached answers about a player who left. */
    public static void forget(UUID player) {
        String end = "|" + player;
        CACHE.keySet().removeIf(key -> key.endsWith(end));
    }

    /** Forgets the cached answers (a permission changed and must apply now). */
    public static void clearCache() {
        CACHE.clear();
    }
}
