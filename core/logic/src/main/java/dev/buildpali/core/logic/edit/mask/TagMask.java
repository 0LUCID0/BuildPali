package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

/** WorldEdit's block-tag mask, {@code ##wool}: any block in the tag (the game answers). */
public final class TagMask implements Mask {

    private final String tagId;

    public TagMask(String tag) {
        this.tagId = PlatformBlockInfo.namespaced(tag);
    }

    @Override
    public boolean needsOnlyTheBlockId() {
        return true;
    }

    @Override
    public boolean isPositionIndependent() {
        return true;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        return currentBlockId != null && PlatformBlockInfo.get().inTag(PlatformBlockInfo.namespaced(currentBlockId), tagId);
    }

    @Override
    public String toString() {
        return "#" + tagId;
    }
}
