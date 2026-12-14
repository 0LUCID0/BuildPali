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
            .then(literal("system").then(literal("configuration").executes(c -> 1))));
        // an alias (redirect) is not listed twice
        d.register(literal("bp").then(literal("edit").then(literal("rep").redirect(d.getRoot().getChild("bp").getChild("edit").getChild("replace")))));

        List<String> lines = BpCommandReference.build(d, Set.of("edit", "shape"));

        assertEquals(List.of(
            "/bp edit replace <from> <to> [<opts>]",
            "/bp shape sphere <pattern> <radius>"), lines);
    }

    @Test
    void theBuildReferenceShowsMaskGenerateAndSchematicCategories() {
        assertEquals(true, BpCommandReference.BUILD_CATEGORIES.containsAll(Set.of("mask", "generate", "schematic")));
    }

    @Test
    void responseSchemaListsLearnedBuildPathsAndExtractCommandsReadsStructuredJson() {
        CommandDispatcher<Object> d = new CommandDispatcher<>();
        d.register(literal("bp")
            .then(literal("edit").then(literal("set").executes(c -> 1)))
            .then(literal("schematic").then(literal("save").executes(c -> 1))));
        BpCommandReference.learnFrom(d);
        BpCommandSet.learnFrom(d);

        var schema = BpCommandReference.responseJsonSchema();
        var cmdEnum = schema.getAsJsonObject("properties")
            .getAsJsonObject("commands")
            .getAsJsonObject("items")
            .getAsJsonObject("properties")
            .getAsJsonObject("command")
            .getAsJsonArray("enum");
        assertEquals(2, cmdEnum.size());
        assertEquals("bp edit set", cmdEnum.get(0).getAsString());
        assertEquals("bp schematic save", cmdEnum.get(1).getAsString());

        String json = "{\"summary\":\"Saved house\",\"commands\":[{\"command\":\"bp schematic save\",\"args\":\"house\"}]}";
        assertEquals(List.of("@offset 0 0 0 bp schematic save house"), AiService.extractCommands(json));
    }

    @Test
    void onceTheSubcommandsAreKnownProseInAReplyIsNotRunAsACommand() {
        CommandDispatcher<Object> d = new CommandDispatcher<>();
        d.register(literal("bp").then(literal("edit").then(literal("set").executes(c -> 1))));
        BpCommandSet.learnFrom(d);
        assertEquals(List.of("@offset 0 0 0 bp edit set stone"),
            AiService.extractCommands("Here is the solution:\n/bp edit set stone\nThis fills your selection."));
        assertEquals(List.of("fill ~ ~ ~ ~1 ~1 ~1 stone"),
            AiService.extractCommands("Fill the area with dirt:\nfill ~ ~ ~ ~1 ~1 ~1 stone"));
    }

    @Test
    void noBpRootGivesNoLines() {
        assertEquals(List.of(), BpCommandReference.build(new CommandDispatcher<Object>(), Set.of("edit")));
    }
}
