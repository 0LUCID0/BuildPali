package dev.buildpali.core.logic.texture;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import dev.buildpali.core.logic.edit.Oklab;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.IntBinaryOperator;

/**
 * Pins that name analogies swap whole words within a block family and are trusted only when the family's designs look alike.
 */
class NameAnalogyTest {

    @Test
    void aChangeWithinTheFamilyCarriesOver() {
        String[] c = NameAnalogy.change("red_concrete", "blue_concrete");
        assertArrayEquals(new String[]{"red", "blue"}, c);
        assertEquals("blue_terracotta", NameAnalogy.apply("red_terracotta", c));
        assertEquals("blue_wool", NameAnalogy.apply("red_wool", c));
        String[] wood = NameAnalogy.change("oak_planks", "spruce_planks");
        assertEquals("spruce_stairs", NameAnalogy.apply("oak_stairs", wood));
        assertEquals("stripped_spruce_log", NameAnalogy.apply("stripped_oak_log", wood));
        // more than one word changes: oak to dark oak
        String[] dark = NameAnalogy.change("oak_planks", "dark_oak_planks");
        assertArrayEquals(new String[]{"oak", "dark_oak"}, dark);
        assertEquals("dark_oak_slab", NameAnalogy.apply("oak_slab", dark));
        String[] stone = NameAnalogy.change("stone", "deepslate");
        assertNull(stone, "a one-word name has nothing left in common: no analogy");
        String[] bricks = NameAnalogy.change("stone_bricks", "deepslate_bricks");
        assertEquals("deepslate_brick_wall", NameAnalogy.apply("stone_brick_wall", new String[]{"stone", "deepslate"}));
        assertArrayEquals(new String[]{"stone", "deepslate"}, bricks);
    }

    @Test
    void aChangeOfFamilyHasNoAnalogy() {
        assertNull(NameAnalogy.change("red_concrete", "blue_wool"), "nothing in common");
        assertNull(NameAnalogy.change("oak_planks", "stone_bricks"));
        assertNull(NameAnalogy.change("stone", "stone"));
        assertNull(NameAnalogy.change("oak_planks", "oak_planks_slab"), "a word added, none swapped");
    }

    @Test
    void onlyWholeWordsAreSwapped() {
        String[] c = NameAnalogy.change("red_concrete", "blue_concrete");
        assertNull(NameAnalogy.apply("redstone_block", c), "redstone is another word");
        assertNull(NameAnalogy.apply("cobblestone", new String[]{"stone", "deepslate"}));
        // the swap is made; whether that block exists is the caller's to check (blue_sandstone doesn't)
        assertEquals("blue_sandstone", NameAnalogy.apply("red_sandstone", c));
        assertNull(NameAnalogy.apply("white_wool", c));
    }

    /** A face from a lightness pattern {@code l(x, y)} in colour (a, b). */
    private static FaceFeatures face(double a, double b, IntBinaryOperator l) {
        int[] px = new int[256];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
            px[y * 16 + x] = 0xFF000000 | Oklab.toRgb(l.applyAsInt(x, y), a, b);
        return TextureFeatures.compute(new int[][]{px}, 16);
    }

    @Test
    void theSameDesignRecolouredOrTurnedIsAlikeAndOthersAreNot() {
        IntBinaryOperator rings = (x, y) -> 40 + 8 * (Math.max(Math.abs(x - 8), Math.abs(y - 8)) % 3);
        IntBinaryOperator corner = (x, y) -> x + y < 12 ? 70 : 40;
        FaceFeatures red = face(15, 8, rings), blue = face(-3, -15, rings);
        assertEquals(1, NameAnalogy.design(red, blue), 0.02, "the same design in another colour");
        FaceFeatures cornerA = face(15, 8, corner), cornerTurned = face(-3, -15, (x, y) -> corner.applyAsInt(15 - y, x));
        assertEquals(1, NameAnalogy.design(cornerA, cornerTurned), 0.02, "turned: the same design");
        Random r = new Random(4);
        int[] noise = new int[256];
        for (int i = 0; i < 256; i++) noise[i] = 40 + r.nextInt(30);
        FaceFeatures other = face(-3, -15, (x, y) -> noise[y * 16 + x]);
        assertTrue(NameAnalogy.design(red, other) < 0.3, "another design: " + NameAnalogy.design(red, other));
        FaceFeatures flat = face(15, 8, (x, y) -> 50);
        assertTrue(Double.isNaN(NameAnalogy.design(flat, red)), "a flat face has no design to tell");
    }

    @Test
    void aFamilyOfOneDesignIsTrustedAndAFamilyOfManyIsNot() {
        List<FaceFeatures> oneDesign = new ArrayList<>(), manyDesigns = new ArrayList<>();
        IntBinaryOperator rings = (x, y) -> 40 + 8 * (Math.max(Math.abs(x - 8), Math.abs(y - 8)) % 3);
        Random r = new Random(9);
        for (int k = 0; k < 8; k++) {
            double h = k * Math.PI / 4;
            oneDesign.add(face(14 * Math.cos(h), 14 * Math.sin(h), rings));
            int[] n = new int[256];
            for (int i = 0; i < 256; i++) n[i] = 40 + r.nextInt(30);
            manyDesigns.add(face(14 * Math.cos(h), 14 * Math.sin(h), (x, y) -> n[y * 16 + x]));
        }
        double one = NameAnalogy.familyDesign(oneDesign.get(0), oneDesign), many = NameAnalogy.familyDesign(manyDesigns.get(0), manyDesigns);
        assertTrue(NameAnalogy.trusted(one, 0), "one design: " + one);
        assertFalse(NameAnalogy.trusted(many, 0), "a design per member: " + many);
        // a fence post's top is too open to judge, and a family of flat faces can't be judged: the name decides
        assertTrue(NameAnalogy.trusted(many, 0.75));
        assertTrue(NameAnalogy.trusted(Double.NaN, 0));
    }

    @Test
    void theAlternativesAreTheWordsThatFitTheAnchorsSlot() {
        List<String> names = Arrays.asList("white_concrete", "red_concrete", "blue_concrete", "red_concrete_powder",
            "concrete", "redstone_block", "light_blue_concrete");
        assertEquals(Arrays.asList("white", "red", "blue", "light_blue"),
            NameAnalogy.alternatives("red_concrete", new String[]{"red", "blue"}, names));
        assertEquals(Arrays.asList("oak", "dark_oak"), NameAnalogy.alternatives("oak_planks", new String[]{"oak", "spruce"},
            Arrays.asList("oak_planks", "dark_oak_planks", "oak_slab", "planks")));
    }
}
