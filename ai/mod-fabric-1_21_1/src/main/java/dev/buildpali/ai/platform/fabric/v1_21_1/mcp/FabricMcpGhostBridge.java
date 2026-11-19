package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.ai.logic.mcp.EditProposal;
import dev.buildpali.ai.logic.mcp.InMemoryMcpWorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bridges staged MCP {@link EditProposal} block maps to the client ghost preview renderer
 * via {@code VisualizerNetworkHandler.sendGhostBlockMap(player, map, false)} using reflection
 * so {@code ai:mod-fabric-1_21_1} stays decoupled from {@code core:mod-fabric-1_21_1} at compile time.
 */
public class FabricMcpGhostBridge {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-ai-mcp");
    private static final String VISUALIZER_CLASS =
            "dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler";

    public static final int MAX_PREVIEW_BLOCKS = 16_384;

    private volatile boolean resolved;
    private volatile Method sendGhostBlockMapMethod;

    public boolean sendProposalPreview(ServerWorld world, EditProposal proposal) {
        if (world == null || proposal == null) {
            return false;
        }
        Method send = resolveSendMethod();
        if (send == null) {
            return false;
        }
        Map<BlockPos, Integer> ghostMap = toGhostBlockMap(proposal, MAX_PREVIEW_BLOCKS);
        return dispatchToTargets(world, proposal.getPlayerId(), send, ghostMap);
    }

    public boolean clearProposalPreview(ServerWorld world, String playerId) {
        if (world == null) {
            return false;
        }
        Method send = resolveSendMethod();
        if (send == null) {
            return false;
        }
        return dispatchToTargets(world, playerId, send, Collections.emptyMap());
    }

    /**
     * Converts an {@link EditProposal}'s block map into world-space {@code BlockPos -> rawBlockStateId}
     * entries suitable for {@code GhostPacketPayload} (capped at {@code maxBlocks}).
     */
    public static Map<BlockPos, Integer> toGhostBlockMap(EditProposal proposal, int maxBlocks) {
        if (proposal == null || proposal.getProposedBlocks().isEmpty() || maxBlocks <= 0) {
            return Collections.emptyMap();
        }
        Map<BlockPos, Integer> out = new LinkedHashMap<>();
        for (Map.Entry<BlockPos3i, String> entry : proposal.getProposedBlocks().entrySet()) {
            if (out.size() >= maxBlocks) {
                break;
            }
            BlockPos3i pos = entry.getKey();
            if (pos == null) {
                continue;
            }
            int rawId = resolveRawBlockId(entry.getValue());
            out.put(new BlockPos(pos.getX(), pos.getY(), pos.getZ()), rawId);
        }
        return out;
    }

    private static int resolveRawBlockId(String blockId) {
        try {
            String normalized = InMemoryMcpWorldAccess.normalizeBlockId(blockId);
            Identifier id = Identifier.tryParse(normalized);
            Block block = id != null ? Registries.BLOCK.get(id) : Blocks.AIR;
            if (block == null) {
                block = Blocks.AIR;
            }
            return Block.getRawIdFromState(block.getDefaultState());
        } catch (Throwable t) {
            // Headless unit-test fallback when Minecraft registries are not bootstrapped
            return blockId == null ? 0 : Math.abs(blockId.hashCode()) + 1;
        }
    }

    private boolean dispatchToTargets(
            ServerWorld world, String playerId, Method send, Map<BlockPos, Integer> ghostMap) {
        MinecraftServer server = world.getServer();
        Runnable task = () -> {
            List<ServerPlayerEntity> targets = findTargets(world, playerId);
            for (ServerPlayerEntity player : targets) {
                try {
                    // clipboard=false renders at world coordinates in ClipboardGhostStore.getDragBlocks()
                    send.invoke(null, player, ghostMap, Boolean.FALSE);
                } catch (Throwable t) {
                    LOG.debug("Failed to send MCP ghost preview to {}: {}",
                            player.getName().getString(), t.toString());
                }
            }
        };
        if (server != null && !server.isOnThread()) {
            if (server.isStopped()) {
                return false;
            }
            server.execute(task);
            return true;
        }
        task.run();
        return true;
    }

    private static List<ServerPlayerEntity> findTargets(ServerWorld world, String playerId) {
        MinecraftServer server = world.getServer();
        if (server != null && playerId != null && !playerId.isBlank()) {
            try {
                UUID uuid = UUID.fromString(playerId.trim());
                ServerPlayerEntity direct = server.getPlayerManager().getPlayer(uuid);
                if (direct != null) {
                    return Collections.singletonList(direct);
                }
            } catch (IllegalArgumentException ignored) {
                ServerPlayerEntity byName = server.getPlayerManager().getPlayer(playerId.trim());
                if (byName != null) {
                    return Collections.singletonList(byName);
                }
            }
        }
        return new ArrayList<>(world.getPlayers());
    }

    private Method resolveSendMethod() {
        if (resolved) {
            return sendGhostBlockMapMethod;
        }
        synchronized (this) {
            if (resolved) {
                return sendGhostBlockMapMethod;
            }
            try {
                Class<?> cls = Class.forName(VISUALIZER_CLASS);
                sendGhostBlockMapMethod = cls.getMethod(
                        "sendGhostBlockMap", ServerPlayerEntity.class, Map.class, boolean.class);
            } catch (Throwable t) {
                LOG.debug("VisualizerNetworkHandler unavailable for MCP ghost previews: {}", t.toString());
            }
            resolved = true;
            return sendGhostBlockMapMethod;
        }
    }
}
