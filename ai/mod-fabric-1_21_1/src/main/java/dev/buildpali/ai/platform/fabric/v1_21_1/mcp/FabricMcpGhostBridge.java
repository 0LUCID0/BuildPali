package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler;
import dev.buildpali.ai.logic.mcp.EditProposal;
import dev.buildpali.ai.logic.mcp.InMemoryMcpWorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Shows the blocks of a proposed MCP edit ({@link EditProposal}) as ghost blocks to the players it concerns. */
public class FabricMcpGhostBridge {

    public static final int MAX_PREVIEW_BLOCKS = 16_384;

    public boolean sendProposalPreview(MinecraftServer server, EditProposal proposal) {
        if (server == null || proposal == null || proposal.getProposedBlocks().isEmpty()) {
            return false;
        }
        Map<BlockPos, Integer> ghostMap = toGhostBlockMap(proposal, MAX_PREVIEW_BLOCKS);
        return show(server, proposal.getCaller().getOwnerId(), ghostMap);
    }

    public boolean clearProposalPreview(MinecraftServer server, String ownerId) {
        if (server == null) {
            return false;
        }
        return show(server, ownerId, Collections.emptyMap());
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

    /** Only the owner sees it: what a program proposes to one player is nobody else's business. */
    private static boolean show(MinecraftServer server, String ownerId, Map<BlockPos, Integer> ghostMap) {
        server.execute(() -> {
            ServerPlayerEntity owner = server.getPlayerManager().getPlayer(UUID.fromString(ownerId));
            // clipboard=false renders at world coordinates in ClipboardGhostStore.getDragBlocks()
            if (owner != null) VisualizerNetworkHandler.sendGhostBlockMap(owner, ghostMap, false, true);
        });
        return true;
    }
}
