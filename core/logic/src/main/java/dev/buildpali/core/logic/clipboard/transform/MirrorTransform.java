package dev.buildpali.core.logic.clipboard.transform;
import dev.buildpali.api.clipboard.Clipboard;


import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

/** Mirror along axis: "x" or "z". */
public final class MirrorTransform implements ITransform {
    private final String axis;

    public MirrorTransform(String axis) {
        this.axis = axis == null ? "x" : axis.toLowerCase(Locale.ROOT);
    }

    public String getAxis() { return axis; }

    @Override public String id() { return "mirror"; }

    @Override public String toString() { return "#mirror[" + axis + "]"; }

    @Override
    public Clipboard apply(Clipboard clipboard) {
        if (clipboard == null) return null;
        ClipboardTransformAdapters.ApiClipboardData source = new ClipboardTransformAdapters.ApiClipboardData(clipboard);
        ClipboardTransform.FlipAxis fa;
        switch (axis) {
            case "x": fa = ClipboardTransform.FlipAxis.X; break;
            case "y": fa = ClipboardTransform.FlipAxis.Y; break;
            case "z": fa = ClipboardTransform.FlipAxis.Z; break;
            default: fa = ClipboardTransform.FlipAxis.X; break;
        }

        ClipboardTransform.TransformedClipboard transformed = ClipboardTransform.flip(source, fa);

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
