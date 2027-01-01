package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Land protection is on without being asked for, and whoever manages the server hears when claims are open to edits. */
class FabricLandProtectionServiceTest {

    private static final List<Identifier> FLAN = List.of(Identifier.of("flan", "claims"));
    private static final List<Identifier> OPAC = List.of(Identifier.of("cpaxopac", "opac"));

    @Test
    void onByItself() {
        assertTrue(new BuildPaliConfig().isLandProtection());
    }

    @Test
    void saysNothingWhenClaimsAreKept() {
        assertNull(FabricLandProtectionService.problem(true, List.of(), false, false));
        assertNull(FabricLandProtectionService.problem(false, List.of(), false, false));
        assertNull(FabricLandProtectionService.problem(true, FLAN, false, false));
        assertNull(FabricLandProtectionService.problem(true, OPAC, true, false));
        assertNull(FabricLandProtectionService.problem(true, List.of(), true, true));
    }

    @Test
    void namesWhatLeavesClaimsOpen() {
        assertEquals("msg.protection.turned_off", FabricLandProtectionService.problem(false, FLAN, false, false));
        assertEquals("msg.protection.opac_unconnected", FabricLandProtectionService.problem(true, List.of(), true, false));
        assertEquals("msg.protection.turned_off", FabricLandProtectionService.problem(false, List.of(), true, true));
        // another mod's claims don't connect this one's
        assertEquals("msg.protection.opac_unconnected", FabricLandProtectionService.problem(true, FLAN, true, false));
    }
}
