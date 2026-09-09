package dev.buildpali.core.logic.clipboard.transform;
import dev.buildpali.api.clipboard.Clipboard;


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
    public Clipboard apply(Clipboard clipboard) {
        if (clipboard == null) return null;
        // Stream blocks directly into output map without intermediate buffering map
        int blockCount = clipboard.getBlockCount();
        int factorCubed = factor * factor * factor;
        int initialCapacity = (int) Math.min(10_000_000, Math.max(16, ((long) blockCount * factorCubed) / 0.75f + 1));
        Map<BlockPos3i, String> out = new HashMap<>(initialCapacity);

        clipboard.streamBlocks().forEach(entry -> {
            BlockPos3i p = entry.position();
            String bs = entry.block().toString();
            int baseX = p.getX() * factor;
            int baseY = p.getY() * factor;
            int baseZ = p.getZ() * factor;

            for (int dx = 0; dx < factor; dx++) {
                for (int dy = 0; dy < factor; dy++) {
                    for (int dz = 0; dz < factor; dz++) {
                        BlockPos3i np = BlockPos3i.of(baseX + dx, baseY + dy, baseZ + dz);
                        out.put(np, bs);
                    }
                }
            }
        });

        // Origin scaled
        BlockPos3i origin = clipboard.getOrigin();
        BlockPos3i newOrigin = BlockPos3i.of(origin.getX() * factor, origin.getY() * factor, origin.getZ() * factor);
        return SimpleClipboard.fromBlockIds(out, newOrigin);
    }
}
