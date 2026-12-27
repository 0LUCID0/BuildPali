package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import java.io.StringReader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises user function signatures, lexical binding and failed reloads through both parsers. */
class UserFunctionsTest {
    private static final String CHOOSE = "{'type':'pattern','name':'choose_block','parameters':["
        + "{'name':'match','type':'mask'},{'name':'yes','type':'pattern'},"
        + "{'name':'no','type':'pattern','fallback':'existing()'}],'body':'if($match,$yes,$no)'}";
    private static final String FILTER = "{'type':'mask','name':'either','parameters':["
        + "{'name':'a','type':'mask'},{'name':'b','type':'mask','fallback':'false'}],'body':'$a|$b'}";

    private static void load(String entries) {
        UserFunctions.load(new StringReader(("[" + entries + "]").replace('\'', '"')));
    }

    @Test void composesFiveTypedResultsInAnEdit() {
        load("{'name':'origin','type':'position','body':'position(10,64,20)'},"
            + "{'name':'step','type':'offset','parameters':[{'name':'n','type':'number','fallback':'3'}],'body':'offset($n,4,0)'},"
            + "{'name':'reach','type':'number','parameters':[{'name':'d','type':'offset'}],'body':'length($d)'},"
            + "{'name':'area','type':'mask','parameters':[{'name':'p','type':'position'}],'body':'within($p,reach(step()))'},"
            + "{'name':'paint','type':'pattern','body':'if(area(translate(origin(),step())),minecraft:dirt,minecraft:sand)'}");
        assertEquals(5, FunctionValues.number("distance(origin(),translate(origin(),step()))"));
        assertEquals(BlockPos3i.of(3,4,0), FunctionValues.offset("difference(translate(origin(),step()),origin())"));
        dev.buildpali.api.edit.pattern.Pattern pattern = PatternParser.parse("paint()", SimpleBlock::of);
        assertEquals("minecraft:dirt", pattern.apply(null, BlockPos3i.of(18,68,20), SimpleBlock.of("stone")).getId());
        assertEquals("minecraft:sand", pattern.apply(null, BlockPos3i.of(19,68,20), SimpleBlock.of("stone")).getId());
        assertNotNull(PatternParser.parse("offset(step(),minecraft:dirt)", SimpleBlock::of));
        assertNotNull(MaskParser.parse("offset(step(),true)"));
        assertNotNull(PatternParser.parse("weight(reach(step()),minecraft:dirt),minecraft:sand", SimpleBlock::of));
    }

