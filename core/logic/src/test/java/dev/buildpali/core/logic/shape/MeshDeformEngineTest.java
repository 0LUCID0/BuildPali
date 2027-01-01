package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for MeshDeformEngine 3D voxel sculpting and heightmap deformation.
 */
class MeshDeformEngineTest {

    @Test
    @DisplayName("INFLATE adds matter around existing solid surface")
    void testInflateAddsBlocks() {
        Map<BlockPos3i, String> world = new HashMap<BlockPos3i, String>();
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    world.put(new BlockPos3i(x, y, z), "minecraft:stone");
                }
            }
        }

        BiFunction<BlockPos3i, String, String> accessor = (pos, def) ->
            world.getOrDefault(pos, "minecraft:air");

        List<MeshDeformEngine.BlockChange> changes = MeshDeformEngine.compute(
            null, accessor, new BlockPos3i(0, 1, 0), 3, 3.0,
            MeshDeformEngine.Op.INFLATE, MeshDeformEngine.Falloff.COSINE,
            "minecraft:clay", 0
        );

        assertFalse(changes.isEmpty(), "Inflate should produce block additions");
        for (MeshDeformEngine.BlockChange c : changes) {
            assertFalse(c.isRemoval(), "Inflate should add blocks, not remove");
            assertEquals("minecraft:clay", c.blockId());
        }
    }

    @Test
    @DisplayName("CARVE removes solid blocks within brush envelope")
    void testCarveRemovesBlocks() {
        Map<BlockPos3i, String> world = new HashMap<BlockPos3i, String>();
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    world.put(new BlockPos3i(x, y, z), "minecraft:stone");
                }
            }
        }

        BiFunction<BlockPos3i, String, String> accessor = (pos, def) ->
            world.getOrDefault(pos, "minecraft:air");

        List<MeshDeformEngine.BlockChange> changes = MeshDeformEngine.compute(
            null, accessor, new BlockPos3i(0, 0, 0), 2, 4.0,
            MeshDeformEngine.Op.CARVE, MeshDeformEngine.Falloff.COSINE,
            "minecraft:stone", 0
        );

        assertFalse(changes.isEmpty(), "Carve should remove blocks");
        for (MeshDeformEngine.BlockChange c : changes) {
            assertTrue(c.isRemoval(), "Carve should output removal blocks");
        }
    }

    @Test
    @DisplayName("SMOOTH rounds protruding corners")
    void testSmoothRoundsProtrusions() {
        Map<BlockPos3i, String> world = new HashMap<BlockPos3i, String>();
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                world.put(new BlockPos3i(x, 0, z), "minecraft:stone");
            }
        }
        world.put(new BlockPos3i(0, 1, 0), "minecraft:stone");

        BiFunction<BlockPos3i, String, String> accessor = (pos, def) ->
            world.getOrDefault(pos, "minecraft:air");

        List<MeshDeformEngine.BlockChange> changes = MeshDeformEngine.compute(
            null, accessor, new BlockPos3i(0, 1, 0), 2, 3.0,
            MeshDeformEngine.Op.SMOOTH, MeshDeformEngine.Falloff.COSINE,
            "minecraft:stone", 0
        );

        boolean spikeRemoved = false;
        for (MeshDeformEngine.BlockChange c : changes) {
            if (c.pos().equals(new BlockPos3i(0, 1, 0)) && c.isRemoval()) {
                spikeRemoved = true;
                break;
            }
        }
        assertTrue(spikeRemoved, "Smoothing should remove sharp protruding single voxel");
    }

    @Test
    @DisplayName("FLATTEN 3D cuts blocks above targetY and fills below")
    void testFlatten3D() {
        Map<BlockPos3i, String> world = new HashMap<BlockPos3i, String>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                world.put(new BlockPos3i(x, -1, z), "minecraft:stone");
                world.put(new BlockPos3i(x, 0, z), "minecraft:stone");
                world.put(new BlockPos3i(x, 1, z), "minecraft:stone");
                world.put(new BlockPos3i(x, 2, z), "minecraft:stone");
            }
        }

        BiFunction<BlockPos3i, String, String> accessor = (pos, def) ->
            world.getOrDefault(pos, "minecraft:air");

        List<MeshDeformEngine.BlockChange> changes = MeshDeformEngine.compute(
            null, accessor, new BlockPos3i(0, 0, 0), 2, 3.0,
            MeshDeformEngine.Op.FLATTEN, MeshDeformEngine.Falloff.COSINE,
            "minecraft:stone", 0
        );

        for (MeshDeformEngine.BlockChange c : changes) {
            if (c.pos().getY() > 0) {
                assertTrue(c.isRemoval(), "Blocks above targetY must be removed in flatten");
            }
        }
    }

    @Test
    @DisplayName("SLOPE_PAINT paints steep cliffs with stone and flat terrain with grass")
    void testSlopePaintOperation() {
        // Flat terrain at y=10
        BiFunction<Integer, Integer, Integer> flatSurface = (x, z) -> 10;
        BiFunction<BlockPos3i, String, String> worldAccessor = (pos, def) ->
            pos.getY() <= 10 ? "minecraft:dirt" : "minecraft:air";

        List<MeshDeformEngine.BlockChange> flatChanges = MeshDeformEngine.compute(
            flatSurface, worldAccessor, new BlockPos3i(0, 10, 0), 2, 1.0,
            MeshDeformEngine.Op.SLOPE_PAINT, MeshDeformEngine.Falloff.COSINE,
            "minecraft:grass_block", 10
        );

        assertFalse(flatChanges.isEmpty(), "Flat slope paint should generate changes");
        for (MeshDeformEngine.BlockChange c : flatChanges) {
            if (c.pos().getY() == 10) {
                assertEquals("minecraft:grass_block", c.blockId(), "Flat surface should be painted grass");
            }
        }

        // Steep cliff (height increases by 3 every block: tan = 3 > 1.0 -> stone)
        BiFunction<Integer, Integer, Integer> cliffSurface = (x, z) -> x * 3;
        List<MeshDeformEngine.BlockChange> cliffChanges = MeshDeformEngine.compute(
            cliffSurface, worldAccessor, new BlockPos3i(0, 0, 0), 2, 1.0,
            MeshDeformEngine.Op.SLOPE_PAINT, MeshDeformEngine.Falloff.COSINE,
            "minecraft:grass_block", 0
        );

        assertFalse(cliffChanges.isEmpty(), "Cliff slope paint should generate changes");
        boolean stonePlaced = false;
        for (MeshDeformEngine.BlockChange c : cliffChanges) {
            if ("minecraft:stone".equals(c.blockId())) {
                stonePlaced = true;
                break;
            }
        }
        assertTrue(stonePlaced, "Steep cliff surface must be textured with stone");
    }

    @Test
    @DisplayName("ROCK brush generates craggy boulder additions and cracks")
    void testRockBrushOperation() {
        Map<BlockPos3i, String> world = new HashMap<>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                world.put(new BlockPos3i(x, 0, z), "minecraft:stone");
            }
        }

        BiFunction<BlockPos3i, String, String> accessor = (pos, def) ->
            world.getOrDefault(pos, "minecraft:air");

        List<MeshDeformEngine.BlockChange> changes = MeshDeformEngine.compute(
            null, accessor, new BlockPos3i(0, 1, 0), 3, 5.0,
            MeshDeformEngine.Op.ROCK, MeshDeformEngine.Falloff.COSINE,
            "minecraft:stone", 0, MeshDeformEngine.BrushShape.SPHERE, ""
        );

        assertFalse(changes.isEmpty(), "Rock brush should generate changes");
    }

    @Test
    @DisplayName("CUBE shape affects corners outside sphere radius")
    void testCubeBrushShape() {
        Map<BlockPos3i, String> world = new HashMap<>();
        world.put(new BlockPos3i(0, 0, 0), "minecraft:stone");

        BiFunction<BlockPos3i, String, String> accessor = (pos, def) ->
            world.getOrDefault(pos, "minecraft:air");

        // Corner at (2, 2, 2): for radius 2, sphere dist = sqrt(12) ~ 3.46 > 2 (outside)
        // For cube: max(|2|, |2|, |2|) = 2 <= 2 (inside)
        double sphereCorner = MeshDeformEngine.BrushShape.SPHERE.computeDistanceSq(2, 2, 2, 2);
        double cubeCorner   = MeshDeformEngine.BrushShape.CUBE.computeDistanceSq(2, 2, 2, 2);

        assertTrue(sphereCorner > 1.0, "Sphere should exclude corner");
        assertTrue(cubeCorner <= 1.0, "Cube should include corner");
    }

    @Test
    @DisplayName("MaskFilter #natural protects architectural blocks like oak planks")
    void testMaskFilterProtectsBuildings() {
        Map<BlockPos3i, String> world = new HashMap<>();
        world.put(new BlockPos3i(0, 0, 0), "minecraft:oak_planks"); // Building block
        world.put(new BlockPos3i(1, 0, 0), "minecraft:stone");      // Natural block

        BiFunction<BlockPos3i, String, String> accessor = (pos, def) ->
            world.getOrDefault(pos, "minecraft:air");

        List<MeshDeformEngine.BlockChange> changes = MeshDeformEngine.compute(
            null, accessor, new BlockPos3i(0, 0, 0), 2, 5.0,
            MeshDeformEngine.Op.CARVE, MeshDeformEngine.Falloff.COSINE,
            "minecraft:air", 0, MeshDeformEngine.BrushShape.SPHERE, "#natural"
        );

        for (MeshDeformEngine.BlockChange c : changes) {
            assertNotEquals(new BlockPos3i(0, 0, 0), c.pos(),
                "Architectural block (oak planks) must not be carved when #natural mask is active");
        }
    }

    @Test
    @DisplayName("MaskFilter #natural protects architectural blocks in LOWER and FLATTEN")
    void testMaskFilterProtectsBuildingsInLowerAndFlatten() {
        Map<BlockPos3i, String> world = new HashMap<>();
        world.put(new BlockPos3i(0, 10, 0), "minecraft:oak_planks"); // Building roof
        world.put(new BlockPos3i(1, 10, 0), "minecraft:stone");      // Natural terrain

        BiFunction<Integer, Integer, Integer> surfaceFinder = (x, z) -> 10;
        BiFunction<BlockPos3i, String, String> accessor = (pos, def) ->
            world.getOrDefault(pos, "minecraft:air");

        // Test LOWER with #natural
        List<MeshDeformEngine.BlockChange> lowerChanges = MeshDeformEngine.compute(
            surfaceFinder, accessor, new BlockPos3i(0, 10, 0), 2, 3.0,
            MeshDeformEngine.Op.LOWER, MeshDeformEngine.Falloff.COSINE,
            "minecraft:air", 10, MeshDeformEngine.BrushShape.SPHERE, "#natural"
        );

        for (MeshDeformEngine.BlockChange c : lowerChanges) {
            assertNotEquals(new BlockPos3i(0, 10, 0), c.pos(),
                "LOWER must not remove oak_planks when #natural mask is active");
        }

        // Test FLATTEN with #natural
        List<MeshDeformEngine.BlockChange> flattenChanges = MeshDeformEngine.compute(
            surfaceFinder, accessor, new BlockPos3i(0, 10, 0), 2, 3.0,
            MeshDeformEngine.Op.FLATTEN, MeshDeformEngine.Falloff.COSINE,
            "minecraft:air", 5, MeshDeformEngine.BrushShape.SPHERE, "#natural"
        );

        for (MeshDeformEngine.BlockChange c : flattenChanges) {
            assertNotEquals(new BlockPos3i(0, 10, 0), c.pos(),
                "FLATTEN must not remove oak_planks when #natural mask is active");
        }
    }

    @Test
    @DisplayName("Negative-Y Overworld terrain (-64..-1) is deformed instead of skipped")
    void testNegativeYTerrainIsDeformed() {
        BiFunction<Integer, Integer, Integer> negSurface = (x, z) -> -55;
        MeshDeformEngine.BlockAccessor3i accessor = (x, y, z) -> y <= -55 ? "minecraft:stone" : "minecraft:air";

        List<MeshDeformEngine.BlockChange> raised = MeshDeformEngine.compute(
            negSurface, accessor, new BlockPos3i(0, -55, 0), 3, 3.0,
            MeshDeformEngine.Op.RAISE, MeshDeformEngine.Falloff.COSINE,
            "minecraft:grass_block", -55
        );
        assertFalse(raised.isEmpty(), "RAISE must place blocks on negative-Y terrain");
        assertTrue(raised.stream().anyMatch(c -> c.pos().equals(new BlockPos3i(0, -54, 0))));

        List<MeshDeformEngine.BlockChange> painted = MeshDeformEngine.compute(
            negSurface, accessor, new BlockPos3i(0, -55, 0), 3, 3.0,
            MeshDeformEngine.Op.SLOPE_PAINT, MeshDeformEngine.Falloff.COSINE,
            "minecraft:grass_block", -55
        );
        assertFalse(painted.isEmpty(), "SLOPE_PAINT must paint negative-Y terrain");

        List<MeshDeformEngine.BlockChange> missing = MeshDeformEngine.compute(
            (x, z) -> MeshDeformEngine.NO_SURFACE, accessor, new BlockPos3i(0, -55, 0), 3, 3.0,
            MeshDeformEngine.Op.RAISE, MeshDeformEngine.Falloff.COSINE,
            "minecraft:grass_block", -55
        );
        assertTrue(missing.isEmpty(), "NO_SURFACE sentinel must still be skipped");
    }
}
