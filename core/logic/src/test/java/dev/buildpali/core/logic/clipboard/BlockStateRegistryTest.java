package dev.buildpali.core.logic.clipboard;

import dev.buildpali.core.logic.clipboard.BlockStateRegistry.BlockState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for BlockStateRegistry.
 */
class BlockStateRegistryTest {

    private BlockStateRegistry registry;

    @BeforeEach
    void setUp() {
        registry = BlockStateRegistry.getInstance();
        registry.resetForTesting();
    }

    @Test
    @DisplayName("Air is always ID 0")
    void testAirIsZero() {
        // Initialize with some blocks
        List<BlockState> states = Arrays.asList(
            BlockState.AIR,
            new BlockState("minecraft:stone"),
            new BlockState("minecraft:dirt")
        );
        registry.initSimple(states);

        assertEquals(0, registry.getId(BlockState.AIR));
        assertEquals(BlockState.AIR, registry.getState(0));
    }

    @Test
    @DisplayName("Sequential IDs are assigned to states of the same block type")
    void testGroupedIdAssignment() {
        // Create states for oak_log with different axis values
        Map<String, String> axisY = Collections.singletonMap("axis", "y");
        Map<String, String> axisX = Collections.singletonMap("axis", "x");
        Map<String, String> axisZ = Collections.singletonMap("axis", "z");

        List<BlockState> states = Arrays.asList(
            BlockState.AIR,
            new BlockState("minecraft:stone"),
            new BlockState("minecraft:oak_log", axisY),
            new BlockState("minecraft:oak_log", axisX),
            new BlockState("minecraft:oak_log", axisZ),
            new BlockState("minecraft:dirt")
        );

        registry.initSimple(states);

        // Check that oak_log states have sequential IDs
        int stoneId = registry.getId(new BlockState("minecraft:stone"));
        int oakLogY = registry.getId(new BlockState("minecraft:oak_log", axisY));
        int oakLogX = registry.getId(new BlockState("minecraft:oak_log", axisX));
        int oakLogZ = registry.getId(new BlockState("minecraft:oak_log", axisZ));
        int dirtId = registry.getId(new BlockState("minecraft:dirt"));

        // Air is 0
        assertEquals(0, registry.getId(BlockState.AIR));

        // Stone comes first
        assertEquals(1, stoneId);

        // Oak logs should be sequential (grouped together)
        assertEquals(oakLogY + 1, oakLogX);
        assertEquals(oakLogX + 1, oakLogZ);

        // Dirt comes after all oak logs
        assertTrue(dirtId > oakLogZ);

        System.out.println("ID Assignment:");
        System.out.println("  Air: 0");
        System.out.println("  Stone: " + stoneId);
        System.out.println("  Oak Log (Y): " + oakLogY);
        System.out.println("  Oak Log (X): " + oakLogX);
        System.out.println("  Oak Log (Z): " + oakLogZ);
        System.out.println("  Dirt: " + dirtId);
    }

    @Test
    @DisplayName("Bidirectional mapping works correctly")
    void testBidirectionalMapping() {
        List<BlockState> states = Arrays.asList(
            new BlockState("minecraft:stone"),
            new BlockState("minecraft:dirt"),
            new BlockState("minecraft:grass_block")
        );
        registry.initSimple(states);

        for (BlockState state : states) {
            int id = registry.getId(state);
            BlockState retrieved = registry.getState(id);
            assertEquals(state, retrieved, "Round-trip failed for " + state);
        }
    }

    @Test
    @DisplayName("Dynamic registration works for unknown states")
    void testDynamicRegistration() {
        registry.initSimple(Collections.singletonList(new BlockState("minecraft:stone")));

        // Try to get ID for an unregistered state
        BlockState unknown = new BlockState("minecraft:diamond_block");
        int id = registry.getId(unknown);

        // Should get a valid ID (dynamically registered)
        assertTrue(id > 0);

        // Should be able to retrieve it back
        assertEquals(unknown, registry.getState(id));
    }

    @Test
    @DisplayName("BlockState equality based on type and properties")
    void testBlockStateEquality() {
        Map<String, String> axisY = Collections.singletonMap("axis", "y");
        Map<String, String> axisX = Collections.singletonMap("axis", "x");

        BlockState log1 = new BlockState("minecraft:oak_log", axisY);
        BlockState log2 = new BlockState("minecraft:oak_log", axisY);
        BlockState log3 = new BlockState("minecraft:oak_log", axisX);

        assertEquals(log1, log2);
        assertNotEquals(log1, log3);
        assertEquals(log1.hashCode(), log2.hashCode());
    }

    @Test
    @DisplayName("Canonical string serialization")
    void testCanonicalString() {
        BlockState simple = new BlockState("minecraft:stone");
        assertEquals("minecraft:stone", simple.toCanonicalString());

        Map<String, String> props = new LinkedHashMap<>();
        props.put("axis", "y");
        props.put("waterlogged", "false");
        BlockState withProps = new BlockState("minecraft:oak_log", props);

        String canonical = withProps.toCanonicalString();
        assertTrue(canonical.startsWith("minecraft:oak_log["));
        assertTrue(canonical.contains("axis=y"));
        assertTrue(canonical.contains("waterlogged=false"));
    }

