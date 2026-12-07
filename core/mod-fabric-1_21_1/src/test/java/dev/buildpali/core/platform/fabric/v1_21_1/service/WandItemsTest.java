package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.config.PlayerConfig;
import net.minecraft.SharedConstants;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks identifier normalization, air/invalid fallbacks, and wand/nav-wand item configuration properties.
 */
class WandItemsTest {

    @BeforeAll
    static void initConstants() {
        SharedConstants.createGameVersion();
    }

    @Test
    void resolveIdentifierNormalizesBareAndNamespacedIdsAndRejectsAirOrInvalid() {
        assertEquals(Identifier.of("minecraft", "wooden_axe"), WandItems.resolveIdentifier("minecraft:wooden_axe"));
        assertEquals(Identifier.of("minecraft", "blaze_rod"), WandItems.resolveIdentifier("minecraft:blaze_rod"));
        assertEquals(Identifier.of("minecraft", "stick"), WandItems.resolveIdentifier("stick"));
        assertEquals(Identifier.of("minecraft", "clock"), WandItems.resolveIdentifier("  CLOCK  "));
        assertEquals(Identifier.of("custommod", "super_wand"), WandItems.resolveIdentifier("custommod:super_wand"));

        assertNull(WandItems.resolveIdentifier(null));
        assertNull(WandItems.resolveIdentifier(""));
        assertNull(WandItems.resolveIdentifier("   "));
        assertNull(WandItems.resolveIdentifier("air"));
        assertNull(WandItems.resolveIdentifier("minecraft:air"));
        assertNull(WandItems.resolveIdentifier("not an item id!!"));
    }

    @Test
    void configsExposeBothWandAndNavWandDefaultsAndMutators() {
        BuildPaliConfig cfg = new BuildPaliConfig();
        assertEquals("minecraft:wooden_axe", cfg.getWandItemId());
        assertEquals("minecraft:compass", cfg.getNavWandItemId());

        cfg.setWandItemId("minecraft:blaze_rod");
        cfg.setNavWandItemId("minecraft:clock");
        assertEquals("minecraft:blaze_rod", cfg.getWandItemId());
        assertEquals("minecraft:clock", cfg.getNavWandItemId());

        PlayerConfig playerCfg = new PlayerConfig();
        assertEquals("minecraft:wooden_axe", playerCfg.getWandItemId());
        assertEquals("minecraft:compass", playerCfg.getNavWandItemId());
        playerCfg.setWandItemId("minecraft:stick");
        playerCfg.setNavWandItemId("minecraft:recovery_compass");
        assertEquals("minecraft:stick", playerCfg.getWandItemId());
        assertEquals("minecraft:recovery_compass", playerCfg.getNavWandItemId());
    }
}
