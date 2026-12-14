package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.Collections;
import java.util.List;

/**
 * Mask that dynamically prioritises checking platform tag keys (e.g. c:ores, minecraft:logs),
 * falling back to an explicit block list when tags are unavailable or not registered in the platform.
 */
public final class DynamicTagMask implements Mask {

    private final List<String> candidateTags;
    private final BlockMask fallback;

    public DynamicTagMask(List<String> candidateTags, String... fallbackBlocks) {
        this.candidateTags = candidateTags != null ? Collections.unmodifiableList(candidateTags) : Collections.emptyList();
        this.fallback = new BlockMask(fallbackBlocks);
    }

    public DynamicTagMask(List<String> candidateTags, List<String> fallbackBlocks) {
        this.candidateTags = candidateTags != null ? Collections.unmodifiableList(candidateTags) : Collections.emptyList();
        this.fallback = new BlockMask(fallbackBlocks);
    }

    @Override
    public boolean isPositionIndependent() {
        return true;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (currentBlockId == null) {
            return false;
        }
        String nsId = PlatformBlockInfo.namespaced(currentBlockId);
        PlatformBlockInfo info = PlatformBlockInfo.get();

        boolean anyTagChecked = false;
        for (String tag : candidateTags) {
            if (info.tagExists(tag)) {
                anyTagChecked = true;
                if (info.inTag(nsId, tag)) {
                    return true;
                }
            }
        }

        // If at least one tag exists on this platform, tag membership is authoritative
        if (anyTagChecked) {
            return false;
        }

        // Otherwise (e.g. offline unit testing or tags not loaded), fallback to static list
        return fallback.test(pos, currentBlockId);
    }

    public List<String> getCandidateTags() {
        return candidateTags;
    }

    public BlockMask getFallback() {
        return fallback;
    }

    @Override
    public String toString() {
        return "#dynamicTag" + candidateTags;
    }
}
