package dev.buildpali.core.platform.fabric.v1_21_1.network;
import java.util.UUID;


import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import java.util.ArrayList;
import java.util.List;

/**
 * Server-side network helper for Visualizer protocol using CustomPayload API.
 */
public final class VisualizerNetworkHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-network");

    // Track which players completed handshake (handshake must be registered elsewhere by platform receiver)
    private static final Set<UUID> modUsers = ConcurrentHashMap.newKeySet();

    private VisualizerNetworkHandler() {}

    public static void markPlayerAsMod(UUID playerUuid) {
        modUsers.add(playerUuid);
    }

    public static void sendSelectionToPlayer(String playerUuidStr, BlockPos p1, BlockPos p2, SelectionPackets.RegionType type) {
        try {
            var server = BuildPaliCoreFabricMod.getServer();
            if (server == null) return;
            UUID uuid = playerUuid(playerUuidStr);
            if (uuid == null) return;   // not a player (the selection store's own "__storage__" entry): no client to send to
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);
            if (player == null) return;

            if (!modUsers.contains(uuid)) return;

            SelectionCustomPayloads.SelectionPacketPayload payload = new SelectionCustomPayloads.SelectionPacketPayload(p1, p2, type);
            ServerPlayNetworking.send(player, payload);
        } catch (Exception e) {
            LOGGER.warn("Failed to send selection packet", e);
        }
    }

    /**
     * The selection's blocks when it is not a plain box ({@code region} null or too big: an
     * empty shape, so the client shows the box).
     */
    public static void sendSelectionShape(String playerUuidStr, Region region) {
        try {
            var server = BuildPaliCoreFabricMod.getServer();
            if (server == null) return;
            UUID uuid = playerUuid(playerUuidStr);
            if (uuid == null) return;   // not a player (the selection store's own "__storage__" entry): no client to send to
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);
            if (player == null || !modUsers.contains(uuid)) return;
            // a shape that writes as a line (sphere, cylinder, box, their set operations...) goes as that line only: the
            // editor works its blocks out at any size. Any other (a set of blocks: lasso, magic, freehand, or a set
            // operation with one) goes as its blocks, in parts; past all the parts, none (its box shows)
            String described = dev.buildpali.api.region.RegionCodec.encode(region);
            // too long a line (a long chain of set operations) goes as blocks instead
            if (described != null && described.length() > SelectionCustomPayloads.REGISTRY_ENTRY_MAX) described = null;
            long[] packed = new long[0];
            if (region != null && described == null) {
                int max = SelectionCustomPayloads.MAX_SHAPE_BLOCKS * SelectionCustomPayloads.MAX_SHAPE_PARTS;
                List<Long> out = new ArrayList<>();
                for (BlockPos3i p : region.positions()) {
                    if (out.size() >= max) { out.clear(); break; }
                    out.add(BlockPos.asLong(p.getX(), p.getY(), p.getZ()));
                }
                packed = out.stream().mapToLong(Long::longValue).toArray();
            }
            int per = SelectionCustomPayloads.MAX_SHAPE_BLOCKS;
            int parts = Math.max(1, (packed.length + per - 1) / per);
            for (int i = 0; i < parts; i++) {
                long[] part = java.util.Arrays.copyOfRange(packed, Math.min(packed.length, i * per), Math.min(packed.length, (i + 1) * per));
                ServerPlayNetworking.send(player, new SelectionCustomPayloads.SelectionShapePayload(part, i, parts));
            }
            ServerPlayNetworking.send(player, new SelectionCustomPayloads.RegistryIdsPayload("sel_shape",
                described == null ? List.of() : List.of(described)));
        } catch (Exception e) {
            LOGGER.warn("Failed to send selection shape", e);
        }
    }

    public static void sendGhostBlockMap(ServerPlayerEntity player, Map<BlockPos, Integer> map) {
        sendGhostBlockMap(player, map, true, true);
    }

    /**
     * @param clipboard false for a move/clone drag snapshot, which must not replace the paste preview
     * @param whole false when blocks are missing from {@code map}
     */
    public static void sendGhostBlockMap(ServerPlayerEntity player, Map<BlockPos, Integer> map, boolean clipboard, boolean whole) {
        try {
            if (player == null) return;
            SelectionCustomPayloads.GhostPacketPayload payload = new SelectionCustomPayloads.GhostPacketPayload(map, clipboard, whole);
            ServerPlayNetworking.send(player, payload);
        } catch (Exception e) {
            LOGGER.warn("Failed to send ghost packet", e);
        }
    }

    /**
     * Sends the schematic block map to the client to start verification mode.
     *
     * @param player  target player
     * @param anchor  world-space position of the schematic origin (typically selection pos1)
     * @param blocks  relative block positions → raw MC block-state ID
     */
    public static void sendVerificationMap(ServerPlayerEntity player,
                                           BlockPos anchor,
                                           Map<BlockPos, Integer> blocks) {
        try {
            if (player == null) return;
            ServerPlayNetworking.send(player,
                new SelectionCustomPayloads.VerifyPayload(anchor, blocks, false));
        } catch (Exception e) {
            LOGGER.warn("Failed to send verification packet", e);
        }
    }

    /**
     * Tells the client to clear/stop the verification overlay.
     */
    public static void clearVerification(ServerPlayerEntity player) {
        try {
            if (player == null) return;
            ServerPlayNetworking.send(player,
                new SelectionCustomPayloads.VerifyPayload(null, null, true));
        } catch (Exception e) {
            LOGGER.warn("Failed to send verification-clear packet", e);
        }
    }

    private static UUID playerUuid(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException notAPlayer) {
            return null;
        }
    }
}
