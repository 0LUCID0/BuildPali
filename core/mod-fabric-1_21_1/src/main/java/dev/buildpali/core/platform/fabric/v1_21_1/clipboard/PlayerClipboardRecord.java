package dev.buildpali.core.platform.fabric.v1_21_1.clipboard;

import dev.buildpali.api.world.BlockPos3i;

import java.util.Arrays;

/**
 * Storage record for in-memory or disk-swapped player clipboard data.
 */
public class PlayerClipboardRecord {
    public BlockPos3i origin;
    public String[] palette;          // Unique block IDs
    public long[] positions;          // Packed positions
    public int[] paletteIndices;      // Index into palette for each position
    public boolean swappedToDisk = false;
    public int blockCount = 0;        // For swapped clipboards

    public PlayerClipboardRecord(BlockPos3i origin) {
        this.origin = origin;
    }

    public void cleanup() {
        palette = null;
        positions = null;
        paletteIndices = null;
    }

    public PlayerClipboardRecord deepCopy() {
        PlayerClipboardRecord copy = new PlayerClipboardRecord(this.origin);
        if (this.palette != null) {
            copy.palette = Arrays.copyOf(this.palette, this.palette.length);
        }
        if (this.positions != null) {
            copy.positions = Arrays.copyOf(this.positions, this.positions.length);
        }
        if (this.paletteIndices != null) {
            copy.paletteIndices = Arrays.copyOf(this.paletteIndices, this.paletteIndices.length);
        }
        copy.swappedToDisk = this.swappedToDisk;
        copy.blockCount = this.blockCount;
        return copy;
    }
}
