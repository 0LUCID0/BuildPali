package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.chunk.ChunkSection;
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

    private FabricMixedSectionBuilder() {}

    static final class PreparedSection {
        final int startIndex;
        final int sectionX;
        final int sectionY;
        final int sectionZ;
        final PalettedContainer<BlockState> container;
        final Block[] afterPalette;
        final short[] afterIndices;
        final BlockState[] afterStates;
        final boolean hasPoi;
        final boolean[] afterPoi;
        final boolean allOpaqueDark;
        final ChunkSection expectedLiveSection;
        final long expectedSectionVersion;

        PreparedSection(int startIndex, int sectionX, int sectionY, int sectionZ,
                        PalettedContainer<BlockState> container,
                        Block[] afterPalette, short[] afterIndices, BlockState[] afterStates,
                        boolean hasPoi, boolean[] afterPoi, boolean allOpaqueDark,
                        ChunkSection expectedLiveSection, long expectedSectionVersion) {
            this.startIndex = startIndex;
            this.sectionX = sectionX;
            this.sectionY = sectionY;
            this.sectionZ = sectionZ;
            this.container = container;
            this.afterPalette = afterPalette;
            this.afterIndices = afterIndices;
            this.afterStates = afterStates;
            this.hasPoi = hasPoi;
            this.afterPoi = afterPoi;
            this.allOpaqueDark = allOpaqueDark;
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
        if (to - from < SECTION_SIZE || palette == null) {
            return null;
        }
        long[] cellsScratch = new long[64];
        List<PreparedSection> prepared = null;
        for (int i = from; i <= to - SECTION_SIZE; ) {
            if (!isFullMixedSectionRun(positions, ids, i, to, cellsScratch)) {
                long sec = positions[i] & PackedPos.SECTION_MASK;
                while (i < to && (positions[i] & PackedPos.SECTION_MASK) == sec) {
                    i++;
                }
                continue;
            }
            PreparedSection sec = buildSection(positions, ids, palette, i, chunkHelper);
            if (sec != null) {
                if (prepared == null) {
                    prepared = new ArrayList<>(2);
                }
                prepared.add(sec);
            }
            i += SECTION_SIZE;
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
        IdentityHashMap<Block, Integer> localMap = null;
        short[] yzxIndices = new short[SECTION_SIZE];
        BlockPos3i origin = new BlockPos3i(bx, by, bz);

        for (int k = startIndex, end = startIndex + SECTION_SIZE; k < end; k++) {
            int gid = ids[k];
            Block b = gid >= 0 && gid < globalPalette.length ? globalPalette[gid] : null;
            if (b == null) {
                return null;
            }
            int lid = -1;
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
                if (FabricBlockStates.blockEntityNbt(b) != null) {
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
        boolean[] afterPoi = new boolean[palSize];
        boolean hasPoi = false;
        boolean allOpaqueDark = true;
        for (int k = 0; k < palSize; k++) {
            BlockState st = afterStates[k];
            boolean poi = PointOfInterestTypes.isPointOfInterest(st);
            afterPoi[k] = poi;
            if (poi) hasPoi = true;
            if (allOpaqueDark && SectionLightPlan.classify(
                    st.getOpacity(EmptyBlockView.INSTANCE, BlockPos.ORIGIN),
                    st.getLuminance(),
                    st.hasSidedTransparency()) != SectionLightPlan.LightKind.OPAQUE_DARK) {
                allOpaqueDark = false;
            }
        }

        BlockState initState = afterStates[0];
        PalettedContainer<BlockState> container = new PalettedContainer<>(
            net.minecraft.block.Block.STATE_IDS, initState, PalettedContainer.PaletteProvider.BLOCK_STATE);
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
            startIndex, sx, sy, sz, container,
            afterPalette, yzxIndices, afterStates,
            hasPoi, afterPoi, allOpaqueDark,
            expectedSection, expectedVersion);
    }
}
