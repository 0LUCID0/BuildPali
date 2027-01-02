package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditIds;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.blockentity.BlockEntityWriteScope;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.pos.PackedPos;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * One undoable edit: its block changes in a packed table plus its entity changes, which it can apply or revert on a world.
 */
public class ChangeSetImpl implements ChangeSet {

    private final String id;
    private final String description;
    private final String sourceId;
    private final long timestampMillis;
    /** Packed (see BlockChangeTable): a big edit's history was three objects and a hash-table insert per block. */
    private final BlockChangeTable blockChanges;
    private final List<EntityChange> entityChanges;
    private final KeptCells kept = new KeptCells();
    /** The world it was made in; null: whichever it is undone in. */
    private volatile String worldName;
    /** Blocks an undo or redo hands a bulk writer at once, at most (runs end between sections: see PackedPos.runEnd). */
    private static final int BULK_RUN = 8192;

    public ChangeSetImpl(String description, String sourceId) {
        this(EditIds.next(), description, sourceId, System.currentTimeMillis(), new BlockChangeTable(), new CopyOnWriteArrayList<>());
    }

    private ChangeSetImpl(String id,
                          String description,
                          String sourceId,
                          long timestampMillis,
                          BlockChangeTable blockChanges,
                          List<EntityChange> entityChanges) {
        this.id = Objects.requireNonNull(id);
        this.description = Objects.requireNonNull(description);
        this.sourceId = sourceId != null ? sourceId : "unknown";
        this.timestampMillis = timestampMillis;
        this.blockChanges = blockChanges;
        this.entityChanges = entityChanges;
    }

    public static ChangeSetImpl fromSerialized(String id,
                                               String description,
                                               String sourceId,
                                               long timestampMillis,
                                               Map<BlockPos3i, BlockChange> blocks,
                                               List<EntityChange> entities) {
        BlockChangeTable table = new BlockChangeTable();
        for (Map.Entry<BlockPos3i, BlockChange> e : blocks.entrySet()) {
            BlockPos3i p = e.getKey();
            table.record(PackedPos.pack(p.getX(), p.getY(), p.getZ()), e.getValue().before, e.getValue().after);
        }
        return new ChangeSetImpl(id, description, sourceId, timestampMillis, table, new CopyOnWriteArrayList<>(entities));
    }

    static ChangeSetImpl fromDecoded(String id,
                                       String description,
                                       String sourceId,
                                       long timestampMillis,
                                       BlockChangeTable table,
                                       List<EntityChange> entities) {
        return new ChangeSetImpl(
                id,
                description,
                sourceId,
                timestampMillis,
                table != null ? table : new BlockChangeTable(),
                entities != null ? new CopyOnWriteArrayList<>(entities) : new CopyOnWriteArrayList<EntityChange>());
    }

    /** Says which world it was made in, so that an undo from another one still goes there. */
    public ChangeSetImpl madeIn(String worldName) {
        this.worldName = worldName;
        return this;
    }

    public String getWorldName() {
        return worldName;
    }

    /** Whether it was made in {@code name}; one that doesn't say, or a null name, counts as there. */
    public boolean isIn(String name) {
        return worldName == null || name == null || worldName.equals(name);
    }

    /** {@code world}, or the world this was made in when that is another. */
    WorldAccess worldOf(WorldAccess world) {
        return isIn(world.getWorldName()) ? world : world.in(worldName);
    }

    BlockChangeTable tableInternal() {
        return blockChanges;
    }

    long estimatedMemoryBytes() {
        return blockChanges.estimatedMemoryBytes() + kept.bytes() + (long) entityChanges.size() * 128L + 128L;
    }

    int[] computeBoundsOrNull() {
        return kept.grow(blockChanges.bounds());
    }

    public boolean isEmpty() {
        return blockChanges.isEmpty() && entityChanges.isEmpty() && kept.isEmpty();
    }

    /** A block changed; a position changed before keeps its first before and takes the new after. */
    public void recordBlockChange(BlockPos3i pos, Block before, Block after) {
        blockChanges.record(PackedPos.pack(pos.getX(), pos.getY(), pos.getZ()), before, after);
    }

