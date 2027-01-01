package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The slope between two points, on a small world of stone with dirt and grass on it. */
class TerrainSlopeTest {

    private static final int LOW = -64, HIGH = 319;
    private final Map<BlockPos3i, Block> world = new HashMap<>();

    /** Grass at {@code groundY}, two dirt under it, stone below. */
    private void land(int x, int z, int groundY) {
        for (int y = groundY - 12; y <= groundY; y++) {
            put(x, y, z, y == groundY ? "grass_block" : y >= groundY - 2 ? "dirt" : "stone");
        }
    }

    private void put(int x, int y, int z, String id) {
        world.put(BlockPos3i.of(x, y, z), new SimpleBlock("minecraft:" + id));
    }

    private String at(int x, int y, int z) {
        Block b = world.get(BlockPos3i.of(x, y, z));
        return b == null ? "air" : b.getId().substring("minecraft:".length());
    }

    private int groundAt(int x, int z) {
        return GroundColumn.below((a, b, c) -> world.get(BlockPos3i.of(a, b, c)), x, 200, z, LOW);
    }

    private int slope(BlockPos3i from, BlockPos3i to, int width, TerrainSlope.Options options) {
        List<TerrainSlope.Write> writes = TerrainSlope.plan(from, to, width, options,
            (x, y, z) -> world.get(BlockPos3i.of(x, y, z)), LOW, HIGH, 100_000);
        for (TerrainSlope.Write w : writes) {
            Block b = w.surface ? options.surface.at(w.pos) : w.block;
            if (b == null) world.remove(w.pos);
            else world.put(w.pos, b);
        }
        return writes.size();
    }

    private static TerrainSlope.Options with(double sides) {
        TerrainSlope.Options o = new TerrainSlope.Options();
        o.sides = sides;
        return o;
    }

    private static void surface(TerrainSlope.Options o, String id) {
        o.surface = pos -> new SimpleBlock("minecraft:" + id);
    }

    /** Level ground at y = 64, and from x = 10 on a plateau at 74. */
    @BeforeEach
    void stepInTheLand() {
        for (int x = -20; x <= 40; x++) for (int z = -20; z <= 20; z++) land(x, z, x < 10 ? 64 : 74);
    }

    @Test
    void joinsTheTwoPointsAndKeepsGrassOnTop() {
        slope(BlockPos3i.of(0, 64, 0), BlockPos3i.of(20, 74, 0), 3, with(0));
        for (int x = 0; x <= 20; x++) {
            int want = (int) Math.floor(64 + x / 2.0 + 0.5);
            for (int z = -1; z <= 1; z++) {
                assertEquals(want, groundAt(x, z), "height at x " + x);
                assertEquals("grass_block", at(x, want, z));
                assertEquals("dirt", at(x, want - 1, z), "no grass buried at x " + x);
            }
        }
        assertEquals("air", at(5, 65, 2), "upright sides touch nothing beside the slope");
        assertEquals(74, groundAt(12, 2));
    }

    @Test
    void banksFallAndRiseAtTheGivenSlantUntilTheyMeetTheGround() {
        slope(BlockPos3i.of(0, 64, 0), BlockPos3i.of(20, 74, 0), 3, with(1));
        // at x = 8 the surface is at 68: four above the ground beside it
        assertEquals(68, groundAt(8, 1));
        assertEquals(67, groundAt(8, 2));
        assertEquals(66, groundAt(8, 3));
        assertEquals(64, groundAt(8, 5));
        assertEquals(64, groundAt(8, 6));
        // at x = 14 it is at 71, three under the plateau
        assertEquals(71, groundAt(14, 1));
        assertEquals(72, groundAt(14, 2));
        assertEquals(74, groundAt(14, 4));
        assertEquals("grass_block", at(14, 72, 2));
    }

    @Test
    void fillAndCutCanEachBeLeftOut() {
        TerrainSlope.Options noCut = with(0);
        noCut.cut = false;
        slope(BlockPos3i.of(0, 64, 0), BlockPos3i.of(20, 74, 0), 1, noCut);
        assertEquals(68, groundAt(8, 0));
        assertEquals(74, groundAt(14, 0), "what stands above stays");

        stepInTheLandAgain();
        TerrainSlope.Options noFill = with(0);
        noFill.fill = false;
        slope(BlockPos3i.of(0, 64, 0), BlockPos3i.of(20, 74, 0), 1, noFill);
        assertEquals(64, groundAt(8, 0), "what lies below stays");
        assertEquals(71, groundAt(14, 0));
    }

