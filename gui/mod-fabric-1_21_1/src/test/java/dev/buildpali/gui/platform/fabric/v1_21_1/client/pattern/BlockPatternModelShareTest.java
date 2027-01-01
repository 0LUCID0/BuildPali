package dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pattern bar's arithmetic: shares as percent or whole numbers, added, typed, locked, written out. */
class BlockPatternModelShareTest {

    @AfterEach
    void percentAgain() {
        BlockPatternModel.integerMode = false;
    }

    private static BlockPatternModel of(String pattern) {
        BlockPatternModel m = new BlockPatternModel();
        m.loadFromPatternString(pattern);
        return m;
    }

    private static double w(BlockPatternModel m, int i) {
        return m.getEntries().get(i).getWeight();
    }

    @Test
    void sixtyTwentyTwentyIsThreeOneOne() {
        BlockPatternModel m = of("weight(60,stone),weight(20,dirt),weight(20,gravel)");
        m.toIntegerMode();
        assertEquals(3, w(m, 0));
        assertEquals(1, w(m, 1));
        assertEquals(1, w(m, 2));
        assertFalse(m.approx);
        assertEquals("weight(3,stone),dirt,gravel", m.toPatternString());
    }

    @Test
    void thirdsAreOneOneOne() {
        BlockPatternModel m = of("weight(33.3,stone),weight(33.3,dirt),weight(33.4,gravel)");
        m.toIntegerMode();
        assertEquals(1, w(m, 0));
        assertEquals(1, w(m, 1));
        assertEquals(1, w(m, 2));
    }

    @Test
    void aShareNoSmallRatioMeetsIsMarkedApproximate() {
        // 0.7% of one block: within half a percent only past 100 units
        BlockPatternModel m = of("weight(99.3,stone),weight(0.7,gold_block)");
        m.toIntegerMode();
        assertTrue(m.approx);
        assertTrue(w(m, 1) >= 1);
    }

    @Test
    void wholeNumbersBackToPercent() {
        BlockPatternModel.integerMode = true;
        BlockPatternModel m = of("weight(3,stone),dirt,gravel");
        assertEquals(5, m.getTotalWeight(), 1e-9);   // whole numbers keep their own total
        m.toPercentMode();
        assertEquals(60, w(m, 0), 0.05);
        assertEquals(20, w(m, 1), 0.05);
        assertEquals(20, w(m, 2), 0.05);
    }

    @Test
    void anAddedBlockTakesAnEqualPartAndTheBarStaysWhole() {
        BlockPatternModel m = of("stone");
        m.addShare("dirt");
        assertEquals(50, w(m, 0), 0.05);
        assertEquals(50, w(m, 1), 0.05);
        m.addShare("gravel");
        assertEquals(100, m.getTotalWeight(), 0.05);
        assertEquals(33.3, w(m, 2), 0.1);
        m.addShare("sand");
        assertEquals(100, m.getTotalWeight(), 0.001);
        assertEquals(25.0, w(m, 0), 0.001);
        assertEquals(25.0, w(m, 1), 0.001);
        assertEquals(25.0, w(m, 2), 0.001);
        assertEquals(25.0, w(m, 3), 0.001);
        m.addShare("glass");
        assertEquals(100, m.getTotalWeight(), 0.001);
        for (int i = 0; i < 5; i++) {
            assertEquals(20.0, w(m, i), 0.001);
        }
    }

    @Test
    void aTypedShareTakesFromTheUnlockedOnly() {
        BlockPatternModel m = of("weight(50,stone),weight(25,dirt),weight(25,gravel)");
        m.getEntries().get(1).setLocked(true);
        m.setShare(0, 70);
        assertEquals(70, w(m, 0), 0.05);
        assertEquals(25, w(m, 1), 0.05);   // locked
        assertEquals(5, w(m, 2), 0.05);
        assertEquals(100, m.getTotalWeight(), 0.05);
    }

