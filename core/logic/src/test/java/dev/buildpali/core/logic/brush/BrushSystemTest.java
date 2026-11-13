package dev.buildpali.core.logic.brush;
import java.util.function.Predicate;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;

/**
 * Unit tests for the Brush System.
 */
class BrushSystemTest {

    private BrushManager brushManager;
    private Block stoneMaterial;
    private Block dirtMaterial;

    @BeforeEach
    void setUp() {
        brushManager = new BrushManager(10);
        stoneMaterial = SimpleBlock.of("minecraft:stone");
        dirtMaterial = SimpleBlock.of("minecraft:dirt");
    }

    // ========================================================================
    // RayTraceUtils Tests
    // ========================================================================

    @Test
    @DisplayName("RayTrace hits solid block in front")
    void testRayTraceHitsSolidBlock() {
        // Create a solid block at (5, 64, 5)
        Set<String> solidBlocks = new HashSet<>();
        solidBlocks.add("5,64,5");

        RayTraceResult result = RayTraceUtils.rayTrace(
            0.5, 64.5, 0.5,  // origin
            1, 0, 1,          // direction (diagonal)
            100,              // max distance
            pos -> solidBlocks.contains(pos.getX() + "," + pos.getY() + "," + pos.getZ())
        );

        assertTrue(result.isHit());
        assertEquals(5, result.getBlockPos().getX());
        assertEquals(64, result.getBlockPos().getY());
        assertEquals(5, result.getBlockPos().getZ());
    }

    @Test
    @DisplayName("RayTrace returns miss when no solid blocks")
    void testRayTraceMiss() {
        // No solid blocks
        RayTraceResult result = RayTraceUtils.rayTrace(
            0, 64, 0,
            1, 0, 0,
            50,
            pos -> false
        );

        assertTrue(result.isMiss());
        assertNull(result.getBlockPos());
    }

    @Test
    @DisplayName("RayTrace respects max distance")
    void testRayTraceMaxDistance() {
        // Solid block at distance 100, but max distance is 50
        Set<String> solidBlocks = new HashSet<>();
        solidBlocks.add("100,64,0");

        RayTraceResult result = RayTraceUtils.rayTrace(
            0, 64, 0,
            1, 0, 0,  // straight +X
            50,       // max distance
            pos -> solidBlocks.contains(pos.getX() + "," + pos.getY() + "," + pos.getZ())
        );

        assertTrue(result.isMiss());
    }

    @Test
    @DisplayName("RayTrace calculates correct hit face")
    void testRayTraceHitFace() {
        // Block at (10, 64, 0), ray from (0, 64, 0) going +X
        Set<String> solidBlocks = new HashSet<>();
        solidBlocks.add("10,64,0");

        RayTraceResult result = RayTraceUtils.rayTrace(
            0.5, 64.5, 0.5,
            1, 0, 0,  // +X direction
            100,
            pos -> solidBlocks.contains(pos.getX() + "," + pos.getY() + "," + pos.getZ())
        );

        assertTrue(result.isHit());
        assertEquals(RayTraceResult.Direction.WEST, result.getHitFace()); // Hit from west side
    }

    @Test
    @DisplayName("getLookDirection calculates correct direction vector")
    void testGetLookDirection() {
        // Looking straight ahead (pitch=0, yaw=0 = south in Minecraft)
        double[] dir = RayTraceUtils.getLookDirection(0, 0);
        assertEquals(0, dir[0], 0.01); // X should be ~0
        assertEquals(0, dir[1], 0.01); // Y should be ~0
        assertTrue(dir[2] > 0);        // Z should be positive (south)

        // Looking down (pitch=90)
        double[] dirDown = RayTraceUtils.getLookDirection(90, 0);
        assertEquals(0, dirDown[0], 0.01);
        assertTrue(dirDown[1] < -0.9); // Y should be negative
        assertEquals(0, dirDown[2], 0.1);
    }

    @Test
    @DisplayName("RayTraceResult adjacent position calculation")
    void testAdjacentPosition() {
        RayTraceResult result = RayTraceResult.block(
            BlockPos3i.of(10, 64, 10),
            RayTraceResult.Direction.WEST,
            5.0
        );

        BlockPos3i adjacent = result.getAdjacentPos();
        assertEquals(9, adjacent.getX());  // West offset is -1
        assertEquals(64, adjacent.getY());
        assertEquals(10, adjacent.getZ());
    }

