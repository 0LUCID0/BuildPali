package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.world.BlockPos3i;
import java.util.HashMap;
import java.util.Map;

/** Scale uniformly by integer factor (e.g., 2) - simplistic transform marker */
public final class ScaleTransform implements ITransform {
    private final int factor;
    public ScaleTransform(int factor) { this.factor = Math.max(1, factor); }
    public int getFactor() { return factor; }
    @Override public String id() { return "scale"; }
    @Override public String toString() { return "#scale[" + factor + "]"; }

    @Override
    public dev.buildpali.api.clipboard.Clipboard apply(dev.buildpali.api.clipboard.Clipboard clipboard) {
        if (clipboard == null) return null;
        // Read all blocks
        Map<BlockPos3i, String> map = new HashMap<>();
        clipboard.streamBlocks().forEach(entry -> map.put(entry.position(), entry.block().toString()));

        Map<BlockPos3i, String> out = new HashMap<>();
        for (Map.Entry<BlockPos3i, String> e : map.entrySet()) {
            BlockPos3i p = e.getKey();
            String bs = e.getValue();
            for (int dx = 0; dx < factor; dx++) {
                for (int dy = 0; dy < factor; dy++) {
                    for (int dz = 0; dz < factor; dz++) {
                        BlockPos3i np = BlockPos3i.of(p.getX() * factor + dx, p.getY() * factor + dy, p.getZ() * factor + dz);
                        out.put(np, bs);
                    }
                }
            }
        }

        // Origin scaled
        BlockPos3i origin = clipboard.getOrigin();
        BlockPos3i newOrigin = BlockPos3i.of(origin.getX() * factor, origin.getY() * factor, origin.getZ() * factor);
        return SimpleClipboard.fromBlockIds(out, newOrigin);
    }
}
