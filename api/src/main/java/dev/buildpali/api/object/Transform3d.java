package dev.buildpali.api.object;

import dev.buildpali.api.world.BlockPos3i;

import java.util.Objects;

/**
 * Represents a 3D transformation (offset, rotation angle around Y, scale/extrude).
 */
public final class Transform3d {
    private final BlockPos3i offset;
    private final int rotationY; // 0, 90, 180, 270 degrees
    private final BlockPos3i scale;  // scale / extrusion vector (1,1,1 default)

    public Transform3d(BlockPos3i offset, int rotationY, BlockPos3i scale) {
        this.offset = offset != null ? offset : new BlockPos3i(0, 0, 0);
        this.rotationY = Math.floorMod(rotationY, 360);
        this.scale = scale != null ? scale : new BlockPos3i(1, 1, 1);
    }

    public static Transform3d identity() {
        return new Transform3d(new BlockPos3i(0, 0, 0), 0, new BlockPos3i(1, 1, 1));
    }

    public BlockPos3i offset() {
        return offset;
    }

    public int rotationY() {
        return rotationY;
    }

    public BlockPos3i scale() {
        return scale;
    }

    public Transform3d withOffset(BlockPos3i newOffset) {
        return new Transform3d(newOffset, this.rotationY, this.scale);
    }

    public Transform3d withRotationY(int newRotationY) {
        return new Transform3d(this.offset, newRotationY, this.scale);
    }

    public Transform3d withScale(BlockPos3i newScale) {
        return new Transform3d(this.offset, this.rotationY, newScale);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transform3d)) return false;
        Transform3d that = (Transform3d) o;
        return rotationY == that.rotationY &&
               Objects.equals(offset, that.offset) &&
               Objects.equals(scale, that.scale);
    }

    @Override
    public int hashCode() {
        int result = offset.hashCode();
        result = 31 * result + rotationY;
        result = 31 * result + scale.hashCode();
        return result;
    }

    @Override
    public String toString() {
        return "Transform3d{offset=" + offset + ", rotationY=" + rotationY + ", scale=" + scale + '}';
    }
}