    @Test
    @DisplayName("Canonical string parsing")
    void testFromCanonicalString() {
        // Simple block
        BlockState simple = BlockState.fromCanonicalString("minecraft:stone");
        assertEquals("minecraft:stone", simple.getBlockType());
        assertTrue(simple.getProperties().isEmpty());

        // Block with properties
        BlockState withProps = BlockState.fromCanonicalString("minecraft:oak_log[axis=y,waterlogged=false]");
        assertEquals("minecraft:oak_log", withProps.getBlockType());
        assertEquals("y", withProps.getProperty("axis"));
        assertEquals("false", withProps.getProperty("waterlogged"));

        // Air
        BlockState air = BlockState.fromCanonicalString("minecraft:air");
        assertTrue(air.isAir());
    }

    @Test
    @DisplayName("Legacy block state support")
    void testLegacyBlockState() {
        BlockState wool0 = BlockState.legacy("minecraft:wool", 0);
        BlockState wool1 = BlockState.legacy("minecraft:wool", 1);
        BlockState wool14 = BlockState.legacy("minecraft:wool", 14);

        assertEquals("minecraft:wool", wool0.getBlockType());
        assertTrue(wool0.getProperties().isEmpty());

        assertEquals("1", wool1.getProperty("meta"));
        assertEquals("14", wool14.getProperty("meta"));

        // Different metadata = different states
        assertNotEquals(wool0, wool1);
        assertNotEquals(wool1, wool14);
    }

    @Test
    @DisplayName("Large scale registration performance")
    void testLargeScaleRegistration() {
        // Simulate registering many blocks
        List<BlockState> states = new ArrayList<>();

        // Create 1000 different block types, each with 16 variants
        for (int block = 0; block < 1000; block++) {
            String blockType = "minecraft:block_" + block;
            for (int variant = 0; variant < 16; variant++) {
                Map<String, String> props = Collections.singletonMap("variant", String.valueOf(variant));
                states.add(new BlockState(blockType, props));
            }
        }

        long startTime = System.nanoTime();
        registry.initSimple(states);
        long initTime = (System.nanoTime() - startTime) / 1_000_000;

        assertEquals(16001, registry.getStateCount()); // 16000 + 1 (air)
        assertEquals(1000, registry.getBlockTypeCount());

        // Test lookup performance
        startTime = System.nanoTime();
        for (BlockState state : states) {
            int id = registry.getId(state);
            BlockState retrieved = registry.getState(id);
            assertEquals(state, retrieved);
        }
        long lookupTime = (System.nanoTime() - startTime) / 1_000_000;

        System.out.println("Performance test:");
        System.out.println("  States: " + registry.getStateCount());
        System.out.println("  Block types: " + registry.getBlockTypeCount());
        System.out.println("  Init time: " + initTime + " ms");
        System.out.println("  Lookup time (all): " + lookupTime + " ms");
        System.out.println("  Memory: " + (registry.getMemoryUsage() / 1024) + " KB");
    }

    @Test
    @DisplayName("Null handling")
    void testNullHandling() {
        registry.initSimple(Collections.emptyList());

        assertEquals(BlockStateRegistry.INVALID_ID, registry.getId(null));
        assertNull(registry.getState(-1));
        assertNull(registry.getState(999999));
    }

    @Test
    @DisplayName("withProperty creates modified copy")
    void testWithProperty() {
        BlockState original = new BlockState("minecraft:oak_stairs",
            Collections.singletonMap("facing", "north"));

        BlockState modified = original.withProperty("half", "top");

        // Original unchanged
        assertEquals("north", original.getProperty("facing"));
        assertNull(original.getProperty("half"));

        // Modified has both
        assertEquals("north", modified.getProperty("facing"));
        assertEquals("top", modified.getProperty("half"));
    }

    @Test
    @DisplayName("Double initialization throws exception")
    void testDoubleInitialization() {
        registry.initSimple(Collections.emptyList());

        assertThrows(IllegalStateException.class, () -> {
            registry.initSimple(Collections.emptyList());
        });
    }

    @Test
    @DisplayName("Init with provider function")
    void testInitWithProvider() {
        // Simulate a simple block registry
        List<String> blockTypes = Arrays.asList(
            "minecraft:stone",
            "minecraft:oak_log",
            "minecraft:dirt"
        );

        registry.init(blockTypes, blockType -> {
            if ("minecraft:oak_log".equals(blockType)) {
                // Oak log has 3 axis variants
                return Arrays.asList(
                    new BlockState(blockType, Collections.singletonMap("axis", "y")),
                    new BlockState(blockType, Collections.singletonMap("axis", "x")),
                    new BlockState(blockType, Collections.singletonMap("axis", "z"))
                );
            } else {
                return Collections.singletonList(new BlockState(blockType));
            }
        });

        // Air + stone + 3 oak_log variants + dirt = 6
        assertEquals(6, registry.getStateCount());
        assertEquals(3, registry.getBlockTypeCount());
    }
}

