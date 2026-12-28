package dev.buildpali.core.platform.fabric.v1_21_1.util;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.ChunkNibbleArray;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link SkyShadowFill}: in a shadow of air and opaque cells it gives every cell the level a plain relaxation
 * gives, and it leaves other blocks and sections beside a gap in the stored light to Vanilla.
 */
class SkyShadowFillTest {

    private static final int W = 48, BOTTOM = 0, TOP = 3, ROOF = 40;

    private final Long2ObjectOpenHashMap<ChunkNibbleArray> light = new Long2ObjectOpenHashMap<>();
    private final byte[][][] kind = new byte[W][64][W];
    private final int[] surface = new int[W * W];
    private final boolean[] zone = new boolean[W * W];
    private final boolean[] known = new boolean[W * W];
    /** Queued increases: position to direction bits. */
    private final Map<Long, Integer> queued = new HashMap<>();

    /** A roofed middle chunk with open ground around it; every section has stored light. */
    private SkyShadowFill fill() {
        Arrays.fill(known, true);
        for (int z = 0; z < W; z++) {
            for (int x = 0; x < W; x++) {
                zone[z * W + x] = inMiddle(x, z);
                surface[z * W + x] = inMiddle(x, z) ? ROOF : 0;
            }
        }
        for (int cx = 0; cx < 3; cx++) {
            for (int cz = 0; cz < 3; cz++) {
                for (int sy = BOTTOM; sy <= TOP; sy++) {
                    // One array for all cells of the middle chunk below the roof: 0, as after zeroing.
                    light.putIfAbsent(ChunkSectionPos.asLong(cx, sy, cz), new ChunkNibbleArray(cx == 1 && cz == 1 ? 0 : 15));
                }
            }
        }
        LongOpenHashSet roofed = new LongOpenHashSet();
        roofed.add(ChunkPos.toLong(1, 1));
        return new SkyShadowFill(0, 0, W, W, BOTTOM, TOP, surface, zone, known, roofed, light::get, light::get,
            this::kinds, sec -> { });
    }

    private static boolean inMiddle(int x, int z) {
        return x >= 16 && x < 32 && z >= 16 && z < 32;
    }

    private byte[] kinds(long sec) {
        byte[] out = new byte[4096];
        int bx = ChunkSectionPos.unpackX(sec) << 4, by = ChunkSectionPos.unpackY(sec) << 4, bz = ChunkSectionPos.unpackZ(sec) << 4;
        for (int i = 0; i < 4096; i++) out[i] = kind[bx + (i & 15)][by + (i >> 8)][bz + (i >> 4 & 15)];
        return out;
    }

    private void allAir() {
        for (byte[][] slice : kind) for (byte[] column : slice) Arrays.fill(column, SkyShadowFill.AIR);
    }

    private int takeAll(SkyShadowFill fill) {
        int taken = 0;
        for (int x = 16; x < 32; x++) {
            for (int z = 16; z < 32; z++) {
                for (int y = 0; y < ROOF; y++) {
                    for (Direction d : Direction.values()) {
                        if (d.getAxis() == Direction.Axis.Y || inMiddle(x + d.getOffsetX(), z + d.getOffsetZ())) continue;
                        if (fill.takeSource(x, y, z, d)) taken++;
                    }
                }
            }
        }
        return taken;
    }

    private void spread(SkyShadowFill fill) {
        fill.spread((pos, level, directions) -> {
            assertEquals(stored(BlockPos.unpackLongX(pos), BlockPos.unpackLongY(pos), BlockPos.unpackLongZ(pos)), level);
            queued.put(pos, directions);
        });
    }

    private int stored(int x, int y, int z) {
        return light.get(ChunkSectionPos.asLong(x >> 4, y >> 4, z >> 4)).get(x & 15, y & 15, z & 15);
    }

