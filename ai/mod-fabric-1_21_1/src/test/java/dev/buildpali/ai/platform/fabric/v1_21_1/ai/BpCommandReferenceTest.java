package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.mojang.brigadier.builder.LiteralArgumentBuilder.literal;
import static com.mojang.brigadier.builder.RequiredArgumentBuilder.argument;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks that the AI's command reference is read from the command tree: forms, optional arguments, filtered categories. */
class BpCommandReferenceTest {

    @Test
    void readsFormsAndMarksArgumentsTheCommandRunsWithoutAsOptional() {
        CommandDispatcher<Object> d = new CommandDispatcher<>();
        d.register(literal("bp")
            .then(literal("edit")
                .then(literal("replace")
                    .then(argument("from", StringArgumentType.word())
                        .then(argument("to", StringArgumentType.word()).executes(c -> 1)
                            .then(argument("opts", StringArgumentType.greedyString()).executes(c -> 1))))))
            .then(literal("shape")
                .then(literal("sphere")
                    .then(argument("pattern", StringArgumentType.word())
                        .then(argument("radius", IntegerArgumentType.integer()).executes(c -> 1)))))
            .then(literal("sys").then(literal("config").executes(c -> 1))));
        // an alias (redirect) is not listed twice
        d.register(literal("bp").then(literal("edit").then(literal("rep").redirect(d.getRoot().getChild("bp").getChild("edit").getChild("replace")))));

        List<String> lines = BpCommandReference.build(d, Set.of("edit", "shape"));

        assertEquals(List.of(
            "/bp edit replace <from> <to> [<opts>]",
            "/bp shape sphere <pattern> <radius>"), lines);
    }

    @Test
    void noBpRootGivesNoLines() {
        assertEquals(List.of(), BpCommandReference.build(new CommandDispatcher<Object>(), Set.of("edit")));
    }
}
