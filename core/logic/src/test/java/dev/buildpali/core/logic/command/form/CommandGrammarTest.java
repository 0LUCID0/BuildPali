package dev.buildpali.core.logic.command.form;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.buildpali.core.logic.type.BuiltinTypes;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the typed-line reading and the GBNF and JSON schema made from it. */
class CommandGrammarTest {

    private static final List<String> LINES = Arrays.asList(
        "bp edit caves",
        "bp edit caves <density:number(0..100)> <opts:options>",
        "bp edit stack <count:integer(1..)> <dir:direction>",
        "bp selection pos1 <point:point>",
        "bp history snapshot <index:integer> select");

    @Test
    void aTypedLineSplitsIntoPathAndArguments() {
        CommandCatalog.Signature s = CommandCatalog.parse("bp history snapshot <index:integer> select");
        assertEquals(Arrays.asList("bp", "history", "snapshot"), s.path);
        assertEquals("index", s.args.get(0).name);
        assertEquals("integer", s.args.get(0).type);
        assertEquals("literal", s.args.get(1).type);
        assertEquals("select", s.args.get(1).name);
        assertTrue(CommandCatalog.parse("bp edit caves").args.isEmpty());
    }

    @Test
    void gbnfHasOneAlternativePerLineAndOneRulePerType() {
        String g = CommandGrammar.gbnf(LINES, BuiltinTypes.registry());
        assertTrue(g.startsWith("root ::= c0 | c1 | c2 | c3 | c4\n"), g);
        assertTrue(g.contains("c1 ::= \"bp edit caves\" \" \" t-number \" \" t-options\n"), g);
        assertTrue(g.contains("c4 ::= \"bp history snapshot\" \" \" t-integer \" \" \"select\"\n"), g);
        assertTrue(g.contains("t-direction ::= (\"up\" | \"down\""), g);
        assertTrue(g.contains("t-point ::= (\"me\" | \"aim\" | \"pos1\" | \"pos2\" | coord \" \" coord \" \" coord)"), g);
        assertTrue(g.contains("\ncoord ::= "), g);
        assertEquals(1, g.split("t-integer ::=", -1).length - 1, "one rule per type, however many lines use it");
    }

    @Test
    void theJsonSchemaTypesAndBoundsEachArgument() {
        JsonObject schema = CommandGrammar.jsonSchema(LINES, BuiltinTypes.registry());
        JsonArray any = schema.getAsJsonArray("anyOf");
        assertEquals(LINES.size(), any.size());
        JsonObject caves = any.get(1).getAsJsonObject().getAsJsonObject("properties");
        assertEquals("bp edit caves", caves.getAsJsonObject("command").get("const").getAsString());
        JsonObject density = caves.getAsJsonObject("density");
        assertEquals("number", density.get("type").getAsString());
        assertEquals(0, density.get("minimum").getAsDouble());
        assertEquals(100, density.get("maximum").getAsDouble());
        JsonObject count = any.get(2).getAsJsonObject().getAsJsonObject("properties").getAsJsonObject("count");
        assertEquals("integer", count.get("type").getAsString());
        assertEquals(1, count.get("minimum").getAsDouble());
        assertFalse(count.has("maximum"));
        JsonObject dir = any.get(2).getAsJsonObject().getAsJsonObject("properties").getAsJsonObject("dir");
        assertTrue(dir.getAsJsonArray("enum").toString().contains("\"north\""));
        assertEquals("select", any.get(4).getAsJsonObject().getAsJsonObject("properties").getAsJsonObject("select").get("const").getAsString());
        assertFalse(any.get(0).getAsJsonObject().get("additionalProperties").getAsBoolean());
    }

    @Test
    void commandListSchemaAndStructuredResponseParseStripDuplicatePrefixes() {
        JsonObject schema = CommandGrammar.commandListJsonSchema(Arrays.asList("bp edit set", "bp generate sphere"));
        JsonArray cmdEnum = schema.getAsJsonObject("properties")
            .getAsJsonObject("commands")
            .getAsJsonObject("items")
            .getAsJsonObject("properties")
            .getAsJsonObject("command")
            .getAsJsonArray("enum");
        assertEquals(2, cmdEnum.size());
        assertEquals("bp edit set", cmdEnum.get(0).getAsString());

        String structured = "{\"summary\":\"Filled selection and built sphere.\","
            + "\"commands\":["
            + "{\"command\":\"bp edit set\",\"args\":\"/bp edit set stone\"},"
            + "{\"command\":\"bp generate sphere\",\"args\":\"glass 15 hollow=true\"}"
            + "]}";
        assertEquals(
            Arrays.asList("bp edit set stone", "bp generate sphere glass 15 hollow=true"),
            CommandGrammar.parseStructuredCommands(structured));
        assertEquals("Filled selection and built sphere.", CommandGrammar.parseStructuredSummary(structured));
        assertNull(CommandGrammar.parseStructuredCommands("/bp edit set stone"));
        assertNull(CommandGrammar.parseStructuredSummary("Plain reply"));
    }
}
