package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.clipboard.impl.SimpleClipboard;

import java.util.HashMap;
import java.util.Map;

/**
 * A simple rotate transform which stores rotation degrees around Y axis (for example).
 */
public final class RotateTransform implements ITransform {
    private final int degrees;

    public RotateTransform(int degrees) {
        this.degrees = ((degrees % 360) + 360) % 360; // normalize
    }

    public int getDegrees() {
        return degrees;
    }

    @Override
    public String id() {
        return "rotate";
    }

    @Override
    public String toString() {
        return "#rotate[" + degrees + "]";
    }

    @Override
    public dev.buildpali.api.clipboard.Clipboard apply(dev.buildpali.api.clipboard.Clipboard clipboard) {
        if (clipboard == null) return null;

        ClipboardTransformAdapters.ApiClipboardData source = new ClipboardTransformAdapters.ApiClipboardData(clipboard);
        ClipboardTransform.Rotation rot = ClipboardTransform.Rotation.fromDegrees(degrees);
        ClipboardTransform.TransformedClipboard transformed = ClipboardTransform.rotate(source, rot);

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
