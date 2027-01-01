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
     * Where the player stood when copying, counted from cell 0, 0, 0; a paste puts this point where the player stands.
     * Null when nobody stood anywhere (a file that records none): the smallest corner takes its place.
     */
    default BlockPos3i getCopyPoint() {
        return null;
    }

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