    // ========================================================================
    // SphereBrush Tests
    // ========================================================================

    @Test
    @DisplayName("SphereBrush with radius 0 places exact single block")
    void testSphereBrushRadiusZeroSingleBlock() {
        SphereBrush brush = new SphereBrush(0, stoneMaterial, false);
        assertEquals(0, brush.getSize());
        assertEquals(1, brush.getEstimatedBlockCount());

        List<BlockPos3i> placedBlocks = new ArrayList<>();
        BrushTool.BrushContext context = createTestContext(
            BlockPos3i.of(10, 64, -5),
            placedBlocks
        );

        brush.apply(context);

        assertEquals(1, placedBlocks.size(), "Radius 0 should place exactly 1 block");
        assertEquals(BlockPos3i.of(10, 64, -5), placedBlocks.get(0));
    }

    @Test
    @DisplayName("SphereBrush evaluates Pattern per block")
    void testSphereBrushWithPattern() {
        Pattern testPattern = new Pattern() {
            @Override public String getId() { return "test"; }
            @Override public Block apply(PatternContext ctx, BlockPos3i pos, Block current) {
                return (pos.getX() % 2 == 0) ? stoneMaterial : dirtMaterial;
            }
        };

        SphereBrush brush = new SphereBrush(1, testPattern, false);
        assertEquals(1, brush.getSize());
        assertNotNull(brush.getPattern());

        Map<BlockPos3i, Block> placed = new HashMap<>();
        TestBrushContext context = new TestBrushContext(BlockPos3i.of(0, 64, 0), new ArrayList<>(), pos -> true) {
            @Override
            public void setBlock(BlockPos3i pos, Block block) {
                placed.put(pos, block);
            }
        };

        brush.apply(context);

        assertTrue(placed.containsKey(BlockPos3i.of(0, 64, 0)));
        assertEquals(stoneMaterial, placed.get(BlockPos3i.of(0, 64, 0))); // x=0 is even -> stone
        assertTrue(placed.containsKey(BlockPos3i.of(1, 64, 0)));
        assertEquals(dirtMaterial, placed.get(BlockPos3i.of(1, 64, 0)));   // x=1 is odd -> dirt
    }

    @Test
    @DisplayName("SphereBrush creates correct shape")
    void testSphereBrushShape() {
        SphereBrush brush = new SphereBrush(3, stoneMaterial, false);

        List<BlockPos3i> placedBlocks = new ArrayList<>();

        BrushTool.BrushContext context = createTestContext(
            BlockPos3i.of(0, 64, 0),
            placedBlocks
        );

        brush.apply(context);

        // A sphere of radius 3 should have roughly 4/3 * pi * 3^3 ≈ 113 blocks
        assertTrue(placedBlocks.size() > 50, "Should place many blocks");
        assertTrue(placedBlocks.size() < 200, "Should not exceed sphere volume");

        // Verify center is placed
        assertTrue(placedBlocks.contains(BlockPos3i.of(0, 64, 0)));

        // Verify blocks at radius boundary
        assertTrue(placedBlocks.contains(BlockPos3i.of(3, 64, 0)));
        assertTrue(placedBlocks.contains(BlockPos3i.of(0, 67, 0)));

        // Verify blocks outside radius are not placed
        assertFalse(placedBlocks.contains(BlockPos3i.of(4, 64, 0)));
    }

    @Test
    @DisplayName("Hollow SphereBrush creates shell only")
    void testHollowSphereBrush() {
        SphereBrush solidBrush = new SphereBrush(5, stoneMaterial, false);
        SphereBrush hollowBrush = new SphereBrush(5, stoneMaterial, true);

        List<BlockPos3i> solidBlocks = new ArrayList<>();
        List<BlockPos3i> hollowBlocks = new ArrayList<>();

        solidBrush.apply(createTestContext(BlockPos3i.of(0, 64, 0), solidBlocks));
        hollowBrush.apply(createTestContext(BlockPos3i.of(0, 64, 0), hollowBlocks));

        // Hollow should have fewer blocks than solid
        assertTrue(hollowBlocks.size() < solidBlocks.size());

        // Center should NOT be in hollow sphere
        assertFalse(hollowBlocks.contains(BlockPos3i.of(0, 64, 0)));

        // Surface blocks should be in both
        assertTrue(hollowBlocks.contains(BlockPos3i.of(5, 64, 0)));
    }

