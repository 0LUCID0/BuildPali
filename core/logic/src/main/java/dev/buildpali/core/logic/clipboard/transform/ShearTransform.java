package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.Map;

/** Simple shear transform shifting X by factor*Z (for example). */
public final class ShearTransform implements ITransform {
    private final int xz; // amount to shear x by z multiplier

    public ShearTransform(int xz) { this.xz = xz; }

    @Override public String id() { return "shear"; }

    @Override public String toString() { return "#shear[" + xz + "]"; }

    @Override
    public dev.buildpali.api.clipboard.Clipboard apply(dev.buildpali.api.clipboard.Clipboard clipboard) {
        if (clipboard == null) return null;
        Map<BlockPos3i, String> map = new HashMap<>();
        clipboard.streamBlocks().forEach(e -> map.put(e.position(), e.block().toString()));

        Map<BlockPos3i, String> out = new HashMap<>();
        for (Map.Entry<BlockPos3i, String> en : map.entrySet()) {
            BlockPos3i p = en.getKey();
            String bs = en.getValue();
            int nx = p.getX() + p.getZ() * xz;
            BlockPos3i np = BlockPos3i.of(nx, p.getY(), p.getZ());
            out.put(np, bs);
        }

        BlockPos3i origin = clipboard.getOrigin();
        BlockPos3i newOrigin = BlockPos3i.of(origin.getX() + origin.getZ() * xz, origin.getY(), origin.getZ());
        return SimpleClipboard.fromBlockIds(out, newOrigin);
    }
}