    @Test
    void wholeNumbersAddOneUnit() {
        BlockPatternModel.integerMode = true;
        BlockPatternModel m = of("weight(3,stone),dirt");
        m.addShare("gravel");
        assertEquals(1, w(m, 2));
        assertEquals("weight(3,stone),dirt,gravel", m.toPatternString());
    }

    @Test
    void decimalsAreWrittenOut() {
        BlockPatternModel m = of("weight(33.3,stone),weight(66.7,dirt)");
        assertEquals("weight(33.3,stone),weight(66.7,dirt)", m.toPatternString());
    }

    @Test
    void multiTypePatternsRoundTripCleanly() {
        BlockPatternModel grad = of("gradient(-y,deepslate,tuff,stone,andesite,dither=blue,curve=smooth)");
        assertEquals(BlockPatternModel.PatternType.GRADIENT, grad.getPatternType());
        assertEquals("-y", grad.getGradientAxis());
        assertTrue(grad.isGradientDither());
        assertTrue(grad.isGradientSmooth());
        assertEquals(4, grad.getEntries().size());
        assertEquals("gradient(-y,deepslate,tuff,stone,andesite,dither=blue,curve=smooth)", grad.toPatternString());
        for (String kept : new String[]{"gradient(y,stone,dirt,dither=bayer,blend=0.5)", "noise(simplex,weight(70,stone),weight(30,dirt),size=10,seed=4)"}) {
            assertEquals(kept, of(kept).toPatternString(), "what the panel does not show stays");
        }
        assertFalse(of("gradient(y,stone,dirt,dither=none,blend=0.5)").isGradientDither());

        BlockPatternModel perlin = of("noise(perlin,weight(60,stone_bricks),weight(40,mossy_stone_bricks),size=12)");
        assertEquals(BlockPatternModel.PatternType.PERLIN, perlin.getPatternType());
        assertEquals(12.0, perlin.getNoiseScale(), 1e-4);
        assertEquals("", perlin.getNoiseSeed());
        assertEquals("noise(perlin,weight(60,stone_bricks),weight(40,mossy_stone_bricks),size=12)", perlin.toPatternString());
        perlin.setNoiseSeed("42");
        assertEquals("42", perlin.getNoiseSeed());
        assertEquals("noise(perlin,weight(60,stone_bricks),weight(40,mossy_stone_bricks),size=12,seed=42)", perlin.toPatternString());
        assertEquals("42", of(perlin.toPatternString()).getNoiseSeed());
        perlin.setNoiseSeed("");
        assertEquals("", perlin.getNoiseSeed());
        assertEquals("noise(perlin,weight(60,stone_bricks),weight(40,mossy_stone_bricks),size=12)", perlin.toPatternString());

        BlockPatternModel simplex = of("noise(simplex,weight(70,dirt),weight(30,coarse_dirt),size=8)");
        assertEquals(BlockPatternModel.PatternType.SIMPLEX, simplex.getPatternType());
        assertEquals("noise(simplex,weight(70,dirt),weight(30,coarse_dirt),size=8)", simplex.toPatternString());

        BlockPatternModel voronoi = of("noise(voronoi,weight(50,oak_planks),weight(50,spruce_planks),size=20)");
        assertEquals(BlockPatternModel.PatternType.VORONOI, voronoi.getPatternType());
        assertEquals("noise(voronoi,weight(50,oak_planks),weight(50,spruce_planks),size=20)", voronoi.toPatternString());

        BlockPatternModel lin1 = of("linear(stone,bricks,deepslate)");
        assertEquals(BlockPatternModel.PatternType.LINEAR, lin1.getPatternType());
        assertEquals(1, lin1.getLinearDims());
        assertEquals("linear(stone,bricks,deepslate)", lin1.toPatternString());

        BlockPatternModel lin2 = of("linear2d(stone,bricks,x=3,z=3)");
        assertEquals(BlockPatternModel.PatternType.LINEAR, lin2.getPatternType());
        assertEquals(2, lin2.getLinearDims());
        assertEquals(3, lin2.getLinearScale());
        assertEquals("linear2d(stone,bricks,x=3,z=3)", lin2.toPatternString());

        BlockPatternModel lin3 = of("linear3d(stone,bricks,x=2,y=2,z=2)");
        assertEquals(BlockPatternModel.PatternType.LINEAR, lin3.getPatternType());
        assertEquals(3, lin3.getLinearDims());
        assertEquals(2, lin3.getLinearScale());
        assertEquals("linear3d(stone,bricks,x=2,y=2,z=2)", lin3.toPatternString());

        BlockPatternModel scatter = of("scatter(0.25,(weight(50,poppy),weight(50,dandelion)))");
        assertEquals(BlockPatternModel.PatternType.SCATTER, scatter.getPatternType());
        assertEquals(0.25, scatter.getScatterDensity(), 1e-4);
        assertEquals("scatter(0.25,(weight(50,poppy),weight(50,dandelion)))", scatter.toPatternString());

        BlockPatternModel surface = of("surfacelayer(3,(weight(75,grass_block),weight(25,moss_block)))");
        assertEquals(BlockPatternModel.PatternType.SURFACE, surface.getPatternType());
        assertEquals(3, surface.getSurfaceDepth());
        assertEquals("surfacelayer(3,(weight(75,grass_block),weight(25,moss_block)))", surface.toPatternString());
    }

