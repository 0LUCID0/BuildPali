package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Proves pick(...) in an entity's options depends only on the seed, the place and the option, and which seed a command reports. */
class PositionChoicesTest {

    private static String at(String expression, String field, long seed, int x) {
        return PositionChoices.at(expression, field, seed, BlockPos3i.of(x, 64, 0));
    }

    @Test
    void thePlaceAndSeedDecide() {
        Set<String> seen = new HashSet<>();
        int differs = 0;
        for (int x = 0; x < 200; x++) {
            String yaw = at("pick(0,90,180)", "yaw", 7, x);
            assertEquals(yaw, at("pick(0,90,180)", "yaw", 7, x));
            seen.add(yaw);
            if (!yaw.equals(at("pick(0,90,180)", "scale", 7, x))) differs++;
        }
        assertEquals(new HashSet<>(Arrays.asList("0", "90", "180")), seen);
        assertEquals(true, differs > 50, "two options are drawn apart: " + differs);
        assertThrows(InputException.class, () -> at("pick(1,)", "yaw", 7, 0));
    }

    /** Only a seed nobody wrote, and something read, is worth telling. */
    @Test
    void aSeedIsToldWhenItWasDrawnAndUsed() {
        PositionRandom.CommandSeed drawn = new PositionRandom.CommandSeed(null);
        assertNull(drawn.generatedAndUsed(), "nothing random happened");
        long value = drawn.getAsLong();
        assertEquals(value, drawn.generatedAndUsed());
        PositionRandom.CommandSeed written = new PositionRandom.CommandSeed(42L);
        assertEquals(42L, written.getAsLong());
        assertNull(written.generatedAndUsed(), "the player wrote it");
    }
}