    @Test void rejectsWrongCoordinateTypesAndOverflow() {
        load("{'name':'wrong','type':'position','parameters':[{'name':'d','type':'offset'}],'body':'$d'}");
        assertThrows(IllegalArgumentException.class, () -> FunctionValues.position("wrong(offset(1,2,3))"));
        assertThrows(IllegalArgumentException.class, () -> FunctionValues.offset("position(0,0,0)"));
        assertThrows(IllegalArgumentException.class, () -> FunctionValues.position("position(1.5,0,0)"));
        assertThrows(IllegalArgumentException.class, () -> FunctionValues.number("NaN"));
        assertThrows(IllegalArgumentException.class, () -> FunctionValues.position("translate(position(2147483647,0,0),offset(1,0,0))"));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("within(position(1,2,3),-1)"));
    }

    @Test void appliesArithmeticByTypeAndPrecedence() {
        load("{'name':'twice','type':'number','parameters':[{'name':'n','type':'number'}],'body':'$n * 2'},"
            + "{'name':'mirror','type':'offset','parameters':[{'name':'d','type':'offset'}],'body':'-$d'}");
        assertEquals(7.0, FunctionValues.number("12/3/2 + 1e-1 * twice(25)"));
        assertEquals(4.0, FunctionValues.number("(8 - 2 * 3) * 2"));
        assertEquals(1.0, FunctionValues.number("8-5-2"));
        assertEquals(BlockPos3i.of(-2,3,0), FunctionValues.offset("2 * mirror(offset(1,0,0)) + offset(0,4,0) - offset(0,1,0)"));
        assertEquals(9.0, FunctionValues.number("y(position(1,6,2)) + x(offset(1,0,0)*3)"));
        // number leaves read as formulas read them; position, chance and world reads stay refused
        assertEquals(6.0, FunctionValues.number("sqrt(16) + 2"));
        assertEquals(2 * Math.PI, FunctionValues.number("2 * pi"), 1e-12);
        assertEquals(BlockPos3i.of(0, 3, 0), FunctionValues.offset("offset(0, max(2, 3), 0)"));
        assertThrows(IllegalArgumentException.class, () -> FunctionValues.number("x"));
        assertThrows(IllegalArgumentException.class, () -> FunctionValues.number("rand()"));
        assertThrows(IllegalArgumentException.class, () -> FunctionValues.number("perlin(1, 2, 3)"));
        assertThrows(IllegalArgumentException.class, () -> FunctionValues.number("sqrt(2^4)"));
        assertTrue(MaskParser.parse("within(position(0,0,0),2*3)").test(BlockPos3i.of(6,0,0), "stone"));
        assertNotNull(PatternParser.parse("weight(percent(10)*2+percent(5),minecraft:stone),minecraft:sand", SimpleBlock::of));
        for (String invalid : new String[]{"2/0","1e308*2","1+","1^2","x(1)"})
            assertThrows(IllegalArgumentException.class, () -> FunctionValues.number(invalid));
        for (String invalid : new String[]{"offset(1,0,0)*0.5","offset(1,0,0)/2",
                "position(1,2,3)+offset(1,0,0)","offset(2147483647,0,0)+offset(1,0,0)"})
            assertThrows(IllegalArgumentException.class, () -> FunctionValues.offset(invalid));
    }

    @AfterEach void clear() { load(""); }

    @Test void choosesPatternsAndUsesOptionalArguments() {
        load(CHOOSE + "," + FILTER);
        assertTrue(MaskParser.parse("either(false,true)").test(BlockPos3i.of(0,0,0), "minecraft:stone"));
        assertFalse(MaskParser.parse("either(false)").test(BlockPos3i.of(0,0,0), "minecraft:stone"));
        assertEquals("minecraft:dirt", PatternParser.parse("choose_block(either(true),minecraft:dirt)", SimpleBlock::of)
            .apply(null, BlockPos3i.of(0,0,0), SimpleBlock.of("minecraft:stone")).getId());
        assertEquals("minecraft:sand", PatternParser.parse("choose_block(false,minecraft:dirt,minecraft:sand)", SimpleBlock::of)
            .apply(null, BlockPos3i.of(0,0,0), SimpleBlock.of("minecraft:stone")).getId());
    }

    @Test void rejectsAmbiguousSignaturesAndKeepsPreviousLibrary() {
        load(FILTER);
        assertThrows(IllegalArgumentException.class, () -> load(FILTER + "," + FILTER));
        assertThrows(IllegalArgumentException.class, () -> load(FILTER.replace("either","if")));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("either()"));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("either(true,true,true)"));
        assertThrows(IllegalArgumentException.class, () -> PatternParser.parse("either(true)", SimpleBlock::of));
        assertNotNull(MaskParser.parse("either(either(true))"));
    }

    @Test void rejectsRecursiveBodiesAndWrongParameterTypes() {
        load(FILTER.replace("$a|$b","either($a)") + "," + CHOOSE.replace("if($match,$yes,$no)","$match"));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("either(true)"));
        assertThrows(IllegalArgumentException.class, () -> PatternParser.parse("choose_block(true,stone)", SimpleBlock::of));
    }

    @Test void parametersAreWholeNamesOfTheTemplateLayer() {
        load("{'type':'mask','name':'pair','parameters':[{'name':'a','type':'mask'},{'name':'b','type':'mask'}],'body':'$(a)|$b'}");
        assertTrue(MaskParser.parse("pair(false,true)").test(BlockPos3i.of(0,0,0), "minecraft:stone"));
        load("{'type':'mask','name':'typo','parameters':[{'name':'match','type':'mask'}],'body':'$mach'}");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("typo(true)"), "a body is read where it is used");
        assertTrue(e.getMessage().contains("$match"), e.getMessage());
        for (String taken : new String[]{"calc", "pos1", "facing", "Match"}) {
            assertThrows(IllegalArgumentException.class, () -> load("{'type':'mask','name':'f','parameters':[{'name':'"
                + taken + "','type':'mask'}],'body':'$" + taken + "'}"), taken);
        }
    }
}
