package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter utilities to bridge API Clipboard <-> ClipboardTransform.ClipboardData
 */
public final class ClipboardTransformAdapters {
    private ClipboardTransformAdapters() {}

    /**
     * Renders a block as the {@code id[k=v,...]} state string the transform
     * routines parse. Previously this adapter called {@code Block.toString()},
     * which is the object's identity for most implementations — so block ids
     * were garbage by the time rotation looked at them.
     */
    public static String toBlockState(Block block) {
        if (block == null) return "minecraft:air";
        String id = block.getId() != null ? block.getId() : "minecraft:air";
        Map<String, String> props = block.getProperties();
        if (props == null || props.isEmpty()) return id;
        StringBuilder sb = new StringBuilder(id).append('[');
        boolean first = true;
        for (Map.Entry<String, String> e : props.entrySet()) {
            if (!first) sb.append(',');
            sb.append(e.getKey()).append('=').append(e.getValue());
            first = false;
        }
        return sb.append(']').toString();
    }

    /** {@link #toBlockState} with the properties in name order, so two blocks in the same state compare equal. */
    public static String toBlockStateSorted(Block block) {
        if (block == null) return "minecraft:air";
        Map<String, String> props = block.getProperties();
        if (props == null || props.isEmpty()) return block.getId() != null ? block.getId() : "minecraft:air";
        StringBuilder sb = new StringBuilder(block.getId()).append('[');
        boolean first = true;
        for (Map.Entry<String, String> e : new java.util.TreeMap<>(props).entrySet()) {
            if (!first) sb.append(',');
            sb.append(e.getKey()).append('=').append(e.getValue());
            first = false;
        }
        return sb.append(']').toString();
    }

    /** Parses {@code id[k=v,...]} back into an id plus property map. */
    public static ParsedState parseBlockState(String state) {
        if (state == null || state.isEmpty()) return new ParsedState("minecraft:air", new HashMap<String, String>());
        int b = state.indexOf('[');
        if (b < 0) return new ParsedState(state, new HashMap<String, String>());
        String id = state.substring(0, b);
        Map<String, String> props = new HashMap<String, String>();
        int end = state.lastIndexOf(']');
        String body = end > b ? state.substring(b + 1, end) : "";
        for (String pair : body.split(",")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            if (eq > 0) props.put(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
        }
        return new ParsedState(id, props);
    }

    /**
     * {@code original} with the properties of {@code state}, built by {@link Block#withProperty} so whatever the block
     * carries besides its state (a platform block's block-entity data) survives a turn or flip. A different id
     * makes a plain block, since the old block's data does not belong to the new one.
     */
    public static Block withState(Block original, String state) {
        ParsedState parsed = parseBlockState(state);
        if (original == null || !parsed.id.equals(original.getId())) return SimpleBlock.of(parsed.id, parsed.properties);
        Map<String, String> old = original.getProperties() == null ? new HashMap<String, String>() : original.getProperties();
        Block out = original;
        for (Map.Entry<String, String> e : parsed.properties.entrySet()) {
            if (!e.getValue().equals(old.get(e.getKey()))) out = out.withProperty(e.getKey(), e.getValue());
        }
        return out;   // a turn or flip only changes values: no property disappears
    }

    public static final class ParsedState {
        public final String id;
        public final Map<String, String> properties;
        ParsedState(String id, Map<String, String> properties) {
            this.id = id;
            this.properties = properties;
        }
    }

    public static class ApiClipboardData implements ClipboardTransform.ClipboardData {
        private final int width, height, length;
        private final int[] offset;
        private final List<String> blocks; // flat list size width*height*length

        public ApiClipboardData(Clipboard clipboard) {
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
                blocks.set(idx, toBlockState(entry.block()));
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
