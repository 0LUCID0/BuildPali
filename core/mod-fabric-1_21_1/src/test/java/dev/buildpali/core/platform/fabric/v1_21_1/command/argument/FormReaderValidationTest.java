package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.TestCommandTree;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link FormReader#validate} checks syntax, ranges, options, and fix examples without executing commands.
 */
class FormReaderValidationTest {

    private static CommandDispatcher<ServerCommandSource> dispatcher;

    @BeforeAll
    static void registerTree() {
        dispatcher = TestCommandTree.open();
    }

    @Test
    void acceptsValidCommandsAcrossCategories() {
        assertTrue(FormReader.validate(dispatcher, null, "/bp edit set stone mask=air box=0,64,0..10,70,10").valid);
        assertTrue(FormReader.validate(dispatcher, null, "bp generate maze stone 25 25 3 1 shape=circle at=0,64,0").valid);
        assertTrue(FormReader.validate(dispatcher, null, "/bp system configuration output.progress chat").valid);
    }

    @Test
    void rejectsUnknownSubcommandRangeOverflowBadDirectionIncompleteAndBadOptionsWithExamples() {
        CommandValidation.Result unknownSub = FormReader.validate(dispatcher, null, "bp edit unknowncmd");
        assertFalse(unknownSub.valid);
        assertTrue(unknownSub.position > 0);
        assertFalse(unknownSub.expected.isEmpty());
        assertTrue(unknownSub.example.startsWith("/bp edit"));

        CommandValidation.Result outOfRange = FormReader.validate(dispatcher, null, "bp generate maze stone 9999 25");
        assertFalse(outOfRange.valid);
        assertTrue(outOfRange.position > 0);
        assertFalse(outOfRange.example.isEmpty());

        CommandValidation.Result badDir = FormReader.validate(dispatcher, null, "bp edit move 5 sideways");
        assertFalse(badDir.valid);
        assertFalse(badDir.expected.isEmpty());
        assertFalse(badDir.example.isEmpty());

        CommandValidation.Result badOpt = FormReader.validate(dispatcher, null, "bp edit set stone bogus=1");
        assertFalse(badOpt.valid);
        assertTrue(badOpt.expected.contains("mask="));
        assertTrue(badOpt.expected.contains("box="));
        assertTrue(badOpt.example.contains("mask=air"));

        CommandValidation.Result incomplete = FormReader.validate(dispatcher, null, "bp generate cuboid stone 10");
        assertFalse(incomplete.valid);
        assertTrue(incomplete.expected.stream().anyMatch(e -> e.startsWith("<height:")));
        assertTrue(incomplete.example.startsWith("/bp generate cuboid stone 10 "));
    }
}
