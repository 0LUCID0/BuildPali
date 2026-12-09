package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.msg.InputException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies non-air filters, exact IDs, alternatives and rejection of the obsolete star selector.
 */
class UtilEditEngineTest {

    @Test
    void refusesStarBeforeMatchingAnyAlternative() {
        for (String from : new String[]{"*", "stone|*", "*,stone"}) {
            var error = assertThrows(InputException.class,
                () -> UtilEditEngine.fromFilter(from));
            assertEquals("msg.near.replace.star_filter", error.getKey());
        }
    }

    @Test
    void nonAirSelectorsMatchNonAirOnly() {
        String[] nonAirSelectors = {null, "", "   ", "existing()", "!air()", "#existing", "!#air"};
        for (String selector : nonAirSelectors) {
            assertTrue(UtilEditEngine.fromFilter(selector).test("minecraft:stone"), selector + " should match stone");
            assertFalse(UtilEditEngine.fromFilter(selector).test("minecraft:air"), selector + " should reject air");
            assertFalse(UtilEditEngine.fromFilter(selector).test("minecraft:cave_air"), selector + " should reject cave_air");
            assertFalse(UtilEditEngine.fromFilter(selector).test("minecraft:void_air"), selector + " should reject void_air");
        }
    }

    @Test
    void airSelectorMatchesAirVariantsOnly() {
        assertTrue(UtilEditEngine.fromFilter("#air").test("minecraft:air"));
        assertTrue(UtilEditEngine.fromFilter("#air").test("minecraft:cave_air"));
        assertFalse(UtilEditEngine.fromFilter("#air").test("minecraft:stone"));
    }

    @Test
    void exactIdsAndCommaListsMatchExpectedBlocks() {
        assertTrue(UtilEditEngine.fromFilter("stone").test("minecraft:stone"));
        assertTrue(UtilEditEngine.fromFilter("minecraft:stone").test("minecraft:stone"));
        assertFalse(UtilEditEngine.fromFilter("stone").test("minecraft:dirt"));

        assertTrue(UtilEditEngine.fromFilter("stone, minecraft:dirt").test("minecraft:stone"));
        assertTrue(UtilEditEngine.fromFilter("stone, minecraft:dirt").test("minecraft:dirt"));
        assertFalse(UtilEditEngine.fromFilter("stone, minecraft:dirt").test("minecraft:oak_planks"));
    }
}
