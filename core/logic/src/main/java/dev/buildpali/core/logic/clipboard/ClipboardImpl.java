package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.clipboard.impl.SimpleClipboardBounds;
import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * In-memory clipboard that stores copied blocks and their entity data by position, with a movable paste origin.
 *
 * <p>Parts:</p>
 * <ul>
 *   <li>the dense box: a copy of a region keeps one palette id per cell of its box (no map entry per block);</li>
 *   <li>the sparse map: cells set outside that box, and every cell of a clipboard made without one;</li>
 *   <li>{@link #forEachBySection}: the cells a section of the target at a time, so a paste writes whole sections.</li>
 * </ul>
 */
public class ClipboardImpl implements Clipboard {

    /** One cell for {@link #forEachBySection}: its world position, block and entity data (often null). */
    public interface CellVisitor {
        void accept(int x, int y, int z, Block block, EntityData data);
    }

    private final ClipboardMetadata metadata;
    private final Map<BlockPos3i, BlockEntry> blocks = new HashMap<>();
    private BlockPos3i origin = BlockPos3i.ORIGIN;
    private BlockPos3i copyPoint;

    // the dense box: cells 0..w-1, 0..h-1, 0..d-1 relative, index (y * d + z) * w + x, -1 empty
    private final int w, h, d;
    private final int[] cells;
    private Block[] palette;
    private int paletteSize;
    private IdentityHashMap<Block, Integer> paletteIndex;
    private Map<Integer, EntityData> cellData;
    private int denseCount;
    private Block lastBlock;
    private int lastId = -1;

    private List<ClipboardEntity> entities = Collections.emptyList();
    private Function<BlockPos3i, String> biomes;
    private ClipboardBounds biomeBox;

    // bounds of every cell set
    private int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
    private int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

    public ClipboardImpl(ClipboardMetadata metadata) {
        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.w = this.h = this.d = 0;
        this.cells = null;
    }

    /** An empty clipboard whose paste origin is {@code origin} from the start (no copy of the blocks to move it). */
    public ClipboardImpl(ClipboardMetadata metadata, BlockPos3i origin) {
        this(metadata);
        this.origin = Objects.requireNonNull(origin, "origin");
    }

    /**
     * An empty clipboard for a copy of a {@code size} box (cells 0 to size-1 relative), stored densely; cells set
     * outside the box still work.
     */
    public ClipboardImpl(ClipboardMetadata metadata, BlockPos3i origin, BlockPos3i size) {
        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.origin = Objects.requireNonNull(origin, "origin");
        this.w = size.getX();
        this.h = size.getY();
        this.d = size.getZ();
        long volume = (long) w * h * d;
        if (w <= 0 || h <= 0 || d <= 0 || volume > Integer.MAX_VALUE) throw new IllegalArgumentException("box " + size);
        this.cells = new int[(int) volume];
        Arrays.fill(cells, -1);
        this.palette = new Block[16];
    }

    private ClipboardImpl(ClipboardImpl from, BlockPos3i origin) {
        this.metadata = from.metadata;
        this.origin = origin;
        this.blocks.putAll(from.blocks);
        this.w = from.w;
        this.h = from.h;
        this.d = from.d;
        this.cells = from.cells == null ? null : from.cells.clone();
        this.palette = from.palette == null ? null : from.palette.clone();
        this.paletteSize = from.paletteSize;
        this.paletteIndex = from.paletteIndex == null ? null : new IdentityHashMap<>(from.paletteIndex);
        this.cellData = from.cellData == null ? null : new HashMap<>(from.cellData);
        this.denseCount = from.denseCount;
        this.entities = from.entities;
        this.biomes = from.biomes;
        this.biomeBox = from.biomeBox;
        this.copyPoint = from.copyPoint;
        this.minX = from.minX; this.minY = from.minY; this.minZ = from.minZ;
        this.maxX = from.maxX; this.maxY = from.maxY; this.maxZ = from.maxZ;
    }

    /** The entities copied with the blocks; empty unless the copy was asked for them. */
    public List<ClipboardEntity> entities() {
        return entities;
    }

    public void setEntities(List<ClipboardEntity> entities) {
        this.entities = Collections.unmodifiableList(new ArrayList<>(entities));
    }

    /** The biome at a cell of the copied box; null unless the copy was asked for the biomes. */
    public Function<BlockPos3i, String> biomes() {
        return biomes;
    }

    public void setBiomes(Function<BlockPos3i, String> biomes) {
        this.biomes = biomes;
    }

    /** The cells whose biomes a paste paints: the whole copied box, also when a mask left some of its blocks out. */
    public ClipboardBounds biomeBox() {
        return biomeBox != null ? biomeBox : getBounds();
    }

    public void setBiomeBox(ClipboardBounds box) {
        this.biomeBox = box;
    }

    @Override
    public ClipboardBounds getBounds() {
        if (getBlockCount() == 0) {
            return SimpleClipboardBounds.EMPTY;
        }
        return new SimpleClipboardBounds(BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ));
    }

    @Override
    public BlockPos3i getOrigin() {
        return origin;
    }

    @Override
    public BlockPos3i getCopyPoint() {
        return copyPoint;
    }

    public void setCopyPoint(BlockPos3i copyPoint) {
        this.copyPoint = copyPoint;
    }

    /** Takes over what {@code from} holds beside its blocks: entities, biomes, origin and copy point (the same cells, edited). */
    public void carryOver(Clipboard from) {
        if (from.getOrigin() != null) origin = from.getOrigin();
        copyPoint = from.getCopyPoint();
        if (from instanceof ClipboardImpl) {
            entities = ((ClipboardImpl) from).entities;
            biomes = ((ClipboardImpl) from).biomes;
        }
    }

    @Override
    public Clipboard withOrigin(BlockPos3i newOrigin) {
        return new ClipboardImpl(this, Objects.requireNonNull(newOrigin, "newOrigin"));
    }

    @Override
    public ClipboardMetadata getMetadata() {
        return metadata;
    }

    @Override
    public Stream<ClipboardBlockEntry> streamBlocks() {
        Stream<ClipboardBlockEntry> sparse = blocks.entrySet().stream()
                .map(e -> new ClipboardBlockEntry(e.getKey(), e.getValue().block(), e.getValue().entityData()));
        if (cells == null || denseCount == 0) return sparse;
        Stream<ClipboardBlockEntry> dense = IntStream.range(0, cells.length)
                .filter(i -> cells[i] >= 0)
                .mapToObj(i -> new ClipboardBlockEntry(BlockPos3i.of(i % w, i / (w * d), (i / w) % d),
                        palette[cells[i]], cellData == null ? null : cellData.get(i)));
        return Stream.concat(dense, sparse);
    }

    @Override
    public int getBlockCount() {
        return denseCount + blocks.size();
    }

    public void set(BlockPos3i pos, Block block, EntityData data) {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(block, "block");
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        if (cells != null && x >= 0 && y >= 0 && z >= 0 && x < w && y < h && z < d) {
            int i = (y * d + z) * w + x;
            if (cells[i] < 0) denseCount++;
            cells[i] = idOf(block);
            if (data != null) {
                if (cellData == null) cellData = new HashMap<>();
                cellData.put(i, data);
            } else if (cellData != null) {
                cellData.remove(i);
            }
        } else {
            blocks.put(pos, new BlockEntry(block, data));
        }
        if (x < minX) minX = x;
        if (y < minY) minY = y;
        if (z < minZ) minZ = z;
        if (x > maxX) maxX = x;
        if (y > maxY) maxY = y;
        if (z > maxZ) maxZ = z;
    }

    private int idOf(Block block) {
        if (block == lastBlock) return lastId;
        int id = -1;
        if (paletteIndex != null) {
            Integer found = paletteIndex.get(block);
            if (found != null) id = found;
        } else {
            for (int j = 0; j < paletteSize; j++) {
                if (palette[j] == block) {
                    id = j;
                    break;
                }
            }
        }
        if (id < 0) {
            if (paletteSize == palette.length) palette = Arrays.copyOf(palette, paletteSize * 2);
            id = paletteSize++;
            palette[id] = block;
            if (paletteIndex == null && paletteSize > 16) {
                paletteIndex = new IdentityHashMap<>(64);
                for (int j = 0; j < paletteSize; j++) paletteIndex.put(palette[j], j);
            } else if (paletteIndex != null) {
                paletteIndex.put(block, id);
            }
        }
        lastBlock = block;
        lastId = id;
        return id;
    }

    /**
     * Streams the dense box straight into pre-packed chunk-column batches (bottom-up section order) without
     * allocating per-cell {@link BlockPos3i} or pending-change objects. Returns {@code -1} when sparse entries,
     * entity data, filters, or transforms require {@link #forEachBySection}.
     */
    public int submitDenseToSession(int sx, int sy, int sz, boolean ignoreAir,
                                    Predicate<Block> airCheck, AsyncEditSession session) {
        if (cells == null || denseCount == 0 || !blocks.isEmpty() || cellData != null
                || session == null || session.hasWriteTransform() || session.hasWriteFilter()
                || !session.isChunkBatching()) {
            return -1;
        }
        int[] globalIds = new int[paletteSize];
        boolean[] skip = new boolean[paletteSize];
        for (int p = 0; p < paletteSize; p++) {
            Block b = palette[p];
            if (b == null || (ignoreAir && airCheck != null && airCheck.test(b))) {
                skip[p] = true;
            } else {
                globalIds[p] = GlobalBlockPalette.getOrCreateId(b);
            }
        }

        int x0 = sx, y0 = sy, z0 = sz, x1 = sx + w - 1, y1 = sy + h - 1, z1 = sz + d - 1;
        long[] colPos = new long[Math.max(4096, ((y1 >> 4) - (y0 >> 4) + 1) * 512)];
        int[] colIds = new int[colPos.length];
        List<BatchOperation> colBatches = new ArrayList<>();
        int placed = 0;

        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            int xa = Math.max(x0, cx << 4), xb = Math.min(x1, (cx << 4) + 15);
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                int za = Math.max(z0, cz << 4), zb = Math.min(z1, (cz << 4) + 15);
                boolean fullXZ = (xb - xa == 15) && (zb - za == 15);
                colBatches.clear();
                int colCount = 0;
                boolean hasPendingBox = false;
                int boxMinY = 0, boxMaxY = 0;
                Block boxBlock = null;

                for (int cy = y0 >> 4; cy <= y1 >> 4; cy++) {
                    int ya = Math.max(y0, cy << 4), yb = Math.min(y1, (cy << 4) + 15);
                    boolean fullSection = fullXZ && (yb - ya == 15);
                    int needed = colCount + 4096;
                    if (needed > colPos.length) {
                        int grown = Math.max(colPos.length * 2, needed);
                        colPos = Arrays.copyOf(colPos, grown);
                        colIds = Arrays.copyOf(colIds, grown);
                    }
                    int secCount = 0;
                    int firstGid = 0;
                    Block firstBlock = null;
                    boolean allUniform = true;

                    for (int y = ya; y <= yb; y++) {
                        int yBase = (y - sy) * d;
                        for (int z = za; z <= zb; z++) {
                            int row = (yBase + (z - sz)) * w - sx;
                            for (int x = xa; x <= xb; x++) {
                                int id = cells[row + x];
                                if (id < 0 || skip[id]) continue;
                                int gid = globalIds[id];
                                if (secCount == 0) {
                                    firstGid = gid;
                                    firstBlock = palette[id];
                                } else if (allUniform && gid != firstGid) {
                                    allUniform = false;
                                }
                                colPos[colCount + secCount] = PackedPos.pack(x, y, z);
                                colIds[colCount + secCount] = gid;
                                secCount++;
                            }
                        }
                    }

                    placed += secCount;
                    if (secCount == 0) {
                        continue;
                    }
                    if (fullSection && allUniform && secCount == 4096) {
                        boolean sameBox = hasPendingBox && BulkBlockWriter.sameBlock(boxBlock, firstBlock);
                        if (sameBox && boxMaxY + 1 == ya && (yb - boxMinY + 1) <= 32) {
                            boxMaxY = yb;
                        } else {
                            if (hasPendingBox) {
                                colBatches.add(session.createBoxBatch(xa, boxMinY, za, xb, boxMaxY, zb, boxBlock));
                            }
                            hasPendingBox = true;
                            boxMinY = ya;
                            boxMaxY = yb;
                            boxBlock = firstBlock;
                        }
                    } else {
                        colCount += secCount;
                    }
                }

                if (hasPendingBox) {
                    colBatches.add(session.createBoxBatch(xa, boxMinY, za, xb, boxMaxY, zb, boxBlock));
                }
                if (colCount > 0) {
                    colBatches.add(session.createPackedBatch(
                        cx, cz, Arrays.copyOf(colPos, colCount), Arrays.copyOf(colIds, colCount)));
                }
                if (!colBatches.isEmpty()) {
                    session.submitPreDecidedBatches(colBatches);
                }
            }
        }
        return placed;
    }

    /**
     * Every cell, at its position plus ({@code sx}, {@code sy}, {@code sz}): the dense box one 16x16x16 section of
     * the target at a time (so a paste hands each section's cells to the writer together), then the sparse cells.
     */
    public void forEachBySection(int sx, int sy, int sz, CellVisitor out) {
        if (cells != null && denseCount > 0) {
            int x0 = sx, y0 = sy, z0 = sz, x1 = sx + w - 1, y1 = sy + h - 1, z1 = sz + d - 1;
            for (int cy = y0 >> 4; cy <= y1 >> 4; cy++) {
                int ya = Math.max(y0, cy << 4), yb = Math.min(y1, (cy << 4) + 15);
                for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                    int za = Math.max(z0, cz << 4), zb = Math.min(z1, (cz << 4) + 15);
                    for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
                        int xa = Math.max(x0, cx << 4), xb = Math.min(x1, (cx << 4) + 15);
                        for (int y = ya; y <= yb; y++) {
                            for (int z = za; z <= zb; z++) {
                                int row = ((y - sy) * d + (z - sz)) * w - sx;
                                for (int x = xa; x <= xb; x++) {
                                    int i = row + x;
                                    int id = cells[i];
                                    if (id < 0) continue;
                                    out.accept(x, y, z, palette[id], cellData == null ? null : cellData.get(i));
                                }
                            }
                        }
                    }
                }
            }
        }
        for (Map.Entry<BlockPos3i, BlockEntry> e : blocks.entrySet()) {
            BlockPos3i p = e.getKey();
            out.accept(sx + p.getX(), sy + p.getY(), sz + p.getZ(), e.getValue().block(), e.getValue().entityData());
        }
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
