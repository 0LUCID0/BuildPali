package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.StoredBlock;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Proves nbt(...) and sign(...) fill their quoted template per value, become list entries, and refuse what cannot be data. */
class NbtFunctionsTest {

    private static Block block(String text) {
        int brace = text.indexOf('{');
        return StoredBlock.parse("minecraft:" + (brace < 0 ? text : text.substring(0, brace)), brace < 0 ? null : text.substring(brace));
    }

    private static Pattern parse(String text) {
        return PatternParser.parse(text, NbtFunctionsTest::block);
    }

    private static Block at(Pattern p, int x) {
        return p.apply(SessionPatternContext.of(null, null, 3), BlockPos3i.of(x, 0, 0), null);
    }

    private static String data(String text) {
        return at(parse(text), 0).getDataKey();
    }

    private static String refusal(String text) {
        return assertThrows(InputException.class, () -> parse(text), text).getKey();
    }

    @Test
    void theTemplateIsFilled() {
        assertEquals("{a:5,b:15,c:\"5th $5 it's\"}", data("nbt(chest,'{a:$i,b:$calc($i*3),c:\"$(i)th $$5 it''s\"}',i=5..5)"));
        assertEquals("{Lock:\"a b),(]\"}", data("nbt(chest[facing=north],'{Lock:\"a b),(]\"}')"));
        assertEquals("north", at(parse("nbt(chest[facing=north],'{a:1}')"), 0).getProperties().get("facing"));
    }

    @Test
    void aRangeIsAListForThePatternAroundIt() {
        Pattern inTurn = parse("linear(nbt(chest,'{n:$i}',i=1..3),stone)");
        List<String> placed = new ArrayList<>();
        for (int x = 0; x < 4; x++) placed.add(String.valueOf(at(inTurn, x).getDataKey()));
        assertEquals(Arrays.asList("{n:1}", "{n:2}", "{n:3}", "null"), placed);

        Set<String> perCell = new HashSet<>();
        for (int x = 0; x < 300; x++) perCell.add(at(parse("nbt(chest,'{n:$i}',i=1..5)"), x).getDataKey());
        assertEquals(5, perCell.size());

        assertEquals(4, ((RandomPattern) parse("stone,nbt(chest,'{n:$i}',i=1..3)")).size(), "each value counts as an entry");
    }

    @Test
    void severalRangesGiveEveryCombination() {
        Pattern inTurn = parse("linear(nbt(chest,'{f:$f,r:$r,n:$calc(($f-1)*3+$r)}',f=1..2,r=1..3))");
        List<String> placed = new ArrayList<>();
        for (int x = 0; x < 6; x++) placed.add(at(inTurn, x).getDataKey());
        assertEquals(Arrays.asList("{f:1,r:1,n:1}", "{f:1,r:2,n:2}", "{f:1,r:3,n:3}",
            "{f:2,r:1,n:4}", "{f:2,r:2,n:5}", "{f:2,r:3,n:6}"), placed, "the last range changes fastest");
        assertEquals(24, ((RandomPattern) parse("nbt(chest,'{n:$a$b$c}',a=1..2,b=1..3,c=1..4)")).size());
        assertEquals("msg.parse.template.taken_name", refusal("nbt(chest,'{n:$i}',i=1..2,i=1..3)"));
        InputException e = assertThrows(InputException.class, () -> parse("nbt(chest,'{n:$i}',i=1..100,j=1..100)"));
        assertEquals("msg.parse.template.range_too_long", e.getKey());
        assertTrue(e.getMessage().contains("i=1..100,j=1..100"), e.getMessage());
        assertEquals("msg.parse.template.range_too_long",
            refusal("nbt(chest,'{n:1}',a=1..999999999,b=1..999999999,c=1..999999999)"));
    }

    /** The data of every block the call gives, in order. */
    private static List<String> all(String call) {
        List<String> out = new ArrayList<>();
        for (Pattern p : NbtFunctions.patterns("nbt", call, call, NbtFunctionsTest::block)) out.add(at(p, 0).getDataKey());
        return out;
    }

    @Test
    void aLaterRangeMayUseAnEarlierName() {
        List<String> stairs = Arrays.asList("{n:11}", "{n:21}", "{n:22}", "{n:31}", "{n:32}", "{n:33}");
        assertEquals(stairs, all("chest,'{n:$f$r}',f=1..3,r=1..$f"));
        assertEquals(stairs, all("chest,'{n:$f$r}',f=1..3,r=1..3,where=$r<=$f"));
        assertEquals(Arrays.asList("{n:21}", "{n:31}", "{n:32}"), all("chest,'{n:$f$r}',f=1..3,r=1..$calc($f-1)"),
            "a range that is empty for some f gives nothing there");
        assertEquals("msg.parse.template.unknown_name", refusal("nbt(chest,'{n:$a}',a=1..$b,b=1..3)"), "only a name before it");
    }

