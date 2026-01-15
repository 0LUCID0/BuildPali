package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.Map;

/** Offset transform: translate clipboard by dx,dy,dz */
public final class OffsetTransform implements ITransform {
    private final int dx, dy, dz;
    public OffsetTransform(int dx, int dy, int dz) { this.dx = dx; this.dy = dy; this.dz = dz; }
    @Override public String id() { return "offset"; }
    @Override public String toString() { return "#offset[" + dx + "," + dy + "," + dz + "]"; }

    @Override
    public dev.buildpali.api.clipboard.Clipboard apply(dev.buildpali.api.clipboard.Clipboard clipboard) {
        if (clipboard == null) return null;
        Map<BlockPos3i, String> map = new HashMap<>();
        clipboard.streamBlocks().forEach(e -> map.put(e.position(), e.block().toString()));

        Map<BlockPos3i, String> out = new HashMap<>();
        for (Map.Entry<BlockPos3i, String> en : map.entrySet()) {
            BlockPos3i p = en.getKey();
            String bs = en.getValue();
            BlockPos3i np = BlockPos3i.of(p.getX() + dx, p.getY() + dy, p.getZ() + dz);
            out.put(np, bs);
        }

        BlockPos3i origin = clipboard.getOrigin();
        BlockPos3i newOrigin = BlockPos3i.of(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
        return SimpleClipboard.fromBlockIds(out, newOrigin);
    }
}

