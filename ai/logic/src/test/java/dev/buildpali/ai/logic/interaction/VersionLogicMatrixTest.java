package dev.buildpali.ai.logic.interaction;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pins version comparison and which redstone and command features the version matrix offers per Minecraft version. */
public class VersionLogicMatrixTest {

    @Test
    void testVersionComparison() {
        assertTrue(VersionLogicMatrix.isAtLeast("1.21.1", "1.21"));
        assertTrue(VersionLogicMatrix.isAtLeast("1.21.4", "1.21.1"));
        assertTrue(VersionLogicMatrix.isAtLeast("1.20", "1.19.4"));
        assertFalse(VersionLogicMatrix.isAtLeast("1.19.2", "1.20"));
        assertFalse(VersionLogicMatrix.isAtLeast("1.16.5", "1.21"));
    }

    @Test
    void testRedstoneCapabilitiesIn1_21() {
        List<String> caps = VersionLogicMatrix.getRedstoneCapabilities("1.21.1");
        assertNotNull(caps);
        boolean hasCopperBulb = false;
        boolean hasCrafter = false;
        boolean hasChiseledBookshelf = false;
        boolean hasHoney = false;

        for (String c : caps) {
            if (c.contains("Copper Bulb")) hasCopperBulb = true;
            if (c.contains("Crafter")) hasCrafter = true;
            if (c.contains("Chiseled Bookshelf")) hasChiseledBookshelf = true;
            if (c.contains("Honey Blocks")) hasHoney = true;
        }

        assertTrue(hasCopperBulb, "1.21 must support Copper Bulb");
        assertTrue(hasCrafter, "1.21 must support Crafter");
        assertTrue(hasChiseledBookshelf, "1.21 must support Chiseled Bookshelf");
        assertTrue(hasHoney, "1.21 must support Honey Blocks");
    }

    @Test
    void testRedstoneCapabilitiesOlderVersion() {
        List<String> caps116 = VersionLogicMatrix.getRedstoneCapabilities("1.16.5");
        for (String c : caps116) {
            assertFalse(c.contains("Copper Bulb"), "1.16.5 should not have Copper Bulb");
            assertFalse(c.contains("Chiseled Bookshelf"), "1.16.5 should not have Chiseled Bookshelf");
        }
    }

    @Test
    void testCommandCapabilities() {
        List<String> caps121 = VersionLogicMatrix.getCommandCapabilities("1.21.1");
        boolean hasInteraction = false;
        boolean hasComponents = false;

        for (String c : caps121) {
            if (c.contains("interaction")) hasInteraction = true;
            if (c.contains("Component-Based Item Syntax")) hasComponents = true;
        }

        assertTrue(hasInteraction, "1.21.1 should support interaction entities");
        assertTrue(hasComponents, "1.21.1 should support Component-based item syntax");
    }

    @Test
    void testSecretDoorRecommendation() {
        String rec = VersionLogicMatrix.recommendArchitecture(InteractionTier.REDSTONE_SURVIVAL, "castle secret door", "1.21.1");
        assertNotNull(rec);
        assertTrue(rec.contains("copper_bulb"));
    }
}
