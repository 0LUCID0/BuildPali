package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter utilities to bridge API Clipboard <-> ClipboardTransform.ClipboardData
 */
final class ClipboardTransformAdapters {
    private ClipboardTransformAdapters() {}

    static class ApiClipboardData implements ClipboardTransform.ClipboardData {
        private final int width, height, length;
        private final int[] offset;
        private final List<String> blocks; // flat list size width*height*length

        ApiClipboardData(Clipboard clipboard) {
            // compute bounds
            ClipboardBounds bounds = clipboard.getBounds();
            BlockPos3i min = bounds.getMin();
            BlockPos3i max = bounds.getMax();
            this.width = Math.max(0, max.getX() - min.getX() + 1);
            this.height = Math.max(0, max.getY() - min.getY() + 1);
            this.length = Math.max(0, max.getZ() - min.getZ() + 1);
            this.offset = new int[] { -min.getX(), -min.getY(), -min.getZ() };

            int total = Math.max(1, width) * Math.max(1, height) * Math.max(1, length);
            this.blocks = new ArrayList<>(total);
            // initialize with air
            for (int i = 0; i < total; i++) blocks.add("minecraft:air");

            clipboard.streamBlocks().forEach(entry -> {
                BlockPos3i p = entry.position();
                int x = p.getX() + offset[0];
                int y = p.getY() + offset[1];
                int z = p.getZ() + offset[2];
                if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= length) return;
                int idx = (y * length + z) * width + x;
                blocks.set(idx, entry.block().toString());
            });
        }

        @Override public int getWidth() { return width; }
        @Override public int getHeight() { return height; }
        @Override public int getLength() { return length; }
        @Override public int[] getOffset() { return offset.clone(); }
        @Override public String getBlock(int x, int y, int z) {
            if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= length) return "minecraft:air";
            int idx = (y * length + z) * width + x;
            return blocks.get(idx);
        }
    }
}
