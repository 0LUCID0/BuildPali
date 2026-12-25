package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.util.collection.PaletteStorage;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.Palette;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.poi.PointOfInterestTypes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * Builds mixed-pattern 16x16x16 {@code PalettedContainer} sections off the server thread and validates section runs
 * for atomic server-thread swapping.
 */
final class FabricMixedSectionBuilder {

    private static final int SECTION_SIZE = 4096;
    private static final int PARTIAL_MIN_CELLS = 512;

    private FabricMixedSectionBuilder() {}

    static final class PreparedSection {
        final int startIndex;
        final int runLen;
        final int sectionX;
        final int sectionY;
        final int sectionZ;
        final PalettedContainer<BlockState> container;
        final Block[] afterPalette;
        final short[] afterIndices;
        final BlockState[] afterStates;
        final boolean hasPoi;
        final int[] frequencies;
        final ChunkSection expectedLiveSection;
        final long expectedSectionVersion;

        PreparedSection(int startIndex, int runLen, int sectionX, int sectionY, int sectionZ,
                        PalettedContainer<BlockState> container,
                        Block[] afterPalette, short[] afterIndices, BlockState[] afterStates,
                        boolean hasPoi, int[] frequencies,
                        ChunkSection expectedLiveSection, long expectedSectionVersion) {
            this.startIndex = startIndex;
            this.runLen = runLen;
            this.sectionX = sectionX;
            this.sectionY = sectionY;
            this.sectionZ = sectionZ;
            this.container = container;
            this.afterPalette = afterPalette;
            this.afterIndices = afterIndices;
            this.afterStates = afterStates;
            this.hasPoi = hasPoi;
            this.frequencies = frequencies;
            this.expectedLiveSection = expectedLiveSection;
            this.expectedSectionVersion = expectedSectionVersion;
        }
    }

    static final class PreparedBatch {
        private final List<PreparedSection> sections;

        PreparedBatch(List<PreparedSection> sections) {
            this.sections = sections;
        }

        PreparedSection at(int startIndex) {
            for (int i = 0; i < sections.size(); i++) {
                PreparedSection s = sections.get(i);
                if (s.startIndex == startIndex) {
                    return s;
                }
            }
            return null;
        }
    }

    static boolean isFullMixedSectionRun(long[] positions, int[] ids, int from, int to, long[] cellsScratch) {
        if (to - from < SECTION_SIZE) {
            return false;
        }
        long section = positions[from] & PackedPos.SECTION_MASK;
        int firstId = ids[from];
        boolean multiple = false;
        Arrays.fill(cellsScratch, 0L);
        for (int k = from, end = from + SECTION_SIZE; k < end; k++) {
            long p = positions[k];
            if ((p & PackedPos.SECTION_MASK) != section) {
                return false;
            }
            if (ids[k] != firstId) {
                multiple = true;
            }
            int local = (int) (((p >>> 30) & 0xF00) | ((p & 15) << 4) | ((p >>> 12) & 15));
            long bit = 1L << local;
            if ((cellsScratch[local >>> 6] & bit) != 0) {
                return false;
            }
            cellsScratch[local >>> 6] |= bit;
        }
        return multiple;
    }

    static PreparedBatch prepareOffThread(long[] positions, int[] ids, Block[] palette,
                                        int from, int to, FabricChunkAccessHelper chunkHelper) {
        if (to - from < PARTIAL_MIN_CELLS || palette == null) {
            return null;
        }
        long[] cellsScratch = new long[64];
        List<PreparedSection> prepared = null;
        for (int i = from; i < to; ) {
            long sec = positions[i] & PackedPos.SECTION_MASK;
            int runEnd = i + 1;
            while (runEnd < to && (positions[runEnd] & PackedPos.SECTION_MASK) == sec) {
                runEnd++;
            }
            int runLen = runEnd - i;
            PreparedSection built = null;
            if (runLen >= SECTION_SIZE && isFullMixedSectionRun(positions, ids, i, runEnd, cellsScratch)) {
                built = buildSection(positions, ids, palette, i, chunkHelper);
            } else if (runLen >= PARTIAL_MIN_CELLS && chunkHelper != null) {
                built = buildPartialSection(positions, ids, palette, i, runEnd, chunkHelper);
            }
            if (built != null) {
                if (prepared == null) {
                    prepared = new ArrayList<>(2);
                }
                prepared.add(built);
            }
            i = runEnd;
        }
        return prepared == null ? null : new PreparedBatch(prepared);
    }