    @Test
    void oldWorldEditTextIsNotRewrittenOnLoad() {
        // one version before release: stored text is kept as written and the command refuses it with the converted form
        BlockPatternModel special = of("stone");
        special.setSpecialPattern("#hand");
        assertEquals("#hand", special.getRawSpecialPattern());
        assertNotEquals("hand()", of("#hand").toPatternString());
        assertNotEquals("weight(60,stone),weight(40,dirt)", of("60%stone,40%dirt").toPatternString());
    }

    @Test
    void blockStatesWithCommasAndEntryMutationsWork() {
        BlockPatternModel m = of("oak_stairs[facing=east,half=top],stone");
        assertEquals(2, m.getEntries().size());
        assertEquals("oak_stairs[facing=east,half=top]", m.getEntries().get(0).getBlockId());
        assertEquals("weight(50,oak_stairs[facing=east,half=top]),weight(50,stone)", m.toPatternString());

        m.moveEntry(0, 1);
        assertEquals("stone", m.getEntries().get(0).getBlockId());

        m.replaceEntry(0, "andesite");
        assertEquals("weight(50,andesite),weight(50,oak_stairs[facing=east,half=top])", m.toPatternString());

        m.setSpecialPattern("hand()");
        assertEquals("hand()", m.toPatternString());
        m.addShare("granite");
        assertEquals("granite", m.toPatternString());

        m.setSpecialPattern("existing()");
        m.mixIn("granite");
        assertEquals("weight(50,existing()),weight(50,granite)", m.toPatternString());

        m.setSingleBlock("cobblestone");
        assertEquals("cobblestone", m.toPatternString());
    }

    /** The window shows any command's pattern: what it cannot edit must still leave it as it came. */
    @Test
    void whatTheWindowLoadsItWritesBackWhole() {
        for (String text : new String[]{
            "noise(ridged,weight(50,stone),weight(50,dirt),size=12)",
            "gradient(y,stone,dirt,from=0,to=64,cut=true)",
            "gradient(-x,stone,dirt,curve=in)",
            "gradient(line(0,0,0,10,20,30),stone,dirt)",
            "noise(cellular3,stone,dirt,size=8)",
        }) {
            assertEquals(text, of(text).toPatternString(), text);
        }
        assertEquals("noise(perlin,weight(50,stone),weight(50,dirt),size=16)", of("noise(perlin,stone,dirt)").toPatternString());
        BlockPatternModel ridged = of("noise(ridged,stone,dirt,size=12)");
        assertEquals(BlockPatternModel.PatternType.RIDGED, ridged.getPatternType());
        assertEquals("weight(60,(stone,dirt)),weight(40,gravel)", of("weight(60,(stone,dirt)),weight(40,gravel)").toPatternString());
    }
}