    /** As {@link #recordBlockChange}, at a PackedPos position (a bulk write's). */
    public void recordPacked(long packedPos, Block before, Block after) {
        blockChanges.record(packedPos, before, after);
    }

    /** A cell written with the block it held: no change, but this edit's from now on (see {@link KeptCells}). */
    public void recordKept(long packedPos, Block block) {
        kept.add(packedPos, block);
    }

    /** {@link #recordKept} for every cell of a box, its corners included. */
    public void recordKeptBox(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        kept.addBox(x0, y0, z0, x1, y1, z1, block);
    }

    KeptCells kept() {
        return kept;
    }

    /** Records a whole 16x16x16 section transition into compressed history when the edit replaced the section to one block. */
    public void recordSectionUniform(int sectionX, int sectionY, int sectionZ,
                                     Block[] beforePalette, short[] beforeIndicesOrNull,
                                     Block afterBlock) {
        blockChanges.recordSection(sectionX, sectionY, sectionZ,
                beforePalette, beforeIndicesOrNull, new Block[]{ afterBlock }, null);
    }

    /** Records a whole 16x16x16 section transition between two section snapshots into compressed history. */
    public void recordSection(int sectionX, int sectionY, int sectionZ,
                              Block[] beforePalette, short[] beforeIndicesOrNull,
                              Block[] afterPalette, short[] afterIndicesOrNull) {
        blockChanges.recordSection(sectionX, sectionY, sectionZ,
                beforePalette, beforeIndicesOrNull, afterPalette, afterIndicesOrNull);
    }

    int recordedSectionCount() {
        return blockChanges.sectionCount();
    }

    int estimatedSectionBytes() {
        return blockChanges.estimatedSectionBytes();
    }

    /** Its entity changes alone, in the world it was made in. */
    ChangeSetImpl entitiesOnly() {
        return new ChangeSetImpl(id, description, sourceId, timestampMillis, new BlockChangeTable(), entityChanges).madeIn(worldName);
    }

    public void recordEntityChange(EntityChange change) {
        entityChanges.add(change);
    }

    /** The block changes as a read-only map (made on the fly from the packed table). */
    public Map<BlockPos3i, BlockChange> getBlockChangesInternal() {
        return blockChanges;
    }

    public List<EntityChange> getEntityChangesInternal() {
        return entityChanges;
    }

    @Override
    public int size() {
        return blockChanges.size();
    }

    @Override
    public void apply(WorldAccess current) {
        WorldAccess world = worldOf(current);
        write(world, false);
        entityChanges.forEach(change -> change.apply(world));
    }

    @Override
    public void revert(WorldAccess current) {
        WorldAccess world = worldOf(current);
        // an undo puts back what the world held: its block-entity data passes the policy as it was
        BlockEntityWriteScope.restoring(() -> {
            write(world, true);
            return null;
        });
        for (int i = entityChanges.size() - 1; i >= 0; i--) {
            entityChanges.get(i).revert(world);
        }
    }