    private static PreparedSection buildSection(long[] positions, int[] ids, Block[] globalPalette,
                                              int startIndex, FabricChunkAccessHelper chunkHelper) {
        long firstPos = positions[startIndex];
        int bx = PackedPos.unpackX(firstPos) & ~15;
        int by = PackedPos.unpackY(firstPos) & ~15;
        int bz = PackedPos.unpackZ(firstPos) & ~15;
        int sx = bx >> 4, sy = by >> 4, sz = bz >> 4;

        Block[] localBlocks = new Block[16];
        BlockState[] localStates = new BlockState[16];
        int palSize = 0;
        int[] frequencies = new int[localBlocks.length];
        IdentityHashMap<Block, Integer> localMap = null;
        int globalLen = globalPalette.length;
        int[] gidToLid = globalLen <= 512 ? new int[globalLen] : null;
        if (gidToLid != null) {
            Arrays.fill(gidToLid, -1);
        }
        short[] yzxIndices = new short[SECTION_SIZE];
        BlockPos3i origin = new BlockPos3i(bx, by, bz);

        for (int k = startIndex, end = startIndex + SECTION_SIZE; k < end; k++) {
            int gid = ids[k];
            if (gid < 0 || gid >= globalLen) {
                return null;
            }
            int lid = gidToLid != null ? gidToLid[gid] : -1;
            if (lid < 0) {
                Block b = globalPalette[gid];
                if (b == null) {
                    return null;
                }
                if (localMap != null) {
                    Integer found = localMap.get(b);
                    if (found != null) lid = found;
                } else {
                    for (int j = 0; j < palSize; j++) {
                        if (localBlocks[j] == b) {
                            lid = j;
                            break;
                        }
                    }
                }
                if (lid < 0) {
                    if (FabricBlockStates.hasBlockEntityData(b)) {
                        return null;
                    }
                    BlockState cached = FabricWorldAccess.STATE_OF_BLOCK.get(b);
                    BlockState st = cached != null ? cached : FabricWorldAccess.stateOf(b, origin);
                    if (st.hasBlockEntity()) {
                        return null;
                    }
                    if (cached == null) {
                        FabricWorldAccess.cacheBlockState(b, st);
                    }
                    if (palSize == localBlocks.length) {
                        localBlocks = Arrays.copyOf(localBlocks, palSize * 2);
                        localStates = Arrays.copyOf(localStates, palSize * 2);
                        frequencies = Arrays.copyOf(frequencies, palSize * 2);
                    }
                    if (localMap == null && palSize == 16) {
                        localMap = new IdentityHashMap<>(32);
                        for (int j = 0; j < palSize; j++) {
                            localMap.put(localBlocks[j], j);
                        }
                    }
                    lid = palSize++;
                    localBlocks[lid] = b;
                    localStates[lid] = st;
                    if (localMap != null) {
                        localMap.put(b, lid);
                    }
                }
                if (gidToLid != null) {
                    gidToLid[gid] = lid;
                }
            }
            frequencies[lid]++;
            long p = positions[k];
            int lx = PackedPos.unpackX(p) & 15;
            int ly = PackedPos.unpackY(p) & 15;
            int lz = PackedPos.unpackZ(p) & 15;
            yzxIndices[(ly << 8) | (lz << 4) | lx] = (short) lid;
        }

        if (palSize <= 1) {
            return null;
        }
        Block[] afterPalette = Arrays.copyOf(localBlocks, palSize);
        BlockState[] afterStates = Arrays.copyOf(localStates, palSize);
        boolean hasPoi = false;
        int mostCommon = 0;
        for (int k = 0; k < palSize; k++) {
            hasPoi |= PointOfInterestTypes.isPointOfInterest(afterStates[k]);
            if (frequencies[k] > frequencies[mostCommon]) mostCommon = k;
        }
        BlockState initState = afterStates[mostCommon];
        PalettedContainer<BlockState> container = new PalettedContainer<>(
            net.minecraft.block.Block.STATE_IDS, initState, PalettedContainer.PaletteProvider.BLOCK_STATE);
        if (palSize <= 256) {
            int[] palIdOfLid = new int[palSize];
            Arrays.fill(palIdOfLid, -1);
            palIdOfLid[mostCommon] = 0;
            PaletteStorage storage = null;
            int idx = 0;
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        int lid = yzxIndices[idx] & 0xFFFF;
                        int pid = palIdOfLid[lid];
                        if (pid >= 0 && storage != null) {
                            if (pid != 0) storage.set(idx, pid);
                        } else {
                            BlockState st = afterStates[lid];
                            if (st != initState) {
                                container.swapUnsafe(lx, ly, lz, st);
                                Palette<BlockState> pal = container.data.palette();
                                int newSize = pal.getSize();
                                if (newSize <= 256) {
                                    Arrays.fill(palIdOfLid, -1);
                                    storage = container.data.storage();
                                    for (int i = 0; i < newSize; i++) {
                                        BlockState p = pal.get(i);
                                        for (int j = 0; j < palSize; j++) {
                                            if (palIdOfLid[j] < 0 && afterStates[j] == p) {
                                                palIdOfLid[j] = i;
                                            }
                                        }
                                    }
                                    if (palIdOfLid[mostCommon] != 0) {
                                        // Non-zero init index means storage needs explicit init writes; fall back safely.
                                        storage = null;
                                    }
                                } else {
                                    storage = null;
                                }
                            }
                        }
                        idx++;
                    }
                }
            }
        } else {
            int idx = 0;
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        BlockState st = afterStates[yzxIndices[idx++] & 0xFFFF];
                        if (st != initState) {
                            container.swapUnsafe(lx, ly, lz, st);
                        }
                    }
                }
            }
        }

        ChunkSection expectedSection = null;
        long expectedVersion = -1L;
        ChunkCopy copy = chunkHelper != null ? chunkHelper.peekCachedCopy(sx, sz) : null;
        if (copy != null && copy.liveSections() != null) {
            int si = sy - copy.bottomSection();
            if (si >= 0 && si < copy.liveSections().length) {
                expectedSection = copy.liveSections()[si];
                expectedVersion = copy.sectionVersions()[si];
            }
        }

        return new PreparedSection(
            startIndex, SECTION_SIZE, sx, sy, sz, container,
            afterPalette, yzxIndices, afterStates,
            hasPoi, frequencies,
            expectedSection, expectedVersion);
    }

    /**
     * Merges a partial section run (at least {@link #PARTIAL_MIN_CELLS} cells) into a copy of the cached section
     * snapshot off the server thread so the server thread swaps the finished container atomically when unchanged.
     */
    private static PreparedSection buildPartialSection(long[] positions, int[] ids, Block[] globalPalette,
                                                       int startIndex, int runEnd,
                                                       FabricChunkAccessHelper chunkHelper) {
        long firstPos = positions[startIndex];
        int bx = PackedPos.unpackX(firstPos) & ~15;
        int by = PackedPos.unpackY(firstPos) & ~15;
        int bz = PackedPos.unpackZ(firstPos) & ~15;
        int sx = bx >> 4, sy = by >> 4, sz = bz >> 4;

        ChunkCopy copy = chunkHelper.peekCachedCopy(sx, sz);
        if (copy == null || copy.liveSections() == null) return null;
        int si = sy - copy.bottomSection();
        if (si < 0 || si >= copy.sections().size() || si >= copy.liveSections().length) return null;
        PalettedContainer<BlockState> baseContainer = copy.sections().get(si);
        if (baseContainer == null) return null;
        ChunkSection expectedSection = copy.liveSections()[si];
        long expectedVersion = copy.sectionVersions()[si];

        Block[] localBlocks = new Block[16];
        BlockState[] localStates = new BlockState[16];
        int[] frequencies = new int[16];
        int palSize = 0;
        IdentityHashMap<BlockState, Integer> stateMap = null;
        short[] yzxIndices = new short[SECTION_SIZE];

        int idx = 0;
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++, idx++) {
                    BlockState st = baseContainer.get(lx, ly, lz);
                    if (st.hasBlockEntity()) return null;
                    int lid = -1;
                    if (stateMap != null) {
                        Integer found = stateMap.get(st);
                        if (found != null) lid = found;
                    } else {
                        for (int j = 0; j < palSize; j++) {
                            if (localStates[j] == st) {
                                lid = j;
                                break;
                            }
                        }
                    }
                    if (lid < 0) {
                        if (palSize == localStates.length) {
                            int newCap = palSize * 2;
                            localBlocks = Arrays.copyOf(localBlocks, newCap);
                            localStates = Arrays.copyOf(localStates, newCap);
                            frequencies = Arrays.copyOf(frequencies, newCap);
                        }
                        if (stateMap == null && palSize == 16) {
                            stateMap = new IdentityHashMap<>(32);
                            for (int j = 0; j < palSize; j++) stateMap.put(localStates[j], j);
                        }
                        Block blk = FabricWorldAccess.BLOCK_OF_STATE.computeIfAbsent(st, FabricWorldAccess::blockOf);
                        lid = palSize++;
                        localBlocks[lid] = blk;
                        localStates[lid] = st;
                        if (stateMap != null) stateMap.put(st, lid);
                    }
                    yzxIndices[idx] = (short) lid;
                    frequencies[lid]++;
                }
            }
        }

        BlockPos3i origin = new BlockPos3i(bx, by, bz);
        IdentityHashMap<Block, Integer> blockMap = null;
        int changedEstimate = 0;
        for (int k = startIndex; k < runEnd; k++) {
            int gid = ids[k];
            Block b = gid >= 0 && gid < globalPalette.length ? globalPalette[gid] : null;
            if (b == null) return null;
            long pos = positions[k];
            int slot = ((PackedPos.unpackY(pos) & 15) << 8)
                | ((PackedPos.unpackZ(pos) & 15) << 4)
                | (PackedPos.unpackX(pos) & 15);
            int prevLid = yzxIndices[slot] & 0xFFFF;
            if (localBlocks[prevLid] == b) continue;

            int lid = -1;
            if (blockMap != null) {
                Integer found = blockMap.get(b);
                if (found != null) lid = found;
            } else {
                for (int j = 0; j < palSize; j++) {
                    if (localBlocks[j] == b) {
                        lid = j;
                        break;
                    }
                }
            }
            if (lid < 0) {
                if (FabricBlockStates.hasBlockEntityData(b)) return null;
                BlockState cached = FabricWorldAccess.STATE_OF_BLOCK.get(b);
                BlockState st = cached != null ? cached : FabricWorldAccess.stateOf(b, origin);
                if (st.hasBlockEntity()) return null;
                if (cached == null) FabricWorldAccess.cacheBlockState(b, st);
                if (palSize == localBlocks.length) {
                    int newCap = palSize * 2;
                    localBlocks = Arrays.copyOf(localBlocks, newCap);
                    localStates = Arrays.copyOf(localStates, newCap);
                    frequencies = Arrays.copyOf(frequencies, newCap);
                }
                if (blockMap == null && palSize == 16) {
                    blockMap = new IdentityHashMap<>(32);
                    for (int j = 0; j < palSize; j++) blockMap.put(localBlocks[j], j);
                }
                lid = palSize++;
                localBlocks[lid] = b;
                localStates[lid] = st;
                if (blockMap != null) blockMap.put(b, lid);
            }
            if (prevLid == lid) continue;
            frequencies[prevLid]--;
            frequencies[lid]++;
            yzxIndices[slot] = (short) lid;
            changedEstimate++;
        }

        if (changedEstimate < PARTIAL_MIN_CELLS) return null;

        Block[] afterPalette = Arrays.copyOf(localBlocks, palSize);
        BlockState[] afterStates = Arrays.copyOf(localStates, palSize);
        boolean hasPoi = false;
        int mostCommon = 0;
        for (int k = 0; k < palSize; k++) {
            if (frequencies[k] > 0) {
                hasPoi |= PointOfInterestTypes.isPointOfInterest(afterStates[k]);
                if (frequencies[k] > frequencies[mostCommon]) mostCommon = k;
            }
        }
        BlockState initState = afterStates[mostCommon];
        PalettedContainer<BlockState> container = new PalettedContainer<>(
            net.minecraft.block.Block.STATE_IDS, initState, PalettedContainer.PaletteProvider.BLOCK_STATE);
        idx = 0;
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    BlockState st = afterStates[yzxIndices[idx++] & 0xFFFF];
                    if (st != initState) {
                        container.swapUnsafe(lx, ly, lz, st);
                    }
                }
            }
        }

        return new PreparedSection(
            startIndex, runEnd - startIndex, sx, sy, sz, container,
            afterPalette, yzxIndices, afterStates,
            hasPoi, frequencies,
            expectedSection, expectedVersion);
    }
}
