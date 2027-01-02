package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * The mask {@code clipboard()}: the cells that still hold what the player's clipboard holds, compared where it was
 * copied from (where {@code paste origin=true} would put it). Cells outside it, and every cell without one, don't match.
 */
public class ClipboardMask implements WorldAwareMask {

    private static final Map<String, Function<BlockPos3i, Block>> BOUND = new ConcurrentHashMap<>();

    private WorldAccessor world;
    private Function<BlockPos3i, Block> clipboard;

    /** What {@code playerId}'s clipboard holds at a world position, null outside it; null clears it. */
    public static void bind(String playerId, Function<BlockPos3i, Block> blockAt) {
        if (playerId == null) return;
        if (blockAt == null) BOUND.remove(playerId);
        else BOUND.put(playerId, blockAt);
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        world = accessor;
        String player = accessor == null ? null : accessor.playerId();
        clipboard = player == null ? null : BOUND.get(player);
    }

    @Override
    public boolean isWorldBound() {
        return world != null;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        Block copied = clipboard == null || currentBlockId == null ? null : clipboard.apply(pos);
        if (copied == null || !PlatformBlockInfo.namespaced(copied.getId()).equals(PlatformBlockInfo.namespaced(currentBlockId))) return false;
        Map<String, String> state = world.getStateAt(pos);
        if (state == null) return true;
        for (Map.Entry<String, String> p : copied.getProperties().entrySet()) {
            if (!p.getValue().equals(state.get(p.getKey()))) return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "clipboard()";
    }
}
