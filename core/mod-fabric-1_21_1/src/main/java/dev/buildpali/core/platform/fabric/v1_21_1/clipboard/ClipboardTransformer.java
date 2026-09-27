package dev.buildpali.core.platform.fabric.v1_21_1.clipboard;

import java.util.Locale;

/**
 * Handles spatial and block state transformations (rotation and flipping) on clipboard records.
 */
public final class ClipboardTransformer {

    private ClipboardTransformer() {}

    /**
     * Rotate clipboard in memory (90 degree increments).
     * Also transforms block states (facing, axis, rotation, etc.)
     */
    public static void rotate(PlayerClipboardRecord data, int angle) {
        if (data == null || data.positions == null) return;

        angle = ((angle % 360) + 360) % 360;
        if (angle == 0) return;

        // Rotate positions
        for (int i = 0; i < data.positions.length; i++) {
            long packed = data.positions[i];
            int x = PackedBlockPos.unpackX(packed);
            int y = PackedBlockPos.unpackY(packed);
            int z = PackedBlockPos.unpackZ(packed);

            int newX = x, newZ = z;
            switch (angle) {
                case 90:  newX = -z; newZ = x; break;
                case 180: newX = -x; newZ = -z; break;
                case 270: newX = z;  newZ = -x; break;
            }

            data.positions[i] = PackedBlockPos.pack(newX, y, newZ);
        }

        // Transform block states in palette
        if (data.palette != null) {
            for (int i = 0; i < data.palette.length; i++) {
                data.palette[i] = BlockStateTransformer.rotateBlockState(data.palette[i], angle);
            }
        }
    }

    /**
     * Flip clipboard along an axis.
     * Also transforms block states (facing, hinge, shape, etc.)
     */
    public static void flip(PlayerClipboardRecord data, String direction) {
        if (data == null || data.positions == null) return;

        final String dirLower = direction != null ? direction.toLowerCase(Locale.ROOT) : "";
        final boolean flipZ = dirLower.equals("north") || dirLower.equals("south");
        final boolean flipX = dirLower.equals("east") || dirLower.equals("west");
        final boolean flipY = dirLower.equals("up") || dirLower.equals("down");

        // Flip positions
        for (int i = 0; i < data.positions.length; i++) {
            long packed = data.positions[i];
            int x = PackedBlockPos.unpackX(packed);
            int y = PackedBlockPos.unpackY(packed);
            int z = PackedBlockPos.unpackZ(packed);

            if (flipZ) z = -z;
            else if (flipX) x = -x;
            else if (flipY) y = -y;

            data.positions[i] = PackedBlockPos.pack(x, y, z);
        }

        // Transform block states in palette
        if (data.palette != null) {
            for (int i = 0; i < data.palette.length; i++) {
                data.palette[i] = BlockStateTransformer.flipBlockState(data.palette[i], direction);
            }
        }
    }
}
