package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import dev.buildpali.core.logic.blockentity.BlockEntityPolicy;
import dev.buildpali.core.logic.permission.GroupLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Capabilities;
import dev.buildpali.core.platform.fabric.v1_21_1.network.ModClients;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Evaluates and pushes BuildPali permission summaries (§9.5) to connected editor clients
 * on join, handshake, and whenever permissions or land protection settings change.
 */
public final class PermissionSyncService {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-permissions");
    private static final int SYNC_INTERVAL_TICKS = 40;

    private record NodeSpec(String node, int defaultOpLevel) {}

    private static final NodeSpec[] NODES = {
        new NodeSpec(PermissionService.SURVIVAL_NODE, PermissionService.NO_LEVEL),   // the client tells why it is locked
        new NodeSpec("buildpali.editor", 2),
        new NodeSpec("buildpali.selection", 2),
        new NodeSpec("buildpali.edit", 2),
        new NodeSpec("buildpali.generate", 2),
        new NodeSpec("buildpali.clipboard", 2),
        new NodeSpec("buildpali.schematic", 2),
        new NodeSpec("buildpali.brush", 2),
        new NodeSpec("buildpali.sculpt", 2),
        new NodeSpec("buildpali.history", 2),
        new NodeSpec("buildpali.near", 2),
        new NodeSpec(PermissionService.NAVIGATE_NODE, 2),
        new NodeSpec("buildpali.world", 2),
        new NodeSpec("buildpali.mask", 2),
        new NodeSpec("buildpali.alias.manage", 2),
        new NodeSpec("buildpali.preset.manage", 2),
        new NodeSpec("buildpali.custom", 2),
        new NodeSpec("buildpali.ai", 2),
        new NodeSpec("buildpali.bypass.protection", 4),
        new NodeSpec("buildpali.tutorial.apply", 4)
    };

    private static final Map<UUID, String> LAST_SNAPSHOT = new ConcurrentHashMap<>();
    /** Whether each player's game mode let them use the tools, last tick. */
    private static final Map<UUID, Boolean> MODE_ALLOWED = new ConcurrentHashMap<>();
    private static int tickCounter = 0;

    private PermissionSyncService() {}

    public static void sendTo(ServerPlayerEntity player, boolean force) {
        if (player == null) return;
        try {
            if (!ModClients.takes(player, SelectionCustomPayloads.PERMISSIONS_SUMMARY_ID)) return;
            ServerCommandSource src = player.getCommandSource();
            Map<String, Boolean> map = new LinkedHashMap<>(NODES.length);
            StringBuilder sig = new StringBuilder();
            for (NodeSpec spec : NODES) {
                boolean allowed = PermissionService.hasPermission(src, spec.node(), spec.defaultOpLevel());
                map.put(spec.node(), allowed);
                sig.append(allowed ? '1' : '0');
            }
            boolean landProtection = FabricLandProtectionService.isEnforcedFor(player);
            boolean spHost = PermissionService.isSingleplayerHost(player);
            sig.append('|').append(landProtection ? '1' : '0').append('|').append(spHost ? '1' : '0');
            String snapshot = sig.toString();
            if (!force && snapshot.equals(LAST_SNAPSHOT.get(player.getUuid()))) {
                return;
            }
            LAST_SNAPSHOT.put(player.getUuid(), snapshot);
            ModClients.send(player, new SelectionCustomPayloads.PermissionSummaryPayload(
                Collections.unmodifiableMap(map), landProtection, spHost));
        } catch (Exception e) {
            LOG.debug("Could not send permission summary to {}", player.getName().getString(), e);
        }
    }

    public static void sendAll(MinecraftServer server, boolean force) {
        if (server == null) return;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            sendTo(player, force);
        }
    }

    public static void tickServer(MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) followMode(player);
        tickCounter++;
        if (tickCounter < SYNC_INTERVAL_TICKS) return;
        tickCounter = 0;
        sendAll(server, false);
    }

    /** Into or out of survival: the commands Tab offers, the editor's locks and the capabilities change at once. */
    private static void followMode(ServerPlayerEntity player) {
        boolean allowed = PermissionService.modeAllowsTools(player);
        Boolean before = MODE_ALLOWED.put(player.getUuid(), allowed);
        if (before == null ? allowed : before == allowed) return;
        Capabilities.suspend(player, !allowed);
        if (before == null) return;   // just joined: the join sends the commands and the summary
        player.getServer().getPlayerManager().sendCommandTree(player);
        sendTo(player, true);
    }

    /** To call as the player leaves, before a permission mod forgets them: what their edits still to run are held to. */
    public static void leaving(ServerPlayerEntity player) {
        if (player == null || PlayerWorkQueue.getOrCreate(player.getUuidAsString()).isIdle()) return;
        Map<String, Integer> nodes = new HashMap<>();
        nodes.put(FabricLandProtectionService.NODE_BYPASS_PROTECTION, 4);
        nodes.put(BlockEntityPolicy.PRIVILEGED_NODE, 2);
        for (String group : EditLimits.groups()) nodes.put(GroupLimits.NODE_PREFIX + group, PermissionService.NO_LEVEL);
        PermissionService.leaving(player, nodes);
    }

    public static void forget(UUID playerUuid) {
        if (playerUuid != null) {
            MODE_ALLOWED.remove(playerUuid);
            LAST_SNAPSHOT.remove(playerUuid);
            PermissionService.forget(playerUuid);
        }
    }
}
