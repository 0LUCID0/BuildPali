package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.world.Block;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import net.minecraft.SharedConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that shape block arguments accept legacy numeric ids with meta and block ids carrying properties plus SNBT data.
 */
class ShapeBlockResolverTest {

    @BeforeAll
    static void setUp() {
        SharedConstants.createGameVersion();
    }

    @Test
    void testResolveSingleNumericId() {
        Block stone = ShapeBlockResolver.resolveBlock("1");
        assertNotNull(stone);
        assertEquals("minecraft:stone", stone.getId());

        Block grass = ShapeBlockResolver.resolveBlock("2");
        assertNotNull(grass);
        assertEquals("minecraft:grass_block", grass.getId());
    }

    @Test
    void testResolveLegacyIdWithMeta() {
        Block redWool = ShapeBlockResolver.resolveBlock("35:14");
        assertNotNull(redWool);
        assertEquals("minecraft:red_wool", redWool.getId());

        Block birchPlanks = ShapeBlockResolver.resolveBlock("5:2");
        assertNotNull(birchPlanks);
        assertEquals("minecraft:birch_planks", birchPlanks.getId());
    }

    @Test
    void testResolveBlockWithSnbt() {
        Block chest = ShapeBlockResolver.resolveBlock("minecraft:chest{Items:[{Slot:0b,id:\"minecraft:stone\",Count:1b}]}");
        assertNotNull(chest);
        assertEquals("minecraft:chest", chest.getId());
        assertInstanceOf(PlatformBlock.class, chest);
        assertNotNull(chest.getDataKey());
        assertTrue(chest.getDataKey().contains("Items"));
    }

    @Test
    void testResolveBlockWithPropertiesAndSnbt() {
        Block chest = ShapeBlockResolver.resolveBlock("minecraft:chest[facing=north]{Items:[{Slot:0b,id:\"minecraft:stone\",Count:1b}]}");
        assertNotNull(chest);
        assertEquals("minecraft:chest", chest.getId());
        assertEquals("north", chest.getProperties().get("facing"));
        assertInstanceOf(PlatformBlock.class, chest);
        assertNotNull(chest.getDataKey());
        assertTrue(chest.getDataKey().contains("Items"));
    }
}
