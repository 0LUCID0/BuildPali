package dev.buildpali.api.object;

import java.util.Objects;

/**
 * Metadata properties for a VoxelObject (Layer name, visibility, lock status, creation time).
 */
public final class VoxelObjectMetadata {
    private final String layerName;
    private final boolean visible;
    private final boolean locked;
    private final long createdAt;

    public VoxelObjectMetadata(String layerName, boolean visible, boolean locked, long createdAt) {
        this.layerName = layerName != null ? layerName : "Default Layer";
        this.visible = visible;
        this.locked = locked;
        this.createdAt = createdAt > 0 ? createdAt : System.currentTimeMillis();
    }

    public static VoxelObjectMetadata createDefault(String layerName) {
        return new VoxelObjectMetadata(layerName, true, false, System.currentTimeMillis());
    }

    public String layerName() {
        return layerName;
    }

    public boolean isVisible() {
        return visible;
    }

    public boolean isLocked() {
        return locked;
    }

    public long createdAt() {
        return createdAt;
    }

    public VoxelObjectMetadata withVisibility(boolean visible) {
        return new VoxelObjectMetadata(this.layerName, visible, this.locked, this.createdAt);
    }

    public VoxelObjectMetadata withLock(boolean locked) {
        return new VoxelObjectMetadata(this.layerName, this.visible, locked, this.createdAt);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof VoxelObjectMetadata)) return false;
        VoxelObjectMetadata that = (VoxelObjectMetadata) o;
        return visible == that.visible &&
               locked == that.locked &&
               createdAt == that.createdAt &&
               Objects.equals(layerName, that.layerName);
    }

    @Override
    public int hashCode() {
        int result = layerName != null ? layerName.hashCode() : 0;
        result = 31 * result + (visible ? 1231 : 1237);
        result = 31 * result + (locked ? 1231 : 1237);
        result = 31 * result + (int) (createdAt ^ (createdAt >>> 32));
        return result;
    }
}
