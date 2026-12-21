package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.clipboard.impl.SimpleClipboardBounds;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * In-memory clipboard that stores copied blocks and their entity data by position, with a movable paste origin.
 */
public class ClipboardImpl implements Clipboard {

    private final ClipboardMetadata metadata;
    private final Map<BlockPos3i, BlockEntry> blocks = new HashMap<>();
    private BlockPos3i origin = BlockPos3i.ORIGIN;

    public ClipboardImpl(ClipboardMetadata metadata) {
        this.metadata = Objects.requireNonNull(metadata, "metadata");
    }

    /** An empty clipboard whose paste origin is {@code origin} from the start (no copy of the blocks to move it). */
    public ClipboardImpl(ClipboardMetadata metadata, BlockPos3i origin) {
        this(metadata);
        this.origin = Objects.requireNonNull(origin, "origin");
    }

    @Override
    public ClipboardBounds getBounds() {
        if (blocks.isEmpty()) {
            return SimpleClipboardBounds.EMPTY;
        }
        return SimpleClipboardBounds.fromPositions(blocks.keySet());
    }

    @Override
    public BlockPos3i getOrigin() {
        return origin;
    }

    @Override
    public Clipboard withOrigin(BlockPos3i newOrigin) {
        ClipboardImpl copy = new ClipboardImpl(metadata);
        copy.origin = Objects.requireNonNull(newOrigin, "newOrigin");
        copy.blocks.putAll(this.blocks);
        return copy;
    }

    @Override
    public ClipboardMetadata getMetadata() {
        return metadata;
    }

    @Override
    public Stream<ClipboardBlockEntry> streamBlocks() {
        return blocks.entrySet().stream()
                .map(e -> new ClipboardBlockEntry(e.getKey(), e.getValue().block(), e.getValue().entityData()));
    }

    @Override
    public int getBlockCount() {
        return blocks.size();
    }

    public void set(BlockPos3i pos, Block block, EntityData data) {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(block, "block");
        blocks.put(pos, new BlockEntry(block, data));
    }

    private static final class BlockEntry {
        private final Block block;
        private final EntityData entityData;

        BlockEntry(Block block, EntityData entityData) {
            this.block = block;
            this.entityData = entityData;
        }

        Block block() {
            return block;
        }

        EntityData entityData() {
            return entityData;
        }
    }
}
