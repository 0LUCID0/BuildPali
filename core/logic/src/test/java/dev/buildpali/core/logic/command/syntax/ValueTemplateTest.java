package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.command.syntax.ClosestName;
import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.expression.ExpressionParser;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Proves the template layer fills names, parts, ranges and {@code $calc} as the symbol table says, refuses the rest at
 * its place, and never calculates outside {@code $calc}, reads a value again, loops, or runs anything.
 */
class ValueTemplateTest {

    private static class Values implements ValueTemplate.Scope {
        final Map<String, String> values = new LinkedHashMap<>();
        final boolean optional;

        Values(boolean optional, String... namesAndValues) {
            this.optional = optional;
            for (int i = 0; i < namesAndValues.length; i += 2) values.put(namesAndValues[i], namesAndValues[i + 1]);
        }

        @Override public String value(String name) { return values.get(name); }
        @Override public List<String> items(String name) {
            String value = values.get(name);
            return value.isEmpty() ? new ArrayList<>() : Arrays.asList(value.split(","));
        }
        @Override public Collection<String> names() { return values.keySet(); }
        @Override public boolean optionalPlaces() { return optional; }
    }

    private static final Values SCOPE = new Values(false, "wall", "stone,dirt", "r", "10", "half", "0.5", "tricky", "$r $$ $calc(1)",
        "word", "stone", "one", "1", "nothing", "", "span", "1..5", "wall_top", "glass", "size", "5,10", "low", "-3", "x", "10", "huge", "1e999");

    private static String fill(String text) {
        return ValueTemplate.fill(text, SCOPE, ExpressionParser.VALUES);
    }

    private static ValueTemplate.TemplateException refused(String key, int position, String text) {
        ValueTemplate.TemplateException e = assertThrows(ValueTemplate.TemplateException.class, () -> fill(text), text);
        assertEquals("msg.parse.template." + key, e.getKey(), text);
        assertEquals(position, e.position(), text);
        return e;
    }

    @Test
    void namesAreFilled() {
        assertEquals("set stone,dirt", fill("set $wall"));
        assertEquals("(10,10)", fill("($r,$r)"));
        assertEquals("glass stone,dirt_top stone,dirt.2", fill("$wall_top $(wall)_top $(wall).2"));
        assertEquals("10..20", fill("$r..20"));
        assertEquals("10.", fill("$r."));
        assertEquals("no places", fill("no places"));
    }

    @Test
    void partsAreFilledOrRefused() {
        assertEquals("stone dirt!", fill("$wall[0] $wall[1]!"));
        assertEquals("dirt dirt stone", fill("$wall[$one] $wall[$(one)] $word[0]"));
        assertEquals("3", fill("$calc($size[0]-$one*2)"));
        assertEquals("5,12", ValueTemplate.numbers("$size[0],$size[$one]+2", SCOPE, ExpressionParser.VALUES));
        assertEquals("2 1 0", fill("$wall.length $word.length $nothing.length"));
        assertEquals("0..1", ValueTemplate.numbers("0..$wall.length-1", SCOPE, ExpressionParser.VALUES));
        refused("no_item", 2, "a $wall[2]");
        refused("item_not_whole", 0, "$wall[$half]");
        refused("item_not_whole", 0, "$wall[$word]");
        for (String no : new String[]{"$wall[-1]", "$wall[0..1]", "$wall[$one-1]", "$wall[x]"}) refused("not_an_index", 0, no);
        refused("unknown_name", 0, "$zzzzzzzz[0]");
        refused("unknown_name", 6, "$wall[$zzzzzzzz]");
        refused("no_part", 0, "$wall.x");
        InputException number = assertThrows(InputException.class, () -> fill("$wall.1"));
        assertTrue(number.getMessage().contains("has no part .1, only .length"), number.getMessage());
    }

    @Test
    void aBlockStateAfterAValueIsNoItem() {
        assertEquals("stone[facing=north] dirt[axis=x]", fill("$word[facing=north] $wall[1][axis=x]"));
        assertEquals("stone[level=10]", fill("$word[level=$r]"));
        assertEquals("stone[0] stone[] stone[", fill("$(word)[0] $word[] $word["));
    }

