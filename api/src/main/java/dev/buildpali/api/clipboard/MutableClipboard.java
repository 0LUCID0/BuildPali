package dev.buildpali.api.clipboard;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Mutable clipboard used by I/O implementations when loading schematics.
 */
public interface MutableClipboard extends Clipboard {
    void setOrigin(BlockPos3i origin);
    void set(BlockPos3i pos, Block block);
}
