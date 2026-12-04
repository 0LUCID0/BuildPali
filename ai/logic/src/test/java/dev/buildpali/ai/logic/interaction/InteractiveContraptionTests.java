package dev.buildpali.ai.logic.interaction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins version-aware contraptions: modern and classic secret doors, sculk alarm, crafter factory, and NPC, each gated by version. */
class InteractiveContraptionTests {

    @Test
    @DisplayName("Synthesizes 1.21+ Copper Bulb secret door with verified redstone simulation")
    void testSecretDoorModern() {
        InteractiveContraptionSynthesizer synth = new InteractiveContraptionSynthesizer();
        InteractiveContraptionSynthesizer.SynthesisResult result = synth.synthesize(
            InteractiveContraptionSynthesizer.ContraptionType.SECRET_DOOR,
            100, 64, 200, "north", "1.21.1", "minecraft:mossy_stone_bricks"
        );

        assertTrue(result.isSuccess());
        assertNotNull(result.getSimulationResult());
        assertTrue(result.getSimulationResult().isTargetPowered());

        boolean hasBulb = false;
        boolean hasChiseledBookshelf = false;
        for (InteractiveContraptionSynthesizer.BlockPlacement bp : result.getBlocks()) {
            if ("minecraft:copper_bulb".equals(bp.blockId)) hasBulb = true;
            if ("minecraft:chiseled_bookshelf".equals(bp.blockId)) hasChiseledBookshelf = true;
        }
        assertTrue(hasBulb, "1.21+ secret door must utilize copper bulb T-flip-flop");
        assertTrue(hasChiseledBookshelf, "1.21+ secret door must utilize chiseled bookshelf secret trigger");
    }

    @Test
    @DisplayName("Synthesizes 1.16 classic secret door without modern blocks")
    void testSecretDoorClassic() {
        InteractiveContraptionSynthesizer synth = new InteractiveContraptionSynthesizer();
        InteractiveContraptionSynthesizer.SynthesisResult result = synth.synthesize(
            InteractiveContraptionSynthesizer.ContraptionType.SECRET_DOOR,
            50, 64, 50, "north", "1.16.5", "minecraft:stone_bricks"
        );

        assertTrue(result.isSuccess());
        for (InteractiveContraptionSynthesizer.BlockPlacement bp : result.getBlocks()) {
            assertFalse("minecraft:copper_bulb".equals(bp.blockId));
            assertFalse("minecraft:chiseled_bookshelf".equals(bp.blockId));
        }
    }

    @Test
    @DisplayName("Calibrated sculk sensor security alarm succeeds on 1.20+ and fails on 1.19")
    void testCalibratedSculkSecurity() {
        InteractiveContraptionSynthesizer synth = new InteractiveContraptionSynthesizer();

        InteractiveContraptionSynthesizer.SynthesisResult modern = synth.synthesize(
            InteractiveContraptionSynthesizer.ContraptionType.CALIBRATED_SCULK_SECURITY,
            0, 64, 0, "east", "1.20.4", "minecraft:stone"
        );
        assertTrue(modern.isSuccess());

        InteractiveContraptionSynthesizer.SynthesisResult legacy = synth.synthesize(
            InteractiveContraptionSynthesizer.ContraptionType.CALIBRATED_SCULK_SECURITY,
            0, 64, 0, "east", "1.19.2", "minecraft:stone"
        );
        assertFalse(legacy.isSuccess());
        assertTrue(legacy.getMessage().contains("1.20+"));
    }

    @Test
    @DisplayName("Automated Crafter factory succeeds on 1.21+ and fails on 1.20")
    void testAutomatedCrafterStation() {
        InteractiveContraptionSynthesizer synth = new InteractiveContraptionSynthesizer();

        InteractiveContraptionSynthesizer.SynthesisResult modern = synth.synthesize(
            InteractiveContraptionSynthesizer.ContraptionType.AUTOMATED_CRAFTER_STATION,
            10, 64, 10, "south", "1.21.1", "minecraft:stone"
        );
        assertTrue(modern.isSuccess());

        InteractiveContraptionSynthesizer.SynthesisResult older = synth.synthesize(
            InteractiveContraptionSynthesizer.ContraptionType.AUTOMATED_CRAFTER_STATION,
            10, 64, 10, "south", "1.20.4", "minecraft:stone"
        );
        assertFalse(older.isSuccess());
        assertTrue(older.getMessage().contains("1.21+"));
    }

    @Test
    @DisplayName("Adventure interactive NPC summons 1.19.4+ interaction entity and text display")
    void testAdventureInteractiveNpc() {
        InteractiveContraptionSynthesizer synth = new InteractiveContraptionSynthesizer();
        InteractiveContraptionSynthesizer.SynthesisResult result = synth.synthesize(
            InteractiveContraptionSynthesizer.ContraptionType.ADVENTURE_INTERACTIVE_NPC,
            20, 64, 20, "south", "1.20.2", "minecraft:stone"
        );

        assertTrue(result.isSuccess());
        assertFalse(result.getCommands().isEmpty());

        boolean hasInteraction = false;
        boolean hasTextDisplay = false;
        for (String cmd : result.getCommands()) {
            if (cmd.contains("minecraft:interaction")) hasInteraction = true;
            if (cmd.contains("minecraft:text_display")) hasTextDisplay = true;
        }
        assertTrue(hasInteraction);
        assertTrue(hasTextDisplay);
    }
}
