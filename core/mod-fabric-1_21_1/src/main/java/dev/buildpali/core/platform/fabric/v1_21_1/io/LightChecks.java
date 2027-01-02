package dev.buildpali.core.platform.fabric.v1_21_1.io;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Per-chunk lighting check buffer for bulk placement: collects sky boxes, roof/open cells, block-light cells, and
 * emptied sections without allocating per cell.
 */
final class LightChecks {

    static final long[] EMPTY = new long[0];

    long[] skyBoxes = EMPTY;
    int boxSize;

    /** Whether any check here comes from something other than an opaque roof placed into air. */
    boolean notRoof;

    long[] skyPositions = EMPTY;
    int skySize;
    long[] blockPositions = EMPTY;
    int blockSize;
    boolean sharedSkyBlock = true;

    /** Columns (0-15 in the chunk) whose change needs a bulk relight; none while the maximums are negative. */
    int relitMinX = 16;
    int relitMinZ = 16;
    int relitMaxX = -1;
    int relitMaxZ = -1;

    /** Sections that became empty, sent with the checks. */
    WorldChunk[] emptiedChunks = new WorldChunk[8];
    int[] emptiedIndex = new int[8];
    long[] emptiedKey = new long[8];
    int emptiedCount;

    /** Cells that got an opaque, unlit block: their sky light can only go to 0 (see {@code SkyShadowPrezero}). */
    long[] roofPositions = EMPTY;
    int roofSize;

    /** Cells where an opaque, unlit block gave way to a clear, unlit one: lit from the sky or from beside. */
    long[] openPositions = EMPTY;
    int openSize;

    /** Six disjoint faces for a non-roof uniform box (e.g. removing an opaque box to air). */
    void addNonRoofSkyShell(int x0, int y0, int z0, int x1, int y1, int z1) {
        notRoof = true;
        addSkyShell(x0, y0, z0, x1, y1, z1);
    }

    /** Six disjoint faces for an opaque box replacing uniformly lit air. The caps cover every column. */
    void addSkyShell(int x0, int y0, int z0, int x1, int y1, int z1) {
        addRoofBox(BlockPos.asLong(x0, y0, z0), BlockPos.asLong(x1, y0, z1));
        addRoofBox(BlockPos.asLong(x0, y1, z0), BlockPos.asLong(x1, y1, z1));
        addRoofBox(BlockPos.asLong(x0, y0 + 1, z0), BlockPos.asLong(x1, y1 - 1, z0));
        addRoofBox(BlockPos.asLong(x0, y0 + 1, z1), BlockPos.asLong(x1, y1 - 1, z1));
        addRoofBox(BlockPos.asLong(x0, y0 + 1, z0 + 1), BlockPos.asLong(x0, y1 - 1, z1 - 1));
        addRoofBox(BlockPos.asLong(x1, y0 + 1, z0 + 1), BlockPos.asLong(x1, y1 - 1, z1 - 1));
    }

    void addSkyBox(long lo, long hi) {
        notRoof = true;
        addRoofBox(lo, hi);
    }

    /** A face of an opaque box placed into lit air, in a chunk marked with {@link VanillaBulkRelighter#markRoofChunk}. */
    void addRoofBox(long lo, long hi) {
        if (boxSize == skyBoxes.length) skyBoxes = Arrays.copyOf(skyBoxes, Math.max(8, boxSize * 2));
        skyBoxes[boxSize++] = lo;
        skyBoxes[boxSize++] = hi;
    }

    void clearRelit() {
        relitMinX = 16;
        relitMinZ = 16;
        relitMaxX = -1;
        relitMaxZ = -1;
    }

    void relight(int minX, int minZ, int maxX, int maxZ) {
        relitMinX = Math.min(relitMinX, minX);
        relitMinZ = Math.min(relitMinZ, minZ);
        relitMaxX = Math.max(relitMaxX, maxX);
        relitMaxZ = Math.max(relitMaxZ, maxZ);
    }

    void relightAll() {
        relight(0, 0, 15, 15);
    }

    /** Adds the columns of a section's changed cells. Reads only columns that would widen the area known so far. */
    void relightChanged(FabricBulkPlacementHelper.ChangedCell changed) {
        for (int x = 0; x < relitMinX; x++) if (anyInX(changed, x)) relitMinX = x;
        for (int x = 15; x > relitMaxX; x--) if (anyInX(changed, x)) relitMaxX = x;
        for (int z = 0; z < relitMinZ; z++) if (anyInZ(changed, z)) relitMinZ = z;
        for (int z = 15; z > relitMaxZ; z--) if (anyInZ(changed, z)) relitMaxZ = z;
    }

