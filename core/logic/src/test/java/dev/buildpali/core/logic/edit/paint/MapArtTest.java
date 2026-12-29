package dev.buildpali.core.logic.edit.paint;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the map colours a picture may use and that the heights chosen give every cell the shade it asked for. */
class MapArtTest {

    private static Map<String, Integer> colours() {
        Map<String, Integer> m = new LinkedHashMap<String, Integer>();
        m.put("minecraft:gold_block", 0xFAEE4D);
        m.put("minecraft:snow_block", 0xFFFFFF);
        m.put("minecraft:white_wool", 0xFFFFFF);
        return m;
    }

    @Test
    void oneBlockForEachMapColourInThreeShadesOrOne() {
        Map<String, Integer> steps = MapArt.palette(colours(), null, true);
        assertEquals(6, steps.size());
        assertEquals(0xFAEE4D, steps.get("minecraft:gold_block^2"));
        assertEquals(250 * 180 / 255 << 16 | 238 * 180 / 255 << 8 | 77 * 180 / 255, steps.get("minecraft:gold_block^0"));
        assertTrue(steps.containsKey("minecraft:white_wool^1"), "a picture block stands for its colour: " + steps);
        Map<String, Integer> level = MapArt.palette(colours(), id -> !id.endsWith("wool"), false);
        assertEquals("[minecraft:gold_block^1, minecraft:snow_block^1]", level.keySet().toString());
        assertEquals("minecraft:gold_block", MapArt.block("minecraft:gold_block^1"));
    }

    @Test
    void theHeightsShadeEveryCellAsAskedAndTouchTheGround() {
        Random random = new Random(5);
        for (int run = 0; run < 200; run++) {
            String[] column = new String[1 + random.nextInt(40)];
            for (int i = 0; i < column.length; i++) column[i] = "a^" + random.nextInt(3);
            int[] h = MapArt.heights(column);
            int lowest = Integer.MAX_VALUE;
            for (int i = 0; i < column.length; i++) {
                assertEquals(column[i].charAt(2) - '1', Integer.signum(h[i + 1] - h[i]), "cell " + i);
                lowest = Math.min(lowest, h[i]);
            }
            assertEquals(0, Math.min(lowest, h[column.length]));
        }
    }

    @Test
    void aLongClimbComesBackDownInOneStep() {
        assertArrayEquals(new int[]{0, 1, 2, 3, 0, 0}, MapArt.heights(new String[]{"a^2", "a^2", "a^2", "a^0", "a^1"}));
        assertArrayEquals(new int[]{2, 1, 0}, MapArt.heights(new String[]{"a^0", "a^0"}));
        assertArrayEquals(new int[]{0, 0, 0, 0}, MapArt.heights(new String[]{"a^1", null, "a^2"}));
    }
}
