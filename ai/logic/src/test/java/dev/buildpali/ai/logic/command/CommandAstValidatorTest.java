package dev.buildpali.ai.logic.command;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pins the command validator flagging unbalanced brackets, legacy execute, pre-1.20.5 item NBT, and too-new entities. */
class CommandAstValidatorTest {

    private final CommandAstValidator validator = new CommandAstValidator();

    @Test
    @DisplayName("Validates balanced brackets and quotes in complex command")
    void testBalancedBrackets() {
        String validCmd = "execute as @e[type=interaction,tag=door_trigger] at @s run tellraw @a {\"text\":\"Unlocked!\",\"color\":\"gold\"}";
        CommandAstValidator.ValidationReport report = validator.validate(validCmd, "1.21.1");
        assertTrue(report.isValid(), "Balanced command must be valid");
        assertTrue(report.getErrors().isEmpty());

        String unclosedBrace = "tellraw @a {\"text\":\"Test\"";
        CommandAstValidator.ValidationReport badReport = validator.validate(unclosedBrace, "1.21.1");
        assertFalse(badReport.isValid());
        assertTrue(badReport.getErrors().get(0).contains("Unclosed curly brace"));
    }

    @Test
    @DisplayName("Flags legacy execute on modern versions (1.13+)")
    void testLegacyExecuteDetection() {
        String legacy = "execute @p 10 64 20 setblock ~ ~ ~ stone";
        CommandAstValidator.ValidationReport report = validator.validate(legacy, "1.21.1");
        assertFalse(report.isValid(), "Legacy execute syntax on 1.21 must be invalid");
        assertTrue(report.getErrors().get(0).contains("Legacy execute syntax"));
    }

    @Test
    @DisplayName("Flags 1.20.5+ item components vs root NBT")
    void testItemComponentsValidation() {
        String nbtCmd = "give @p diamond{display:{Name:'{\"text\":\"Magic Gem\"}'}} 1";
        CommandAstValidator.ValidationReport report = validator.validate(nbtCmd, "1.21.1");
        assertFalse(report.getWarnings().isEmpty());
        assertTrue(report.getWarnings().get(0).contains("Item Components"));
        assertTrue(report.getSuggestedCommand().contains("[minecraft:custom_name="));

        // When targeting 1.16.5, component syntax should be flagged as error
        String componentCmd = "give @p diamond[minecraft:custom_data={magic:1}] 1";
        CommandAstValidator.ValidationReport legacyReport = validator.validate(componentCmd, "1.16.5");
        assertFalse(legacyReport.isValid());
        assertTrue(legacyReport.getErrors().get(0).contains("only available in MC 1.20.5+"));
    }

    @Test
    @DisplayName("Flags interaction and display entities on pre-1.20 versions")
    void testInteractionEntityVersionGate() {
        String interactionCmd = "summon minecraft:interaction ~ ~ ~ {width:1.0,height:2.0}";
        CommandAstValidator.ValidationReport modern = validator.validate(interactionCmd, "1.21.1");
        assertTrue(modern.isValid());

        CommandAstValidator.ValidationReport legacy = validator.validate(interactionCmd, "1.18.2");
        assertFalse(legacy.isValid());
        assertTrue(legacy.getErrors().get(0).contains("requires Minecraft 1.19.4+ / 1.20+"));
    }
}
