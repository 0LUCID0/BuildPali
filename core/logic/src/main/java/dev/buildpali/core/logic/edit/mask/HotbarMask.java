package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.PlayerEditState;

/**
 * FastAsyncWorldEdit's {@code #hotbar} mask: the blocks in the hotbar of the player whose edit
 * this is (read as the edit runs, from what the platform bound). Bound without a player, or with
 * an empty hotbar, it matches nothing.
 */
public class HotbarMask implements WorldAwareMask {

    private volatile String playerId;
    private boolean bound;

    @Override
    public void bindWorld(WorldAccessor accessor) {
        bound = true;
        playerId = accessor == null ? null : accessor.playerId();
    }

    @Override
    public boolean isWorldBound() {
        return bound;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        return currentBlockId != null
            && PlayerEditState.hotbar(playerId).contains(PlatformBlockInfo.namespaced(currentBlockId));
    }

    @Override
    public String toString() {
        return "hotbar()";
    }
}