    /**
     * Every recorded block's before ({@code back}) or after: a run at a time to a bulk writer, else block by block.
     * An undo goes newest first: a column recorded bottom up (a set's loop, y before z) comes back top down, so each
     * removal's heightmap update finds the new surface one block below instead of searching an emptied column.
     */
    private void write(WorldAccess world, boolean back) {
        BlockChangeTable.Snapshot s = blockChanges.snapshot();
        List<BlockChangeTable.SectionEntry> sections = blockChanges.sectionSnapshots();
        boolean useBulk = world instanceof BulkBlockWriter && ((BulkBlockWriter) world).writesInBulk();
        BulkBlockWriter bulk = useBulk ? (BulkBlockWriter) world : null;

        if (s.size > 0) {
            int[][] idPages = back ? s.beforePages : s.afterPages;
            if (useBulk) {
                if (!back) {
                    for (int p = 0; p < s.pageCount; p++) {
                        long[] pageKeys = s.keysPages[p];
                        int[] pageIds = idPages[p];
                        int pageLen = s.pageLength(p);
                        for (int from = 0, to; from < pageLen; from = to) {
                            to = PackedPos.runEnd(pageKeys, from, pageLen, BULK_RUN);
                            bulk.writeBulk(pageKeys, pageIds, s.palette, from, to, null);
                        }
                    }
                } else {
                    for (int p = s.pageCount - 1; p >= 0; p--) {
                        long[] pageKeys = s.keysPages[p];
                        int[] pageIds = idPages[p];
                        int pageLen = s.pageLength(p);
                        for (int end = pageLen, from; end > 0; end = from) {
                            from = PackedPos.runStart(pageKeys, 0, end, BULK_RUN);
                            long[] runKeys = new long[end - from];
                            int[] runIds = new int[end - from];
                            for (int i = 0; i < runKeys.length; i++) {
                                runKeys[i] = pageKeys[end - 1 - i];
                                runIds[i] = pageIds[end - 1 - i];
                            }
                            bulk.writeBulk(runKeys, runIds, s.palette, 0, runKeys.length, null);
                        }
                    }
                }
            } else if (back) {
                for (int e = s.size - 1; e >= 0; e--) world.setBlock(s.pos(e), s.palette[back ? s.beforeAt(e) : s.afterAt(e)]);
            } else {
                for (int e = 0; e < s.size; e++) world.setBlock(s.pos(e), s.palette[back ? s.beforeAt(e) : s.afterAt(e)]);
            }
        }

        if (!sections.isEmpty()) {
            writeSections(world, bulk, sections, back);
        }
    }

    private void writeSections(WorldAccess world, BulkBlockWriter bulk,
                               List<BlockChangeTable.SectionEntry> sections, boolean back) {
        if (back) {
            for (int i = sections.size() - 1; i >= 0; i--) {
                BlockChangeTable.SectionEntry sec = sections.get(i);
                Block[] bPal = sec.before.palette();
                short[] bIdx = sec.before.unpackIndicesOrNull();
                Block[] aPal = sec.after.palette();
                short[] aIdx = sec.after.unpackIndicesOrNull();
                if (bulk != null && bulk.revertSection(sec.sectionX, sec.sectionY, sec.sectionZ, bPal, bIdx, aPal, aIdx)) {
                    continue;
                }
                revertSectionCellByCell(world, sec, bPal, bIdx, aPal, aIdx);
            }
            return;
        }
        for (int i = 0; i < sections.size(); i++) {
            BlockChangeTable.SectionEntry sec = sections.get(i);
            Block[] bPal = sec.before.palette();
            short[] bIdx = sec.before.unpackIndicesOrNull();
            Block[] aPal = sec.after.palette();
            short[] aIdx = sec.after.unpackIndicesOrNull();
            if (bulk != null && bulk.applySection(sec.sectionX, sec.sectionY, sec.sectionZ, bPal, bIdx, aPal, aIdx)) {
                continue;
            }
            applySectionCellByCell(world, sec, bPal, bIdx, aPal, aIdx);
        }
    }

    private static void revertSectionCellByCell(WorldAccess world, BlockChangeTable.SectionEntry sec,
                                                Block[] bPal, short[] bIdx, Block[] aPal, short[] aIdx) {
        int bx = sec.sectionX << 4, by = sec.sectionY << 4, bz = sec.sectionZ << 4;
        // read at once: reading a cell waits for every write queued so far, this section's own among them
        world.flush();
        Block[] now = new Block[4096];
        world.readBox(bx, by, bz, 16, 16, 16, now);
        // Walk top-down so removed columns update heightmaps sequentially down to the surface below.
        for (int ly = 15; ly >= 0; ly--) {
            int rowBase = ly << 8;
            for (int lz = 0; lz < 16; lz++) {
                int colBase = rowBase | (lz << 4);
                for (int lx = 0; lx < 16; lx++) {
                    int idx = colBase | lx;
                    Block before = bIdx == null ? bPal[0] : bPal[bIdx[idx] & 0xFFFF];
                    Block after = aIdx == null ? aPal[0] : aPal[aIdx[idx] & 0xFFFF];
                    if (BlockChangeTable.sameBlock(before, after)) continue;
                    BlockPos3i pos = new BlockPos3i(bx + lx, by + ly, bz + lz);
                    Block live = now[(lx << 8) | (ly << 4) | lz];
                    if (live == null || BlockChangeTable.sameBlock(live, after)) {
                        world.setBlock(pos, before);
                    }
                }
            }
        }
    }

