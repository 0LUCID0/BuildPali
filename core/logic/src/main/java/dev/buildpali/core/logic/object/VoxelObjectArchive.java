package dev.buildpali.core.logic.object;

import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectMetadata;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * In-memory representation of a BuildPali object-centric archive ({@code .bpobj} / {@code BPO1}).
 * Holds scene metadata, hierarchical {@link VoxelObject} entries, and an optional preview thumbnail.
 */
public final class VoxelObjectArchive {

    private final ArchiveHeader header;
    private final List<ObjectEntry> entries;
    private final byte[] thumbnail;
    private final int uniqueAssetCount;

    public VoxelObjectArchive(
        ArchiveHeader header,
        List<ObjectEntry> entries,
        byte[] thumbnail,
        int uniqueAssetCount
    ) {
        this.header = Objects.requireNonNull(header, "header");
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        this.thumbnail = (thumbnail != null && thumbnail.length > 0) ? Arrays.copyOf(thumbnail, thumbnail.length) : null;
        this.uniqueAssetCount = uniqueAssetCount;
    }

    public static VoxelObjectArchive ofObjects(String sceneName, int dataVersion, List<VoxelObject> objects) {
        List<ObjectEntry> entries = new ArrayList<>(objects.size());
        for (VoxelObject obj : objects) {
            entries.add(new ObjectEntry(obj, null, -1));
        }
        return new VoxelObjectArchive(
            new ArchiveHeader(1, dataVersion, System.currentTimeMillis(), sceneName),
            entries,
            null,
            -1
        );
    }

    public ArchiveHeader header() {
        return header;
    }

    public List<ObjectEntry> entries() {
        return entries;
    }

    public List<VoxelObject> objects() {
        List<VoxelObject> out = new ArrayList<>(entries.size());
        for (ObjectEntry entry : entries) {
            out.add(entry.object());
        }
        return out;
    }

    public byte[] thumbnail() {
        return thumbnail != null ? Arrays.copyOf(thumbnail, thumbnail.length) : null;
    }

    public int uniqueAssetCount() {
        return uniqueAssetCount;
    }

    public static final class ArchiveHeader {
        private final int formatVersion;
        private final int dataVersion;
        private final long createdAtMillis;
        private final String sceneName;

        public ArchiveHeader(int formatVersion, int dataVersion, long createdAtMillis, String sceneName) {
            this.formatVersion = formatVersion;
            this.dataVersion = dataVersion;
            this.createdAtMillis = createdAtMillis;
            this.sceneName = sceneName != null ? sceneName : "";
        }

        public int formatVersion() {
            return formatVersion;
        }

        public int dataVersion() {
            return dataVersion;
        }

        public long createdAtMillis() {
            return createdAtMillis;
        }

        public String sceneName() {
            return sceneName;
        }
    }

    public static final class ObjectEntry {
        private final VoxelObject object;
        private final String parentId;
        private final int assetIndex;

        public ObjectEntry(VoxelObject object, String parentId, int assetIndex) {
            this.object = Objects.requireNonNull(object, "object");
            this.parentId = (parentId == null || parentId.isEmpty()) ? null : parentId;
            this.assetIndex = assetIndex;
        }

        public VoxelObject object() {
            return object;
        }

        public String parentId() {
            return parentId;
        }

        public int assetIndex() {
            return assetIndex;
        }
    }

    /**
     * Lightweight archive view returned without decompressing voxel geometry.
     */
    public static final class ArchiveSummary {
        private final ArchiveHeader header;
        private final int assetCount;
        private final List<ObjectSummary> objects;
        private final byte[] thumbnail;

        public ArchiveSummary(
            ArchiveHeader header,
            int assetCount,
            List<ObjectSummary> objects,
            byte[] thumbnail
        ) {
            this.header = header;
            this.assetCount = assetCount;
            this.objects = Collections.unmodifiableList(new ArrayList<>(objects));
            this.thumbnail = (thumbnail != null && thumbnail.length > 0) ? Arrays.copyOf(thumbnail, thumbnail.length) : null;
        }

        public ArchiveHeader header() {
            return header;
        }

        public int assetCount() {
            return assetCount;
        }

        public List<ObjectSummary> objects() {
            return objects;
        }

        public byte[] thumbnail() {
            return thumbnail != null ? Arrays.copyOf(thumbnail, thumbnail.length) : null;
        }
    }

    public static final class ObjectSummary {
        private final String id;
        private final String name;
        private final String parentId;
        private final int assetIndex;
        private final int blockCount;
        private final HalfBlockPos pivot;
        private final Transform3d transform;
        private final VoxelObjectMetadata metadata;
        private final VoxelObjectType objectType;
        private final String recipeSummary;

        public ObjectSummary(
            String id,
            String name,
            String parentId,
            int assetIndex,
            int blockCount,
            HalfBlockPos pivot,
            Transform3d transform,
            VoxelObjectMetadata metadata,
            VoxelObjectType objectType,
            String recipeSummary
        ) {
            this.id = id;
            this.name = name;
            this.parentId = (parentId == null || parentId.isEmpty()) ? null : parentId;
            this.assetIndex = assetIndex;
            this.blockCount = blockCount;
            this.pivot = pivot;
            this.transform = transform;
            this.metadata = metadata;
            this.objectType = objectType;
            this.recipeSummary = recipeSummary;
        }

        public String id() {
            return id;
        }

        public String name() {
            return name;
        }

        public String parentId() {
            return parentId;
        }

        public int assetIndex() {
            return assetIndex;
        }

        public int blockCount() {
            return blockCount;
        }

        public HalfBlockPos pivot() {
            return pivot;
        }

        public Transform3d transform() {
            return transform;
        }

        public VoxelObjectMetadata metadata() {
            return metadata;
        }

        public VoxelObjectType objectType() {
            return objectType;
        }

        public String recipeSummary() {
            return recipeSummary;
        }
    }
}
