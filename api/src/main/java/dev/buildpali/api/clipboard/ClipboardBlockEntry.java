package dev.buildpali.api.clipboard;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;

import java.util.Objects;

/**
 * Represents a block entry in a clipboard.
 */
public final class ClipboardBlockEntry {
    private final BlockPos3i position;
    private final Block block;
    private final EntityData entityData;

    public ClipboardBlockEntry(BlockPos3i position, Block block, EntityData entityData) {
        this.position = position;
        this.block = block;
        this.entityData = entityData;
    }

    public ClipboardBlockEntry(BlockPos3i position, Block block) {
        this(position, block, null);
    }

    public BlockPos3i position() {
        return position;
    }

    public Block block() {
        return block;
    }

    public EntityData entityData() {
        return entityData;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ClipboardBlockEntry)) return false;
        ClipboardBlockEntry other = (ClipboardBlockEntry) obj;
        return Objects.equals(position, other.position) &&
               Objects.equals(block, other.block) &&
               Objects.equals(entityData, other.entityData);
    }

    @Override
    public int hashCode() {
        int result = position != null ? position.hashCode() : 0;
        result = 31 * result + (block != null ? block.hashCode() : 0);
        result = 31 * result + (entityData != null ? entityData.hashCode() : 0);
        return result;
    }
}