    @Test
    @DisplayName("SphereBrush respects bounds")
    void testSphereBrushBounds() {
        SphereBrush brush = new SphereBrush(10, stoneMaterial, false);

        List<BlockPos3i> placedBlocks = new ArrayList<>();

        // Context with bounds check that limits Y to >= 60
        BrushTool.BrushContext context = new TestBrushContext(
            BlockPos3i.of(0, 64, 0),
            placedBlocks,
            pos -> pos.getY() >= 60  // Only allow Y >= 60
        );

        brush.apply(context);

        // No blocks should be below Y=60
        for (BlockPos3i pos : placedBlocks) {
            assertTrue(pos.getY() >= 60, "Block at " + pos + " is below Y=60");
        }
    }

    // ========================================================================
    // CylinderBrush Tests
    // ========================================================================

    @Test
    @DisplayName("CylinderBrush creates correct shape")
    void testCylinderBrushShape() {
        CylinderBrush brush = new CylinderBrush(3, 5, stoneMaterial, false);

        List<BlockPos3i> placedBlocks = new ArrayList<>();

        brush.apply(createTestContext(BlockPos3i.of(0, 64, 0), placedBlocks));

        // A cylinder of radius 3, height 5 should have roughly pi * 3^2 * 5 ≈ 141 blocks
        assertTrue(placedBlocks.size() > 100);
        assertTrue(placedBlocks.size() < 200);

        // Verify center column
        assertTrue(placedBlocks.contains(BlockPos3i.of(0, 62, 0)));
        assertTrue(placedBlocks.contains(BlockPos3i.of(0, 66, 0)));

        // Verify edge at radius
        assertTrue(placedBlocks.contains(BlockPos3i.of(3, 64, 0)));
    }

    @Test
    @DisplayName("Hollow CylinderBrush creates tube with caps")
    void testHollowCylinderBrush() {
        CylinderBrush hollowBrush = new CylinderBrush(5, 10, stoneMaterial, true);

        List<BlockPos3i> hollowBlocks = new ArrayList<>();
        hollowBrush.apply(createTestContext(BlockPos3i.of(0, 64, 0), hollowBlocks));

        // Center of the tube should be empty (not at caps)
        assertFalse(hollowBlocks.contains(BlockPos3i.of(0, 64, 0)));

        // Wall should be present
        assertTrue(hollowBlocks.contains(BlockPos3i.of(5, 64, 0)));
    }

    // ========================================================================
    // BrushManager Tests
    // ========================================================================

    @Test
    @DisplayName("BrushManager binds and retrieves player brushes")
    void testPlayerBrushBinding() {
        String playerId = UUID.randomUUID().toString();
        String itemId = "minecraft:wooden_sword";

        SphereBrush brush = new SphereBrush(5, stoneMaterial);

        assertTrue(brushManager.bindBrush(playerId, itemId, brush));

        BrushTool retrieved = brushManager.getPlayerBrush(playerId, itemId);
        assertNotNull(retrieved);
        assertEquals("sphere", retrieved.getBrushId());
        assertEquals(5, retrieved.getSize());
    }

    @Test
    @DisplayName("BrushManager respects max bindings per player")
    void testMaxBindingsLimit() {
        BrushManager limitedManager = new BrushManager(2);
        String playerId = UUID.randomUUID().toString();

        assertTrue(limitedManager.bindBrush(playerId, "item1", new SphereBrush(1, stoneMaterial)));
        assertTrue(limitedManager.bindBrush(playerId, "item2", new SphereBrush(2, stoneMaterial)));
        assertFalse(limitedManager.bindBrush(playerId, "item3", new SphereBrush(3, stoneMaterial)));

        // Updating existing binding should work
        assertTrue(limitedManager.bindBrush(playerId, "item1", new SphereBrush(10, stoneMaterial)));
    }

    @Test
    @DisplayName("BrushManager falls back to global binding")
    void testGlobalBindingFallback() {
        String playerId = UUID.randomUUID().toString();
        String itemId = "minecraft:stick";

        // Set global binding
        brushManager.setGlobalBinding(itemId, new SphereBrush(3, dirtMaterial));

        // Player without specific binding should get global
        BrushTool brush = brushManager.getPlayerBrush(playerId, itemId);
        assertNotNull(brush);
        assertEquals(3, brush.getSize());
        assertEquals(dirtMaterial, brush.getMaterial());

        // Player-specific binding should override global
        brushManager.bindBrush(playerId, itemId, new SphereBrush(7, stoneMaterial));
        brush = brushManager.getPlayerBrush(playerId, itemId);
        assertEquals(7, brush.getSize());
        assertEquals(stoneMaterial, brush.getMaterial());
    }