    @Test
    void aFunctionFillsTheItemsOfItsOwnNames() {
        assertEquals("sign(a,'$n[0] dirt',n=1..2)", fill("sign(a,'$n[0] $wall[1]',n=1..2)"));
        assertEquals("sign(a,'$n[$(i)]',n=1..2,i=0..1)", fill("sign(a,'$n[$i]',n=1..2,i=0..1)"));
        assertEquals("sign(a,'$n.length',n=1..2)", fill("sign(a,'$n.length',n=1..2)"));
    }

    @Test
    void aRangeGoesThroughTheItemsOfAValue() {
        assertEquals(Arrays.asList("stone", "dirt"), expand("$b", "b", "$wall"));
        assertEquals(Arrays.asList("stone"), expand("$b", "b", "$(word)"), "one item: once");
        assertEquals(Arrays.asList("1..5"), expand("$b", "b", "$span"), "a value is its items, never a range to read");
        assertEquals(Arrays.asList("1", "2"), expand("$i", "i", "1..$wall.length"));
        assertEquals("msg.parse.template.nothing_left", assertThrows(InputException.class, () -> expand("$b", "b", "$nothing")).getKey());
        Map<String, String> two = new LinkedHashMap<>();
        two.put("block", "$wall");
        two.put("i", "1..3");
        List<String> out = new ArrayList<>();
        for (ValueTemplate.Scope each : ValueTemplate.combinations(two, "$i!=2", SCOPE, ExpressionParser.VALUES)) {
            out.add(ValueTemplate.fill("$block $i", each, ExpressionParser.VALUES));
        }
        assertEquals(Arrays.asList("stone 1", "stone 3", "dirt 1", "dirt 3"), out);
    }

    @Test
    void dollarDollarIsADollarAndALoneOneIsRefused() {
        assertEquals("$wall costs $5", fill("$$wall costs $$5"));
        for (String bad : new String[]{"ab $", "ab $5", "ab $ x", "ab $()", "ab $(a b)", "ab $(1a)", "ab $-r"}) refused("stray_dollar", 3, bad);
        refused("unclosed", 0, "$(wall");
        refused("unclosed", 0, "$(r+(1)");
        refused("unclosed", 0, "$calc((1)");
    }

    @Test
    void unknownNamesAreRefusedWithACloseOne() {
        InputException e = refused("unknown_name_near", 4, "set $wal");
        assertEquals("wall", e.getArgs()[3]);
        assertEquals("nothing_like_it", refused("unknown_name", 4, "set $nothing_like_it").unknownName());
        assertNull(refused("stray_dollar", 0, "$5").unknownName());
        assertEquals("wall", refused("unknown_name_near", 0, "$Wall").getArgs()[3], "names are small, everywhere");
        assertEquals("edit", ClosestName.of("edti", Arrays.asList("selection", "edit")));
        assertNull(ClosestName.of("zzzzzzzzzz", Arrays.asList("selection", "edit")));
    }

    @Test
    void optionalPlacesOnlyWhereTheyMeanSomething() {
        refused("optional_not_here", 4, "set $wall?");
        Values plan = new Values(true, "mask", "stone");
        assertEquals("copy mask=stone", ValueTemplate.fill("copy $mask? $gone?", plan, null));
    }

    @Test
    void escapedTextComesBackAsItWas() {
        for (String text : new String[]{"", "$", "$$", "$wall $(r) $calc(1)", "regex('a$') $x", "regex('it$", "a$"}) {
            assertEquals(text, fill(ValueTemplate.escape(text)), text);
        }
    }

