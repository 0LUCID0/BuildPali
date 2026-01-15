package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.Map;

/** Flip vertically (Y axis) - simple marker transform */
public final class FlipTransform implements ITransform {
    @Override public String id() { return "flip"; }
    @Override public String toString() { return "#flip"; }

    @Override
    public dev.buildpali.api.clipboard.Clipboard apply(dev.buildpali.api.clipboard.Clipboard clipboard) {
        if (clipboard == null) return null;
        ClipboardTransformAdapters.ApiClipboardData source = new ClipboardTransformAdapters.ApiClipboardData(clipboard);
        ClipboardTransform.TransformedClipboard transformed = ClipboardTransform.flip(source, ClipboardTransform.FlipAxis.Y);

        Map<BlockPos3i, String> out = new HashMap<>();
        int w = transformed.getWidth();
        int h = transformed.getHeight();
        int l = transformed.getLength();
        for (int y = 0; y < h; y++) {
            for (int z = 0; z < l; z++) {
                for (int x = 0; x < w; x++) {
                    String bs = transformed.getBlock(x, y, z);
                    if (bs == null || bs.isEmpty()) continue;
                    out.put(BlockPos3i.of(x, y, z), bs);
                }
            }
        }

        BlockPos3i origin = BlockPos3i.of(transformed.getOrigin()[0], transformed.getOrigin()[1], transformed.getOrigin()[2]);
        return SimpleClipboard.fromBlockIds(out, origin);
    }
}