    /** Levels of the roofed chunk by repeated relaxation from the lit ring. */
    private int[][][] expected() {
        int[][][] want = new int[W][64][W];
        for (int x = 15; x <= 32; x++) {
            for (int z = 15; z <= 32; z++) {
                for (int y = 0; y < ROOF; y++) if (!inMiddle(x, z) && kind[x][y][z] == SkyShadowFill.AIR) want[x][y][z] = 15;
            }
        }
        for (boolean changed = true; changed; ) {
            changed = false;
            for (int x = 16; x < 32; x++) {
                for (int z = 16; z < 32; z++) {
                    for (int y = 0; y < ROOF; y++) {
                        if (kind[x][y][z] != SkyShadowFill.AIR) continue;
                        int best = Math.max(Math.max(want[x - 1][y][z], want[x + 1][y][z]),
                            Math.max(want[x][y][z - 1], want[x][y][z + 1]));
                        if (y > 0) best = Math.max(best, want[x][y - 1][z]);
                        if (y < ROOF - 1) best = Math.max(best, want[x][y + 1][z]);
                        if (best - 1 > want[x][y][z]) {
                            want[x][y][z] = best - 1;
                            changed = true;
                        }
                    }
                }
            }
        }
        return want;
    }

    @Test
    void airAndOpaqueCellsGetTheLevelsOfARelaxation() {
        for (int seed = 0; seed < 6; seed++) {
            light.clear();
            queued.clear();
            Random random = new Random(seed);
            allAir();
            // From an empty shadow up to a maze.
            for (int x = 16; x < 32; x++) {
                for (int z = 16; z < 32; z++) {
                    for (int y = 0; y < ROOF; y++) if (random.nextInt(10) < seed) kind[x][y][z] = SkyShadowFill.OPAQUE;
                }
            }
            SkyShadowFill fill = fill();
            assertTrue(takeAll(fill) > 0);
            spread(fill);
            int[][][] want = expected();
            for (int x = 16; x < 32; x++) {
                for (int z = 16; z < 32; z++) {
                    // The lowest section has none below it, so it is Vanilla's.
                    for (int y = 16; y < ROOF; y++) {
                        int got = stored(x, y, z);
                        // Light that went round through the lowest section comes from Vanilla later.
                        if (y >= 31) assertEquals(want[x][y][z], got, "seed " + seed + " at " + x + " " + y + " " + z);
                        else assertTrue(got <= want[x][y][z]);
                    }
                    for (int y = 0; y < 16; y++) assertEquals(0, stored(x, y, z));
                }
            }
        }
    }

    @Test
    void aBlockThatDimsLightIsLeftToVanilla() {
        allAir();
        kind[17][30][24] = SkyShadowFill.OTHER;
        SkyShadowFill fill = fill();
        assertTrue(takeAll(fill) > 0);
        spread(fill);
        assertEquals(0, stored(17, 30, 24));
        assertEquals(14, stored(16, 30, 24));
        assertTrue((queued.get(BlockPos.asLong(16, 30, 24)) & 1 << Direction.EAST.ordinal()) != 0);
    }

    @Test
    void sectionsBesideAGapInTheStoredLightAreLeftToVanilla() {
        allAir();
        SkyShadowFill fill = fill();
        light.remove(ChunkSectionPos.asLong(0, 1, 1));
        // Section 2 has a western neighbour whose light would be copied down into the gap.
        assertFalse(fill.takeSource(16, 35, 24, Direction.WEST));
        assertFalse(fill.takeSource(31, 35, 24, Direction.EAST));
    }

    @Test
    void sourcesNeedDirectSkyAndAir() {
        allAir();
        kind[16][30][20] = SkyShadowFill.OTHER;
        SkyShadowFill fill = fill();
        surface[24 * W + 15] = 31;
        assertFalse(fill.takeSource(16, 30, 24, Direction.WEST));
        assertFalse(fill.takeSource(16, 30, 20, Direction.WEST));
        assertFalse(fill.takeSource(16, 30, 22, Direction.UP));
        assertTrue(fill.takeSource(16, 30, 22, Direction.WEST));
    }
}