    @Test
    void theTemplateOfAFunctionKeepsItsOwnNames() {
        // i is nbt's; the outer r goes in, and what nbt reads again is written for it
        assertEquals("nbt(chest,'{a:$(i),b:10,c:$calc(($(i))*(10.0)),d:20,e:$$5}',i=1..3) 10",
            fill("nbt(chest,'{a:$i,b:$r,c:$calc($i*$r),d:$calc($r*2),e:$$5}',i=1..3) $r"));
        assertEquals("sign(stone,'a','$(i)',i=1..10)", fill("sign($word,'a','$i',i=1..$r)"));
        assertEquals("nbt(chest,'$$r $$$$ $$calc(1)')", fill("nbt(chest,'$tricky')"));
        assertEquals("nbt(chest,'it''s')", ValueTemplate.fill("nbt(chest,'$q')", new Values(false, "q", "it's"), null));
        refused("unknown_name", 1, "nbt(chest,'$j',i=1..3)");
        // ranges and the condition use the names of the call, and take the outer values
        assertEquals("nbt(chest,'$(f)',f=1..10,k=1..$(f),where=$(k)!=10) 10",
            fill("nbt(chest,'$f',f=1..$r,k=1..$f,where=$k!=$r) $r"));
        // no template of a function: an ordinary quoted word
        assertEquals("say('10')", fill("say('$r')"));
        for (String text : new String[]{"nbt(chest,'{a:$(i)} $$',i=1..3) $x", "nbt(chest,'{a:"}) {
            assertEquals(text, fill(ValueTemplate.escape(text)), text);
        }
    }

    @Test
    void aRegularExpressionKeepsItsDollar() {
        assertEquals("regex('.*_log$') 10", fill("regex('.*_log$') $r"));
    }

    @Test
    void valuesAreNotReadAgain() {
        assertEquals("$r $$ $calc(1)", fill("$tricky"));
    }

    @Test
    void onlyCalcCalculates() {
        assertEquals("10*2+1", fill("$r*2+1"));
        assertEquals("21", fill("$calc($r*2+1)"));
        assertEquals("5", fill("$calc($(r) * $half)"));
        assertEquals("30 9 -9", fill("$calc($size[1]*3) $calc($low**2) $calc(-3**2)"), "a value is one number, sign and all");
        assertEquals("12", fill("$calc($x + 2)"), "$x is a value, x the place of a cell");
        assertEquals("0.3", fill("$calc(0.1+0.2)"));
        assertEquals("3 4", fill("$calc(max(1, (3))) $calc(2**2)"));
        assertEquals("-2", fill("$calc(0-2)"));
        assertEquals("calc(1+1)", fill("calc(1+1)"));
        for (String bad : new String[]{"$calc()", "$calc(1+)", "$calc(1/0)", "$calc($word)", "$calc($missing)", "$calc(missing)", "$calc(y)",
            "$calc(2$r)", "$calc($r?)", "$calc($$r)", "$calc($huge)", "$calc(perlin(1,2,3))", "$calc(is('stone'))"}) refused("calc", 0, bad);
        assertThrows(ValueTemplate.TemplateException.class, () -> ValueTemplate.fill("$calc(1)", SCOPE, null));
    }

    @Test
    void aCalculationWrittenAnotherWayIsRefusedWithItsNotation() {
        String[][] slips = {{"$calc(r*2)", "$calc($r*2)"}, {"$calc(R * half)", "$calc($r * $half)"}, {"$(r+1)", "$calc($r+1)"},
            {"$(1+1)", "$calc(1+1)"}, {"$($r*(2+1))", "$calc($r*(2+1))"}, {"$calc(max(r, $size[1]))", "$calc(max($r, $size[1]))"},
            {"$calc(x + 1)", "$calc($x + 1)"}};
        for (String[] slip : slips) {
            InputException e = refused("write_as", 0, slip[0]);
            assertEquals(slip[1], e.getArgs()[1], slip[0]);
            fill(slip[1]);
        }
        for (String text : new String[]{"say hi", "", "word + 1", "nothing_like_it + 1", "y < 64"}) {
            assertNull(ValueTemplate.asCalculation(text, SCOPE, ExpressionParser.VALUES), text);
        }
    }

    @Test
    void numbersAreShortAndWithoutAnExponent() {
        assertEquals("3", ValueTemplate.number(3.0));
        assertEquals("0", ValueTemplate.number(-0.0));
        assertEquals("100000000000000000000", ValueTemplate.number(1e20));
        assertEquals("0.0000001", ValueTemplate.number(1e-7));
        assertEquals("0.3333333333", ValueTemplate.number(1 / 3.0));
    }

    private static List<String> expand(String text, String name, String range) {
        List<String> out = new java.util.ArrayList<>();
        for (ValueTemplate.Scope each : ValueTemplate.combinations(
                java.util.Collections.singletonMap(name, range), null, SCOPE, ExpressionParser.VALUES)) {
            out.add(ValueTemplate.fill(text, each, ExpressionParser.VALUES));
        }
        return out;
    }