    private static void applySectionCellByCell(WorldAccess world, BlockChangeTable.SectionEntry sec,
                                               Block[] bPal, short[] bIdx, Block[] aPal, short[] aIdx) {
        int bx = sec.sectionX << 4, by = sec.sectionY << 4, bz = sec.sectionZ << 4;
        for (int ly = 0; ly < 16; ly++) {
            int rowBase = ly << 8;
            for (int lz = 0; lz < 16; lz++) {
                int colBase = rowBase | (lz << 4);
                for (int lx = 0; lx < 16; lx++) {
                    int idx = colBase | lx;
                    Block before = bIdx == null ? bPal[0] : bPal[bIdx[idx] & 0xFFFF];
                    Block after = aIdx == null ? aPal[0] : aPal[aIdx[idx] & 0xFFFF];
                    if (!BlockChangeTable.sameBlock(before, after)) {
                        world.setBlock(new BlockPos3i(bx + lx, by + ly, bz + lz), after);
                    }
                }
            }
        }
    }

    @Override
    public long getTimestampMillis() {
        return timestampMillis;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public String getSourceId() {
        return sourceId;
    }

    @Override
    public String getId() {
        return id;
    }

    public Region getAffectedRegion() {
        int[] b = blockChanges.bounds();
        if (b == null) {
            return new SimpleRegion(BlockPos3i.ZERO, BlockPos3i.ZERO);
        }
        return new SimpleRegion(new BlockPos3i(b[0], b[1], b[2]), new BlockPos3i(b[3], b[4], b[5]));
    }

    public static final class BlockChange {
        private final Block before;
        private final Block after;

        BlockChange(Block before, Block after) {
            this.before = before;
            this.after = after;
        }

        public Block getBefore() {
            return before;
        }

        public Block getAfter() {
            return after;
        }
    }

    public static final class EntityChange {
        public enum Type { SPAWN, REMOVE, MODIFY }
        final Type type;
        final EntityData before;
        final EntityData after;

        public EntityChange(Type type, EntityData before, EntityData after) {
            this.type = type;
            this.before = before;
            this.after = after;
        }

        void apply(WorldAccess world) {
            switch (type) {
                case SPAWN:
                    world.spawnEntity(after);
                    break;
                case REMOVE:
                    world.removeEntity(before);
                    break;
                case MODIFY:
                    world.removeEntity(before);
                    world.spawnEntity(after);
                    break;
            }
        }

        void revert(WorldAccess world) {
            switch (type) {
                case SPAWN:
                    world.removeEntity(after);
                    break;
                case REMOVE:
                    world.spawnEntity(before);
                    break;
                case MODIFY:
                    world.removeEntity(after);
                    world.spawnEntity(before);
                    break;
            }
        }
    }

    private static final class SimpleRegion implements Region {
        private final BlockPos3i min;
        private final BlockPos3i max;

        SimpleRegion(BlockPos3i min, BlockPos3i max) {
            this.min = min;
            this.max = max;
        }

        @Override
        public BlockPos3i getMinimumPoint() {
            return min;
        }

        @Override
        public BlockPos3i getMaximumPoint() {
            return max;
        }

        @Override
        public boolean contains(BlockPos3i pos) {
            return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                    && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                    && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
        }

        @Override
        public Iterable<BlockPos3i> positions() {
            List<BlockPos3i> positions = new ArrayList<>();
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        positions.add(new BlockPos3i(x, y, z));
                    }
                }
            }
            return positions;
        }
    }
}
