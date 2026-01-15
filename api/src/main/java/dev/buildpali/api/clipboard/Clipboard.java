package dev.buildpali.api.clipboard;

import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.world.BlockPos3i;

import java.util.stream.Stream;

/**
 * Represents a clipboard that stores blocks and entities.
 */
@SPI
public interface Clipboard {
    /**
     * Get the clipboard's bounds.
     */
    ClipboardBounds getBounds();

    /**
     * Get the clipboard's origin point.
     */
    BlockPos3i getOrigin();

    /**
     * Create a new clipboard with a different origin.
     */
    Clipboard withOrigin(BlockPos3i newOrigin);

    /**
     * Get the clipboard's metadata.
     */
    ClipboardMetadata getMetadata();

    /**
     * Stream all block entries in the clipboard.
     */
    Stream<ClipboardBlockEntry> streamBlocks();

    /**
     * Get the number of blocks in the clipboard.
     */
    int getBlockCount();
}