    private static boolean anyInX(FabricBulkPlacementHelper.ChangedCell changed, int x) {
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) if (changed.test(x, y, z)) return true;
        return false;
    }

    private static boolean anyInZ(FabricBulkPlacementHelper.ChangedCell changed, int z) {
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (changed.test(x, y, z)) return true;
        return false;
    }

    void add(long pos) {
        if (sharedSkyBlock) {
            notRoof = true;
            if (skySize == skyPositions.length) skyPositions = Arrays.copyOf(skyPositions, Math.max(256, skySize * 2));
            skyPositions[skySize++] = pos;
            return;
        }
        addSkyOnly(pos);
        addBlockOnly(pos);
    }

    private void splitShared() {
        if (!sharedSkyBlock) return;
        sharedSkyBlock = false;
        if (skySize > 0) {
            blockPositions = Arrays.copyOf(skyPositions, skySize);
            blockSize = skySize;
        }
    }

    void addSkyOnly(long pos) {
        splitShared();
        notRoof = true;
        if (skySize == skyPositions.length) skyPositions = Arrays.copyOf(skyPositions, Math.max(256, skySize * 2));
        skyPositions[skySize++] = pos;
    }

    void addRoofCell(long pos, boolean skyOnly) {
        if (roofSize == roofPositions.length) roofPositions = Arrays.copyOf(roofPositions, Math.max(256, roofSize * 2));
        roofPositions[roofSize++] = pos;
        if (!skyOnly) addBlockOnly(pos);
    }

    void addOpenCell(long pos, boolean skyOnly) {
        notRoof = true;
        if (openSize == openPositions.length) openPositions = Arrays.copyOf(openPositions, Math.max(256, openSize * 2));
        openPositions[openSize++] = pos;
        if (!skyOnly) addBlockOnly(pos);
    }

    void addBlockOnly(long pos) {
        splitShared();
        notRoof = true;
        if (blockSize == blockPositions.length) blockPositions = Arrays.copyOf(blockPositions, Math.max(256, blockSize * 2));
        blockPositions[blockSize++] = pos;
    }

    void emptied(WorldChunk chunk, int sectionIndex, long sectionKey) {
        notRoof = true;
        for (int k = 0; k < emptiedCount; k++) if (emptiedKey[k] == sectionKey) return;
        if (emptiedCount == emptiedKey.length) {
            emptiedChunks = Arrays.copyOf(emptiedChunks, emptiedCount * 2);
            emptiedIndex = Arrays.copyOf(emptiedIndex, emptiedCount * 2);
            emptiedKey = Arrays.copyOf(emptiedKey, emptiedCount * 2);
        }
        emptiedChunks[emptiedCount] = chunk;
        emptiedIndex[emptiedCount] = sectionIndex;
        emptiedKey[emptiedCount++] = sectionKey;
    }

    static void checkCombinedLight(LightingProvider light, BlockPos.Mutable pos, long[] boxes, int size,
                                   long[] skyPositions, long[] blockPositions) {
        if (size > 0) checkSkyBoxes(boxes, size, pos, light::checkBlock);
        for (long p : skyPositions) light.checkBlock(pos.set(p));
        if (blockPositions.length > 0 && !Arrays.equals(skyPositions, blockPositions)) {
            for (long p : blockPositions) light.checkBlock(pos.set(p));
        }
    }

    /** How many cells the boxes hold. */
    static int cellCount(long[] boxes, int size) {
        int cells = 0;
        for (int i = 0; i < size; i += 2) {
            long lo = boxes[i], hi = boxes[i + 1];
            cells += (BlockPos.unpackLongX(hi) - BlockPos.unpackLongX(lo) + 1) * (BlockPos.unpackLongY(hi) - BlockPos.unpackLongY(lo) + 1)
                * (BlockPos.unpackLongZ(hi) - BlockPos.unpackLongZ(lo) + 1);
        }
        return cells;
    }

    /** Expands uniform cuboids without retaining a long per cell in the light worker's queue. */
    static void checkSkyBoxes(long[] boxes, int size, BlockPos.Mutable m, Consumer<BlockPos> check) {
        for (int i = 0; i < size; i += 2) {
            long lo = boxes[i], hi = boxes[i + 1];
            for (int y = BlockPos.unpackLongY(lo); y <= BlockPos.unpackLongY(hi); y++) {
                for (int z = BlockPos.unpackLongZ(lo); z <= BlockPos.unpackLongZ(hi); z++) {
                    for (int x = BlockPos.unpackLongX(lo); x <= BlockPos.unpackLongX(hi); x++) {
                        check.accept(m.set(x, y, z));
                    }
                }
            }
        }
    }
}
