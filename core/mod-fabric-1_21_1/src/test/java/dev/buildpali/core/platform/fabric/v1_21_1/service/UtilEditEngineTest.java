package dev.buildpali.core.platform.fabric.v1_21_1.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins which blocks a 'from' selector matches: wildcards skip every air variant, #air matches only air, ids and lists exactly.
 */
class UtilEditEngineTest {

    @Test
    void wildcardsAndNonAirSelectorsMatchNonAirOnly() {
        String[] nonAirSelectors = {null, "", "   ", "*", "#existing", "!#air"};
        for (String selector : nonAirSelectors) {
            assertTrue(UtilEditEngine.matchesFrom(selector, "minecraft:stone"), selector + " should match stone");
            assertFalse(UtilEditEngine.matchesFrom(selector, "minecraft:air"), selector + " should reject air");
            assertFalse(UtilEditEngine.matchesFrom(selector, "minecraft:cave_air"), selector + " should reject cave_air");
            assertFalse(UtilEditEngine.matchesFrom(selector, "minecraft:void_air"), selector + " should reject void_air");
        }
    }

    @Test
    void airSelectorMatchesAirVariantsOnly() {
        assertTrue(UtilEditEngine.matchesFrom("#air", "minecraft:air"));
        assertTrue(UtilEditEngine.matchesFrom("#air", "minecraft:cave_air"));
        assertFalse(UtilEditEngine.matchesFrom("#air", "minecraft:stone"));
    }

    @Test
    void exactIdsAndCommaListsMatchExpectedBlocks() {
        assertTrue(UtilEditEngine.matchesFrom("stone", "minecraft:stone"));
        assertTrue(UtilEditEngine.matchesFrom("minecraft:stone", "minecraft:stone"));
        assertFalse(UtilEditEngine.matchesFrom("stone", "minecraft:dirt"));

        assertTrue(UtilEditEngine.matchesFrom("stone, minecraft:dirt", "minecraft:stone"));
        assertTrue(UtilEditEngine.matchesFrom("stone, minecraft:dirt", "minecraft:dirt"));
        assertFalse(UtilEditEngine.matchesFrom("stone, minecraft:dirt", "minecraft:oak_planks"));
    }
}