    @Test
    @DisplayName("BrushManager creates brushes from config")
    void testBrushCreation() {
        BrushManager.BrushConfig config = new BrushManager.BrushConfig()
            .setSize(10)
            .setMaterial(stoneMaterial)
            .setHollow(true);

        BrushTool sphere = brushManager.createBrush("hollow_sphere", config);
        assertNotNull(sphere);
        assertEquals(10, sphere.getSize());
        assertTrue(((SphereBrush) sphere).isHollow());

        BrushTool cylinder = brushManager.createBrush("cylinder", config);
        assertNotNull(cylinder);
        assertEquals(10, cylinder.getSize());
    }

    @Test
    @DisplayName("BrushManager unbinds brushes correctly")
    void testUnbindBrush() {
        String playerId = UUID.randomUUID().toString();
        String itemId = "minecraft:wooden_sword";

        brushManager.bindBrush(playerId, itemId, new SphereBrush(5, stoneMaterial));
        assertNotNull(brushManager.getPlayerBrush(playerId, itemId));

        BrushManager.BrushBinding removed = brushManager.unbindBrush(playerId, itemId);
        assertNotNull(removed);
        assertNull(brushManager.getPlayerBrush(playerId, itemId));
    }

    @Test
    @DisplayName("BrushManager clears all player bindings")
    void testClearPlayerBindings() {
        String playerId = UUID.randomUUID().toString();

        brushManager.bindBrush(playerId, "item1", new SphereBrush(1, stoneMaterial));
        brushManager.bindBrush(playerId, "item2", new SphereBrush(2, stoneMaterial));

        assertEquals(2, brushManager.getPlayerBindings(playerId).size());

        brushManager.clearPlayerBindings(playerId);

        assertEquals(0, brushManager.getPlayerBindings(playerId).size());
    }

    @Test
    @DisplayName("BrushManager registers custom brush factory")
    void testCustomBrushFactory() {
        brushManager.registerBrushFactory("custom", config ->
            new SphereBrush(config.getSize() * 2, config.getMaterial()) // Double size
        );

        BrushManager.BrushConfig config = new BrushManager.BrushConfig()
            .setSize(5)
            .setMaterial(stoneMaterial);

        BrushTool custom = brushManager.createBrush("custom", config);
        assertNotNull(custom);
        assertEquals(10, custom.getSize()); // 5 * 2 = 10
    }

    // ========================================================================
    // Helper Methods
    // ========================================================================

    private BrushTool.BrushContext createTestContext(BlockPos3i targetPos,
                                                      List<BlockPos3i> placedBlocks) {
        return new TestBrushContext(targetPos, placedBlocks, pos -> true);
    }

    /**
     * Test implementation of BrushContext.
     */
    private static class TestBrushContext implements BrushTool.BrushContext {
        private final BlockPos3i targetPos;
        private final List<BlockPos3i> placedBlocks;
        private final Predicate<BlockPos3i> boundsChecker;

        TestBrushContext(BlockPos3i targetPos, List<BlockPos3i> placedBlocks,
                        Predicate<BlockPos3i> boundsChecker) {
            this.targetPos = targetPos;
            this.placedBlocks = placedBlocks;
            this.boundsChecker = boundsChecker;
        }

        @Override
        public String getPlayerId() { return "test-player"; }

        @Override
        public BlockPos3i getTargetPos() { return targetPos; }

        @Override
        public RayTraceResult.Direction getHitFace() {
            return RayTraceResult.Direction.UP;
        }

        @Override
        public boolean isPrimaryAction() { return true; }

        @Override
        public void setBlock(BlockPos3i pos, Block block) {
            placedBlocks.add(pos);
        }

        @Override
        public void setBlock(BlockPos3i pos) {
            placedBlocks.add(pos);
        }

        @Override
        public Block getBlock(BlockPos3i pos) {
            return new SimpleBlock("minecraft:air");
        }

        @Override
        public boolean isWithinBounds(BlockPos3i pos) {
            return boundsChecker.test(pos);
        }

        @Override
        public void sendMessage(String message) {
            System.out.println("[Brush] " + message);
        }
    }
}

