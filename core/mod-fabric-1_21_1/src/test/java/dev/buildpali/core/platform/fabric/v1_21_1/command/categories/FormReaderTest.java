package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.api.type.TypeRegistry;
import dev.buildpali.core.logic.command.form.CommandForm;
import dev.buildpali.core.logic.type.BuiltinTypes;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.FormReader;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that every argument of the /bp tree has a registry type, and that a parsed command's standard form prints a
 * canonical line that reads back to the same form.
 */
class FormReaderTest {

    private static final Pattern ARG = Pattern.compile("<([^:>]+):([^>]+)>");

    @Test
    void everyArgumentInTheTreeHasARegistryType() {
        CommandNode<ServerCommandSource> bp = TestCommandTree.open().getRoot().getChild("bp");
        List<String> lines = FormReader.signatures(bp);
        assertTrue(lines.size() > 300, "the tree has its commands: " + lines.size());
        TypeRegistry registry = BuiltinTypes.registry();
        List<String> bad = new ArrayList<>();
        for (String line : lines) {
            Matcher m = ARG.matcher(line);
            while (m.find()) {
                try {
                    registry.resolve(m.group(2));
                } catch (IllegalArgumentException e) {
                    bad.add(line + " -> " + e.getMessage());
                }
            }
        }
        assertTrue(bad.isEmpty(), () -> bad.size() + " arguments without a registry type, e.g. " + bad.subList(0, Math.min(5, bad.size())));
    }

    @Test
    void anArgumentCarriesItsRangeAndTheOptionsSlotIsOptions() {
        CommandNode<ServerCommandSource> bp = TestCommandTree.open().getRoot().getChild("bp");
        List<String> lines = FormReader.signatures(bp);
        assertTrue(lines.contains("bp generate cylinder <pattern:pattern> <radius:number(0.1..1000)> <height:integer(1..4064)> <opts:options>")
            || lines.stream().anyMatch(l -> l.startsWith("bp generate cylinder <pattern:pattern> <radius:") && l.endsWith("<height:integer(1..4064)> <opts:options>")),
            () -> lines.stream().filter(l -> l.startsWith("bp generate cylinder")).toList().toString());
        assertTrue(lines.stream().anyMatch(l -> l.startsWith("bp edit caves <density:number(0..1)>")));
    }

    @Test
    void theWholeTreeMakesAGrammarWhoseRulesAreAllDefined() {
        List<String> lines = FormReader.signaturesOf(TestCommandTree.open());
        String g = dev.buildpali.core.logic.command.form.CommandGrammar.gbnf(lines, BuiltinTypes.registry());
        java.util.Set<String> defined = new java.util.HashSet<>();
        for (String l : g.split("\n")) if (l.contains(" ::= ")) defined.add(l.substring(0, l.indexOf(" ::= ")));
        java.util.Set<String> used = new java.util.TreeSet<>();
        for (String l : g.split("\n")) {
            if (!l.contains(" ::= ")) continue;
            String body = l.substring(l.indexOf(" ::= ") + 5)
                .replaceAll("\"(\\\\.|[^\"\\\\])*\"", " ").replaceAll("\\[[^\\]]*\\]", " ");
            Matcher m = Pattern.compile("[a-z][a-z0-9-]*").matcher(body);
            while (m.find()) used.add(m.group());
        }
        assertTrue(used.containsAll(java.util.List.of("t-options", "t-point", "t-mask", "tok", "num", "coord")), () -> "the check saw: " + used);
        used.removeAll(defined);
        assertTrue(used.isEmpty(), () -> "rules used but not defined: " + used);
        assertEquals(lines.size(), dev.buildpali.core.logic.command.form.CommandGrammar
            .jsonSchema(lines, BuiltinTypes.registry()).getAsJsonArray("anyOf").size());
    }

    @Test
    void theCanonicalLineReadsBackToTheSameForm() throws Exception {
        for (String line : List.of(
                "bp edit noise value 0.25 seed=0 at=pos2",
                "bp edit caves 0.7 mask=stone seed=42",
                "bp near replace stone dirt 5",
                "bp selection pos1 ~ ~1 ~",
                "bp generate cylinder stone 4 10 -h",
                "bp tool brush layer grass_block 5 base=stone mid=dirt",
                "bp history undo block 3",
                "bp history undo tool 2",
                "bp history rollback Steve inselection=true",
                "bp selection expand max up",
                "bp selection refine convex")) {
            CommandForm form = read(line);
            CommandForm again = read(form.canonical());
            assertEquals(form, again, line);
            assertEquals(form.canonical(), again.canonical(), line);
        }
    }

    @Test
    void optionsAreSortedAndFlagsExpanded() throws Exception {
        CommandForm a = read("bp generate cylinder stone 4 10 -h");
        CommandForm b = read("bp generate cylinder stone 4 10 hollow=true");
        assertEquals(a, b);
        assertEquals(List.of("bp", "generate", "cylinder"), a.path());
        assertEquals("bp generate cylinder stone 4 10 hollow=true", a.canonical());
        assertEquals("mask", read("bp edit caves 0.7 mask=stone seed=42").options().keySet().iterator().next());
        assertEquals("point", read("bp selection pos1 ~ ~1 ~").slots().get(0).type());
    }

    private static CommandForm read(String line) throws Exception {
        CommandDispatcher<ServerCommandSource> d = TestCommandTree.open();
        ParseResults<ServerCommandSource> parsed = d.parse(line, null);
        assertTrue(parsed.getExceptions().isEmpty() && !parsed.getReader().canRead(), () -> "does not parse: " + line);
        return FormReader.read(parsed.getContext().build(line));
    }
}
