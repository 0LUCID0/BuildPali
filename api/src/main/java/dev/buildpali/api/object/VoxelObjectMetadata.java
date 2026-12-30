package dev.buildpali.api.object;

import java.util.Objects;

/**
 * What a VoxelObject is known by beside its blocks: layer, visibility, lock, creation time, and what a scan made of it.
 */
public final class VoxelObjectMetadata {
    private final String layerName;
    private final boolean visible;
    private final boolean locked;
    private final long createdAt;
    private final String kind;
    private final ObjectOrigin origin;
    private final double confidence;

    public VoxelObjectMetadata(String layerName, boolean visible, boolean locked, long createdAt) {
        this(layerName, visible, locked, createdAt, "", ObjectOrigin.UNKNOWN, 1);
    }

    public VoxelObjectMetadata(String layerName, boolean visible, boolean locked, long createdAt, String kind,
                               ObjectOrigin origin, double confidence) {
        this.kind = kind != null ? kind : "";
        this.origin = origin != null ? origin : ObjectOrigin.UNKNOWN;
        this.confidence = confidence;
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

    /** The species or main material, as an id part ({@code oak}, {@code stone_brick}); empty when unknown. */
    public String kind() { return kind; }

    public ObjectOrigin origin() { return origin; }

    /** How sure its type is: 0 (a guess) to 1, which is also what an object nobody scanned has. */
    public double confidence() { return confidence; }

    /** The same with what a scan made of the object. */
    public VoxelObjectMetadata withFinding(String kind, ObjectOrigin origin, double confidence) {
        return new VoxelObjectMetadata(layerName, visible, locked, createdAt, kind, origin, confidence);
    }

    public VoxelObjectMetadata withVisibility(boolean visible) {
        return new VoxelObjectMetadata(this.layerName, visible, this.locked, this.createdAt, kind, origin, confidence);
    }

    public VoxelObjectMetadata withLock(boolean locked) {
        return new VoxelObjectMetadata(this.layerName, this.visible, locked, this.createdAt, kind, origin, confidence);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof VoxelObjectMetadata)) return false;
        VoxelObjectMetadata that = (VoxelObjectMetadata) o;
        return visible == that.visible &&
               locked == that.locked &&
               createdAt == that.createdAt &&
               kind.equals(that.kind) && origin == that.origin && confidence == that.confidence &&
               Objects.equals(layerName, that.layerName);
    }

    @Override
    public int hashCode() {
        int result = layerName != null ? layerName.hashCode() : 0;
        result = 31 * result + (visible ? 1231 : 1237);
        result = 31 * result + (locked ? 1231 : 1237);
        result = 31 * result + (int) (createdAt ^ (createdAt >>> 32));
        return 31 * (31 * result + kind.hashCode()) + origin.hashCode();
    }
}