    private void stepInTheLandAgain() {
        world.clear();
        stepInTheLand();
    }

    @Test
    void aGivenSurfaceCoversTheSlopeOnly() {
        TerrainSlope.Options o = with(1);
        surface(o, "stone_bricks");
        slope(BlockPos3i.of(0, 64, 0), BlockPos3i.of(20, 74, 0), 3, o);
        assertEquals("stone_bricks", at(0, 64, 0), "also where the height was right");
        assertEquals("stone_bricks", at(8, 68, 1));
        assertEquals("dirt", at(8, 67, 1));
        assertEquals("grass_block", at(8, 67, 2), "the bank keeps the ground's own");
    }

    @Test
    void slabsAndStairsOnlyWhenAskedFor() {
        TerrainSlope.Options o = with(0);
        surface(o, "stone_bricks");
        o.smooth = true;
        slope(BlockPos3i.of(0, 64, 0), BlockPos3i.of(20, 74, 0), 1, o);
        assertEquals("stone_bricks", at(0, 64, 0));
        assertEquals("stone_bricks_slab", at(1, 65, 0), "half a block up");
        assertEquals("stone_bricks", at(2, 65, 0));
        assertEquals("dirt", at(1, 64, 0), "no grass under the slab");
        stepInTheLandAgain();
        slope(BlockPos3i.of(4, 64, 0), BlockPos3i.of(14, 74, 0), 1, o);
        assertEquals("stone_bricks_stairs", at(8, 68, 0), "one up per block");
        assertEquals("east", world.get(BlockPos3i.of(8, 68, 0)).getProperties().get("facing"));
    }

    @Test
    void aTreeOnTheWayIsNotGround() {
        for (int y = 65; y <= 70; y++) put(5, y, 0, "oak_log");
        for (int y = 69; y <= 72; y++) put(6, y, 0, "oak_leaves");
        slope(BlockPos3i.of(0, 64, 0), BlockPos3i.of(20, 74, 0), 1, with(0));
        assertEquals(67, groundAt(5, 0), "the column was filled from the soil, not cut from the trunk");
        assertEquals("grass_block", at(5, 67, 0));
        assertEquals("air", at(5, 68, 0), "no trunk left standing on the slope");
    }

    @Test
    void aCaveCeilingIsNotCutThroughToTheSky() {
        world.clear();
        for (int x = -5; x <= 15; x++) {
            for (int z = -5; z <= 5; z++) {
                for (int y = 20; y <= 60; y++) if (y <= 30 || y >= 45) put(x, y, z, "stone");
            }
        }
        slope(BlockPos3i.of(0, 30, 0), BlockPos3i.of(8, 34, 0), 1, with(0));
        assertEquals("stone", at(4, 32, 0));
        assertEquals("stone", at(4, 45, 0));
        assertEquals("stone", at(4, 60, 0));
    }

    @Test
    void overNothingOnlyTheSurfaceIsLaid() {
        world.clear();
        land(0, 0, 64);
        slope(BlockPos3i.of(0, 64, 0), BlockPos3i.of(10, 64, 0), 1, with(1));
        assertEquals("grass_block", at(6, 64, 0));
        assertEquals("air", at(6, 63, 0));
        assertEquals("air", at(6, 64, 1));
    }

    @Test
    void widthIsCountedInColumns() {
        for (int width = 1; width <= 6; width++) {
            SlopePlane plane = new SlopePlane(BlockPos3i.of(0, 0, 0), BlockPos3i.of(9, 0, 0), width);
            int across = 0, along = 0;
            for (int z = -10; z <= 10; z++) if (plane.beyond(4, z) == 0) across++;
            for (int x = -10; x <= 20; x++) if (plane.beyond(x, 0) == 0) along++;
            assertEquals(width, across);
            assertEquals(10, along, "both points' columns and those between");
        }
    }

    @Test
    void tooLargeIsRefusedAsAWhole() {
        assertNull(TerrainSlope.plan(BlockPos3i.of(0, 64, 0), BlockPos3i.of(20, 74, 0), 9, with(1),
            (x, y, z) -> world.get(BlockPos3i.of(x, y, z)), LOW, HIGH, 50));
        assertFalse(world.isEmpty());
        assertTrue(slope(BlockPos3i.of(0, 64, 0), BlockPos3i.of(20, 74, 0), 9, with(1)) > 50);
    }
}
