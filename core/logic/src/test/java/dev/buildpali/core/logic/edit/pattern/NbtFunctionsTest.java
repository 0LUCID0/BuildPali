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