    @Test
    void rangesRepeatTheText() {
        assertEquals(Arrays.asList("s1 at 3 10", "s2 at 6 10", "s3 at 9 10"), expand("s$i at $calc($i*3) $r", "i", "1..3"));
        assertEquals(Arrays.asList("-1", "0", "1"), expand("$i", "i", "-1..1"));
        assertEquals(Arrays.asList("7"), expand("$r", "r", "7..7"), "the inner name hides the outer");
        assertEquals("10", fill("$r"), "and only inside");
        assertThrows(InputException.class, () -> expand("$i[1]", "i", "1..2"));
    }

    @Test
    void rangesAreBounded() {
        assertEquals(ValueTemplate.MAX_EXPANSIONS, expand("$i", "i", "1.." + ValueTemplate.MAX_EXPANSIONS).size());
        String[][] bad = {{"0.." + ValueTemplate.MAX_EXPANSIONS, "range_too_long"}, {"-999999999..999999999", "range_too_long"},
            {"3..1", "reversed_range"}, {"1..", "bad_range"}, {"..3", "bad_range"}, {"1...3", "bad_range"}, {"1.5..3", "bad_range"},
            {"a..b", "bad_range"}, {"1..99999999999", "bad_range"}};
        for (String[] c : bad) {
            InputException e = assertThrows(InputException.class, () -> expand("$i", "i", c[0]), c[0]);
            assertEquals("msg.parse.template." + c[1], e.getKey(), c[0]);
        }
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 40000; i++) big.append("$r");
        assertThrows(InputException.class, () -> fill(big.toString()));
    }

    @Test
    void aDeclaredNameIsFree() {
        for (String name : new String[]{"i", "wall_2", "_a", "x", "pi", "sin"}) ValueTemplate.requireFree(name);
        for (String name : new String[]{"calc", "pos1", "facing", "hand", "player"}) {
            InputException e = assertThrows(InputException.class, () -> ValueTemplate.requireFree(name), name);
            assertEquals("msg.parse.template.taken_name", e.getKey(), name);
        }
        for (String name : new String[]{"", "2a", "a-b", "a b", null}) {
            InputException e = assertThrows(InputException.class, () -> ValueTemplate.requireFree(name));
            assertEquals("msg.parse.template.bad_name", e.getKey(), name);
        }
        InputException capital = assertThrows(InputException.class, () -> ValueTemplate.requireFree("myWall"));
        assertEquals("mywall", capital.getArgs()[1], "the small name is shown, not taken silently");
        assertEquals("a", ValueTemplate.soleName("$a"));
        assertEquals("a", ValueTemplate.soleName("$(a)"));
        for (String text : new String[]{"a", "$", "$a.b", "$a[0]", "$a b", "$(a", "$$a"}) assertNull(ValueTemplate.soleName(text), text);
    }

    // What templates will not become (COMMAND_FORM_DESIGN section 4).

    @Test
    void noLoops() {
        refused("unknown_name", 0, "$while(1){a}");
        refused("calc", 0, "$calc(while(1,2))");
        refused("calc", 0, "$calc(1..3)");
    }

    @Test
    void noRecursion() {
        Values self = new Values(false, "a", "$a$a", "b", "$c", "c", "$b");
        assertEquals("$a$a $c", ValueTemplate.fill("$a $b", self, ExpressionParser.VALUES));
        InputException e = refused("calc", 0, "$calc($calc(1))");
        assertEquals("msg.parse.template.calc_inside", ((InputException) e.getArgs()[3]).getKey());
    }

    @Test
    void noChangingVariables() {
        assertEquals("10=11", fill("$r=11"));
        assertEquals("10++ 10", fill("$r++ $r"));
        refused("calc", 0, "$calc($r = 11)");
        refused("calc", 0, "$calc($r += 1)");
        assertEquals("10", fill("$r"));
    }

    @Test
    void noCommands() {
        refused("unknown_name", 0, "$run(say hi)");
        refused("stray_dollar", 0, "$(bp edit undo)");
        refused("stray_dollar", 0, "${r}");
        refused("calc", 0, "$calc(run('bp edit undo'))");
    }
}
