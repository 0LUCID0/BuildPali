package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What counts as ground and where a column's ground is found. */
class GroundColumnTest {

    private static Block block(String id) {
        return new SimpleBlock("minecraft:" + id);
    }

    private static Block block(String id, String key, String value) {
        return new SimpleBlock("minecraft:" + id, Collections.singletonMap(key, value));
    }

    /** A column given from y = 0 upward; air above and nothing below. */
    private static GroundColumn.Blocks column(Block... up) {
        return (x, y, z) -> y >= 0 && y < up.length ? up[y] : null;
    }

    @Test
    void plantsWaterAndTreesAreNotGround() {
        for (String id : new String[] {"air", "water", "lava", "short_grass", "poppy", "snow", "oak_leaves", "torch",
            "oak_log", "crimson_stem", "red_mushroom_block", "cactus"}) {
            assertFalse(GroundColumn.isGround(block(id)), id);
        }
        assertFalse(GroundColumn.isGround(block("oak_leaves", "waterlogged", "true")));
        assertFalse(GroundColumn.isGround(null));
    }

    @Test
    void floorsSlabsAndLyingLogsAreGround() {
        for (String id : new String[] {"stone", "grass_block", "sand", "oak_planks", "oak_slab", "ice", "chest"}) {
            assertTrue(GroundColumn.isGround(block(id)), id);
        }
        assertTrue(GroundColumn.isGround(block("oak_log", "axis", "x")), "a log floor");
        assertTrue(GroundColumn.isGround(block("stone_slab", "waterlogged", "true")), "a slab under water");
    }

    @Test
    void belowPassesATreeAndWater() {
        GroundColumn.Blocks tree = column(block("dirt"), block("oak_log"), block("oak_log"), block("oak_leaves"));
        assertEquals(0, GroundColumn.below(tree, 0, 10, 0, -5));
        GroundColumn.Blocks pond = column(block("sand"), block("water"), block("water"));
        assertEquals(0, GroundColumn.below(pond, 0, 10, 0, -5));
        assertEquals(-6, GroundColumn.below(column(), 0, 10, 0, -5), "none: one under the lowest looked at");
    }

    @Test
    void nearFindsTheClosestSurfaceAndNotTheInside() {
        // ground 0..2, a room 3..5, a roof 6..7
        GroundColumn.Blocks house = column(block("stone"), block("stone"), block("stone"), null, null, null,
            block("stone"), block("stone"));
        assertEquals(2, GroundColumn.near(house, 0, 3, 0, 8, 0, 20));
        assertEquals(2, GroundColumn.near(house, 0, 0, 0, 8, 0, 20), "inside the ground: up to its surface");
        assertEquals(7, GroundColumn.near(house, 0, 6, 0, 8, 0, 20), "inside the roof: its top");
        assertEquals(GroundColumn.NONE, GroundColumn.near(house, 0, 18, 0, 5, 0, 20));
    }
}