    @Test
    void aConditionKeepsTheCombinationsItHoldsFor() {
        assertEquals(Arrays.asList("{n:1}", "{n:3}", "{n:5}"), all("chest,'{n:$i}',i=1..5,where=$i%2==1"));
        assertEquals(Arrays.asList("{n:1}", "{n:4}"), all("chest,'{n:$i}',where=$i < 2 || ($i > 3 && $i != 5),i=1..5"));
        assertEquals(3, ((RandomPattern) parse("nbt(chest,'{n:$i}',i=1..5,where=$i%2==1)")).size());
        assertEquals("msg.parse.template.nothing_left", refusal("nbt(chest,'{n:$i}',i=1..5,where=$i>9)"));
        assertEquals("msg.parse.template.unknown_name", refusal("nbt(chest,'{n:$i}',i=1..5,where=$zzz>1)"));
        assertEquals("msg.parse.template.where", refusal("nbt(chest,'{n:$i}',i=1..5,where=$i>)"));
        assertEquals("msg.parse.pattern.function_usage", refusal("nbt(chest,'{n:1}',where=1)"));
        InputException e = assertThrows(InputException.class, () -> parse("nbt(chest,'{n:$i}',i=1..5,where=i>2)"));
        assertEquals("msg.parse.template.write_as", e.getKey());
        assertTrue(e.getMessage().contains("where=$i>2"), e.getMessage());
    }

    /** pick(...) is drawn in each cell from the seed: the call stays one list entry, unlike a range. */
    @Test
    void aPickIsDrawnPerCellFromTheSeed() {
        Pattern p = parse("nbt(chest,'{n:$n,k:\"$k\"}',n=pick(1..3),k=pick(red,blue))");
        List<String> first = new ArrayList<>();
        List<String> again = new ArrayList<>();
        List<String> other = new ArrayList<>();
        for (int x = 0; x < 300; x++) {
            BlockPos3i cell = BlockPos3i.of(x, 0, 0);
            first.add(p.apply(SessionPatternContext.of(null, null, 3), cell, null).getDataKey());
            again.add(p.apply(SessionPatternContext.of(null, null, 3), cell, null).getDataKey());
            other.add(p.apply(SessionPatternContext.of(null, null, 4), cell, null).getDataKey());
        }
        assertEquals(first, again, "the same seed gives the same data");
        assertNotEquals(first, other, "another seed gives other data");
        assertEquals(6, new HashSet<>(first).size(), "three numbers with two words");

        Pattern inTurn = parse("linear(nbt(chest,'{i:$i,n:$n}',i=1..2,n=pick(5..6)),stone)");
        assertTrue(at(inTurn, 0).getDataKey().startsWith("{i:1,") && at(inTurn, 1).getDataKey().startsWith("{i:2,"));
        assertNull(at(inTurn, 2).getDataKey(), "a range is an entry per value, a pick adds none");
        assertEquals("msg.parse.template.taken_name", refusal("nbt(chest,'{n:$i}',i=1..2,i=pick(1,2))"));
        assertEquals("msg.parse.template.bad_range", refusal("nbt(chest,'{n:$i}',i=pick(1))"));
        assertEquals("msg.parse.template.range_too_long", refusal("nbt(chest,'{n:$i}',i=pick(1..5000))"));
    }

    @Test
    void aSignTakesItsLines() {
        assertEquals("{front_text:{messages:['{\"text\":\"No. 2\"}','{\"text\":\"it\\'s \\\\\"x\\\\\"\"}',"
                + "'{\"text\":\"\"}','{\"text\":\"\"}']}}",
            data("sign(oak_sign,'No. $i','it''s \"x\"',i=2..2)"));
        assertEquals("msg.parse.pattern.function_usage", refusal("sign(oak_sign,'1','2','3','4','5')"));
    }

    @Test
    void mistakesAreRefused() {
        assertEquals("msg.parse.template.unknown_name_near", refusal("nbt(chest,'{n:$indx}',index=1..3)"));
        assertEquals("msg.parse.template.unknown_name", refusal("nbt(chest,'{n:$i}')"));
        assertEquals("msg.parse.template.range_too_long", refusal("nbt(chest,'{n:$i}',i=1..5000)"));
        assertEquals("msg.parse.template.bad_range", refusal("nbt(chest,'{n:$i}',i=5)"));
        assertEquals("msg.parse.pattern.function_usage", refusal("nbt(chest)"));
        assertEquals("msg.parse.pattern.function_usage", refusal("nbt(chest,'n:1')"));
        assertEquals("msg.parse.pattern.unbalanced_brackets", refusal("nbt(chest,'{n:1})"));
        InputException e = assertThrows(InputException.class, () -> parse("nbt(chest,{Lock:'k'})"));
        assertEquals("msg.parse.pattern.nbt_needs_quotes", e.getKey());
        String fixed = "nbt(chest,'{Lock:''k''}')";
        assertTrue(e.getMessage().contains(fixed), e.getMessage());
        assertEquals("{Lock:'k'}", data(fixed));
    }

    @Test
    void biomesPrintAsTheyAreWritten() {
        assertEquals("biome(minecraft:desert)", parse("biome(desert)").toString());
        assertEquals("biome(minecraft:desert)",
            dev.buildpali.core.logic.edit.mask.MaskParser.parse("biome(desert)").toString());
    }
}
