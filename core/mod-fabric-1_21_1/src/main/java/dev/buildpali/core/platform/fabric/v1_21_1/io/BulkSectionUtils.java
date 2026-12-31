package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Stateless section-level helpers shared by {@link FabricBulkPlacementHelper}: palette resolution, section equality,
 * local index packing, dirty-bounds tracking, and heightmap/sky-surface bounds queries.
 */
final class BulkSectionUtils {

    private BulkSectionUtils() {}

    static boolean resolvePaletteStates(Block[] palette, BlockState[] statesOut,
                                        boolean[] hasBeOut, BlockPos3i pos) {
        boolean anyBe = false;
        for (int i = 0; i < palette.length; i++) {
            Block b = palette[i];
            if (b == null) {
                statesOut[i] = Blocks.AIR.getDefaultState();
                continue;
            }
            boolean carriesData = FabricBlockStates.hasBlockEntityData(b);
            BlockState cached = carriesData ? null : FabricWorldAccess.STATE_OF_BLOCK.get(b);
            BlockState st = cached != null ? cached : FabricWorldAccess.stateOf(b, pos);
            if (cached == null && !carriesData) {
                FabricWorldAccess.cacheBlockState(b, st);
            }
            statesOut[i] = st;
            boolean be = carriesData || st.hasBlockEntity();
            hasBeOut[i] = be;
            if (be) anyBe = true;
        }
        return anyBe;
    }

    static boolean sectionMatches(ChunkSection live, BlockState[] expectedStates, short[] expectedIndicesOrNull) {
        if (expectedIndicesOrNull == null) {
            BlockState expected = expectedStates[0];
            return !live.hasAny(s -> s != expected);
        }
        int idx = 0;
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    if (live.getBlockState(lx, ly, lz) != expectedStates[expectedIndicesOrNull[idx++] & 0xFFFF]) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    static short packLocal(int lx, int ly, int lz) {
        return (short) ((lx << 8) | (lz << 4) | ly);
    }

    static int[] emptyBounds() {
        return new int[] {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
            Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
    }

    static void expandBounds(int[] bounds, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        if (minX < bounds[0]) bounds[0] = minX;
        if (minY < bounds[1]) bounds[1] = minY;
        if (minZ < bounds[2]) bounds[2] = minZ;
        if (maxX > bounds[3]) bounds[3] = maxX;
        if (maxY > bounds[4]) bounds[4] = maxY;
        if (maxZ > bounds[5]) bounds[5] = maxZ;
    }

    static int minHeightmapY(Heightmap[] heightmaps) {
        int min = Integer.MAX_VALUE;
        for (int h = 0; h < heightmaps.length; h++) {
            Heightmap map = heightmaps[h];
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    int y = map.get(lx, lz);
                    if (y < min) min = y;
                }
            }
        }
        return min;
    }

    static boolean allHeightmapsCount(boolean[] counts) {
        for (int h = 0; h < counts.length; h++) {
            if (!counts[h]) return false;
        }
        return true;
    }

    static int chunkMaxSkySurfaceY(WorldChunk chunk) {
        var sky = chunk.getChunkSkyLight();
        if (sky == null) {
            return Integer.MAX_VALUE;
        }
        int maxSurfaceY = Integer.MIN_VALUE;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int y = sky.get(lx, lz);
                if (y > maxSurfaceY) {
                    maxSurfaceY = y;
                }
            }
        }
        return maxSurfaceY;
    }
}
