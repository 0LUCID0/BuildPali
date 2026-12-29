package dev.buildpali.core.logic.type;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.buildpali.api.type.BasicTypes;
import dev.buildpali.api.type.TypeRegistry;
import dev.buildpali.api.type.ValueType;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Checks the type registry contract: hierarchy, accepts agreeing with parse, type expressions and refused names. */
class TypeRegistryTest {

    private final TypeRegistry registry = BuiltinTypes.registry();

    private ValueType type(String expression) {
        return registry.resolve(expression);
    }

    /** accepts(t) is true exactly when parse(t) returns. */
    private static void agrees(ValueType type, String text) {
        boolean parsed;
        try {
            type.parse(text);
            parsed = true;
        } catch (IllegalArgumentException e) {
            parsed = false;
        }
        assertEquals(type.accepts(text), parsed, type.name() + " on '" + text + "'");
    }

    @Test
    void typesNarrowTheirParentsAndDeeperIsMoreSpecific() {
        ValueType integer = type("integer"), number = type("number"), word = type("word");
        assertTrue(integer.isA(number) && number.isA(word) && word.isA(type("string")));
        assertFalse(number.isA(integer));
        assertTrue(integer.depth() > number.depth() && number.depth() > word.depth());
        assertTrue(type("pattern").isA(word) && type("player").isA(word));
        assertEquals(Arrays.asList("string", "word", "number", "integer", "boolean", "pattern", "mask", "player", "entities", "point", "id", "expression", "options", "direction", "axis", "maze_algorithm", "noise"), registry.names());
    }

    @Test
    void numbersAreFiniteDecimalsAndIntegersFitACoordinate() {
        ValueType number = type("number"), integer = type("integer");
        assertEquals(-0.5, number.parse("-0.5"));
        assertEquals(1000.0, number.parse("1e3"));
        for (String bad : new String[]{"NaN", "Infinity", "0x10", "1e400", "1.5f", "", " 1"}) assertFalse(number.accepts(bad), bad);
        assertEquals(-64, integer.parse("-64"));
        for (String bad : new String[]{"1.5", "2147483648", "1e3"}) assertFalse(integer.accepts(bad), bad);
        assertEquals(Arrays.asList("true"), type("boolean").suggestions("t"));
        for (String t : new String[]{"5", "-0.5", "1e3", "NaN", "x", "true", "2147483648", "stone[", "@s"})
            for (String name : registry.names()) agrees(type(name), t);
    }

    @Test
    void aRangeNarrowsANumberTypeAndADefaultMustFit() {
        ValueType height = type("integer(1..64)");
        assertTrue(height.accepts("1") && height.accepts("64"));
        assertFalse(height.accepts("0") || height.accepts("65") || height.accepts("2.5"));
        assertTrue(height.isA(type("integer")));
        assertEquals(type("integer").depth() + 1, height.depth());
        assertTrue(type("number(0..)").accepts("1e6"));
        assertFalse(type("number(..0)").accepts("0.1"));
        ValueType ratio = type("number(0.01..1.5)");
        assertTrue(ratio.accepts("0.01") && ratio.accepts("1.5"));
        assertFalse(ratio.accepts("0.001") || ratio.accepts("1.6"));

        ValueType withDefault = type("integer(default=5)");
        assertEquals("5", withDefault.defaultText());
        assertEquals(type("integer").depth(), withDefault.depth());
        assertNull(type("integer").defaultText());
        assertEquals("stone,dirt", type("pattern(default='stone,dirt')").defaultText());
        agrees(height, "65");
    }

    @Test
    void badTypeExpressionsAreRefusedWithAReason() {
        for (String bad : new String[]{"integer(1..4, default=9)", "pattern(1..4)", "integer(4..1)", "integer(1..2, 3..4)",
                "integer(1.5..4)", "colour", "integer(size=3)", "integer(1..4", "list()", "list(string)", "list(word, word)"})
            assertThrows(IllegalArgumentException.class, () -> type(bad), bad);
    }

    @Test
    void aListSplitsAtTopLevelCommasSoAMixNeedsParentheses() {
        ValueType patterns = type("list(pattern)");
        assertEquals(Arrays.asList("(stone,dirt)", "glass"), patterns.parse("(stone,dirt),glass"));
        assertEquals(3, ((java.util.List<?>) patterns.parse("stone,dirt,glass")).size());
        assertEquals(Arrays.asList(1, 2, 3), type("list(integer(1..3))").parse("1,2,3"));
        assertFalse(type("list(integer(1..3))").accepts("1,4"));
        assertFalse(patterns.accepts(""));
    }

    @Test
    void patternsAndMasksAcceptByShapeAndPlayersByNameOrSelector() {
        ValueType pattern = type("pattern"), player = type("player");
        assertTrue(pattern.accepts("oak_stairs[facing=north]") && pattern.accepts("noise(simplex,stone,dirt)"));
        for (String bad : new String[]{"stone[", "a)b(", "stone dirt", "'open"}) assertFalse(pattern.accepts(bad), bad);
        assertTrue(type("mask").accepts("!(stone|dirt)"));
        assertTrue(player.accepts("Steve_1") && player.accepts("@s") && player.accepts("@p[distance=..5]"));
        assertFalse(player.accepts("no-name") || player.accepts("seventeen_letters"));
    }

    @Test
    void aNameIsRegisteredOnceAndListIsReserved() {
        TypeRegistry r = TypeRegistry.withBasics();
        assertThrows(IllegalArgumentException.class, () -> r.register(BasicTypes.INTEGER));
        assertThrows(IllegalArgumentException.class, () -> r.register(new Named("list", null)));
        assertThrows(IllegalArgumentException.class, () -> r.register(new Named("Width", null)));
        assertThrows(IllegalArgumentException.class, () -> r.register(new Named("width", BuiltinTypes.PATTERN)));
        r.register(new Named("width", BasicTypes.INTEGER));
        assertTrue(r.resolve("width").isA(BasicTypes.NUMBER));
    }

    private static final class Named extends BasicTypes.Simple {
        Named(String name, ValueType parent) {
            super(name, parent);
        }

        @Override public boolean accepts(String text) { return parent() == null || parent().accepts(text); }
        @Override protected Object read(String text) { return text; }
    }
}
