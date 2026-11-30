package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The mask builder's recipe: conditions to mask text and back. */
class MaskRecipeTest {

    private static MaskRecipe.Cond cond(MaskRecipe.Kind k) {
        return new MaskRecipe.Cond(k);
    }

    @Test
    void eachConditionWritesTheParsersSyntax() {
        MaskRecipe.Cond c = cond(MaskRecipe.Kind.BLOCK);
        c.what = "stone dirt";
        assertEquals("stone,dirt", c.text(), "spaces in a block list become commas");
        c = cond(MaskRecipe.Kind.ON_TOP_OF);
        c.what = "grass_block";
        assertEquals(">grass_block", c.text());
        c = cond(MaskRecipe.Kind.UNDER);
        assertEquals("<stone", c.text());
        assertEquals("~[#solid][1][6]", cond(MaskRecipe.Kind.TOUCHING).text());
        assertEquals("#beside[#solid][1][4]", cond(MaskRecipe.Kind.BESIDE).text());
        c = cond(MaskRecipe.Kind.HEIGHT);
        c.a = 100;
        c.b = 60;
        assertEquals("y=60..100", c.text(), "the range in order");
        assertEquals("#angle[0d][45d]", cond(MaskRecipe.Kind.ANGLE).text());
        assertEquals("#surface", cond(MaskRecipe.Kind.SURFACE).text());
        assertEquals("#region", cond(MaskRecipe.Kind.IN_SELECTION).text());
        assertEquals("#brightness[15][15][sky]", cond(MaskRecipe.Kind.SEES_SKY).text());
        assertEquals("$plains", cond(MaskRecipe.Kind.BIOME).text());
        c = cond(MaskRecipe.Kind.RANDOM);
        c.a = 250;
        assertEquals("%100", c.text(), "a percent stays within 1..100");
        c = cond(MaskRecipe.Kind.SURFACE);
        c.not = true;
        assertEquals("!#surface", c.text());
    }

    @Test
    void groupsJoinWithOrAndConditionsWithAnd() {
        MaskRecipe r = new MaskRecipe();
        List<MaskRecipe.Cond> g1 = new ArrayList<MaskRecipe.Cond>();
        g1.add(cond(MaskRecipe.Kind.SURFACE));
        MaskRecipe.Cond h = cond(MaskRecipe.Kind.HEIGHT);
        g1.add(h);
        List<MaskRecipe.Cond> g2 = new ArrayList<MaskRecipe.Cond>();
        g2.add(cond(MaskRecipe.Kind.BIOME));
        r.groups.add(g1);
        r.groups.add(g2);
        r.groups.add(new ArrayList<MaskRecipe.Cond>());   // an empty group adds nothing
        assertEquals("#surface & y=0..64 | $plains", r.text());
        assertEquals("", new MaskRecipe().text());
    }

    @Test
    void readsItsOwnTextBack() {
        String text = "#surface & !y=0..64 & ~[#solid][2][6] | >grass_block & $forest | %30 & #angle[10d][40d]";
        MaskRecipe r = MaskRecipe.parse(text);
        assertEquals(3, r.groups.size());
        assertEquals(MaskRecipe.Kind.HEIGHT, r.groups.get(0).get(1).kind);
        assertTrue(r.groups.get(0).get(1).not);
        assertEquals(2, r.groups.get(0).get(2).a);
        assertEquals(MaskRecipe.Kind.ON_TOP_OF, r.groups.get(1).get(0).kind);
        assertEquals(text, r.text(), "written back the same");
    }

    @Test
    void readsWorldEditSpacesAsAnd() {
        MaskRecipe r = MaskRecipe.parse("#solid >stone");
        assertEquals(1, r.groups.size());
        assertEquals(2, r.groups.get(0).size());
        assertEquals("#solid & >stone", r.text());
    }

    @Test
    void unknownStaysAsText() {
        MaskRecipe r = MaskRecipe.parse("#simplex[5][0][50] | =y>64 && x<0");
        assertEquals(MaskRecipe.Kind.TEXT, r.groups.get(0).get(0).kind);
        assertEquals("#simplex[5][0][50]", r.groups.get(0).get(0).text());
        MaskRecipe e = MaskRecipe.parse("=y>64 && x<0");
        assertEquals(1, e.groups.size(), "a whole expression is one condition");
        assertEquals("=y>64 && x<0", e.text());
    }

    @Test
    void bracketsAreNotSplit() {
        List<String> parts = MaskRecipe.splitTop("~[stone|dirt][1][2] | #surface", '|');
        assertEquals(2, parts.size());
        assertFalse(parts.get(0).isEmpty());
    }
}
