package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import dev.buildpali.core.logic.edit.BlockColors;
import dev.buildpali.core.logic.edit.Oklab;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.PlayerEditState;

/** FastAsyncWorldEdit's extra patterns, on a small made-up world. */
class FawePatternSyntaxTest {

    private static final PatternParser.BlockResolver RESOLVER =
        name -> new SimpleBlock(name.contains(":") ? name : "minecraft:" + name);

    private static final class MapWorld implements WorldAccess {
        final Map<BlockPos3i, Block> blocks = new HashMap<>();

        MapWorld put(int x, int y, int z, String id) {
            blocks.put(BlockPos3i.of(x, y, z), new SimpleBlock("minecraft:" + id));
            return this;
        }

        @Override
        public Block getBlock(BlockPos3i pos) {
            Block b = blocks.get(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()));
            return b != null ? b : new SimpleBlock("minecraft:air");
        }

        @Override public void setBlock(BlockPos3i pos, Block block) { blocks.put(pos, block); }
        @Override public String getWorldName() { return "test"; }
        @Override public void flush() { }
    }

    private static PatternContext ctx(WorldAccess w) {
        return SessionPatternContext.of(w, "11111111-2222-3333-4444-555555555555");
    }

    /** What the pattern puts at (x, y, z), as a plain id ("stone"), or null for "keep". */
    private static String at(Pattern p, PatternContext ctx, int x, int y, int z) {
        BlockPos3i pos = BlockPos3i.of(x, y, z);
        Block current = p.readsCurrentBlock() ? ctx.getWorld().getBlock(pos) : null;
        Block out = p.apply(ctx, pos, current);
        if (out == null || out == current) return null;
        return out.getId().replace("minecraft:", "");
    }

    private static Pattern parse(String s) {
        return PatternParser.parse(s, RESOLVER);
    }

    @Test
    void cycleTakesTheListInTurnOrByPosition() {
        PatternContext c = ctx(new MapWorld());
        Pattern seq = parse("cycle(stone,dirt)");
        assertEquals(Arrays.asList("stone", "dirt", "stone", "stone", "dirt"),
            Arrays.asList(at(seq, c, 0, 0, 0), at(seq, c, 1, 0, 0), at(seq, c, 1, 1, 0), at(seq, c, 1, 1, 0),
                at(seq, c, 9, 9, 9)), "in turn by x + y + z: the same cell twice gives the same block");
        Pattern plane = parse("cycle2d(stone,dirt,gold_block,x=2,z=1)");
        assertEquals("stone", at(plane, c, 0, 0, 0));
        assertEquals("stone", at(plane, c, 1, 7, 0), "x/2 still 0; y doesn't count");
        assertEquals("dirt", at(plane, c, 2, 0, 0));
        assertEquals("dirt", at(plane, c, 0, 0, 1));
        assertEquals("gold_block", at(plane, c, -1, 0, 0), "floor(-1/2) = -1, the last of three");
        Pattern space = parse("cycle3d(stone,dirt)");
        assertEquals("stone", at(space, c, 0, 0, 0));
        assertEquals("dirt", at(space, c, 0, 1, 0));
        assertEquals("stone", at(space, c, 1, 1, 0));
    }

    @Test
    void theWorldEditSpellingsOfCycleGiveTheSameBlocks() {
        PatternContext c = ctx(new MapWorld());
        String[][] same = {
            {"#linear[stone,dirt,gold_block]", "cycle(stone,dirt,gold_block)"},
            {"#l[stone,dirt]", "cycle(stone,dirt)"},
            {"#linear2d[stone,dirt][2][3]", "cycle2d(stone,dirt,x=2,z=3)"},
            {"#l2d[stone,dirt,gold_block][3][1]", "cycle2d(stone,dirt,gold_block,x=3,z=1)"},
            {"#linear3d[stone,dirt][2][1][3]", "cycle3d(stone,dirt,x=2,y=1,z=3)"},
            {"#l3d[stone,dirt]", "cycle3d(stone,dirt)"}};
        for (String[] pair : same) {
            Pattern theirs = parse(WorldEditPatterns.convert(pair[0])), ours = parse(pair[1]);
            for (int x = -4; x < 4; x++) for (int y = -4; y < 4; y++) for (int z = -4; z < 4; z++)
                assertEquals(at(ours, c, x, y, z), at(theirs, c, x, y, z), pair[0] + " at " + x + "," + y + "," + z);
        }
    }

    @Test
    void maskPicksByWhatIsThere() {
        MapWorld w = new MapWorld().put(0, 0, 0, "stone").put(1, 0, 0, "dirt");
        PatternContext c = ctx(w);
        Pattern both = parse("if(stone,gold_block,diamond_block)");
        assertEquals("gold_block", at(both, c, 0, 0, 0));
        assertEquals("diamond_block", at(both, c, 1, 0, 0));
        assertNull(at(parse("if(stone,gold_block)"), c, 1, 0, 0), "no else: keep");
        assertEquals("gold_block", at(parse("if(above(dirt),gold_block)"), c, 1, 1, 0), "a mask that reads a neighbour");
    }

    @Test
    void offsetNoAxisAndRelativeEvaluateElsewhere() {
        MapWorld w = new MapWorld().put(0, -1, 0, "gold_block");
        PatternContext c = ctx(w);
        assertEquals("gold_block", at(parse("offset(0,-1,0,same())"), c, 0, 0, 0), "copies the block below up");
        assertEquals("air", at(parse("offset(0,-1,0,same())"), c, 5, 0, 5), "air below: air");
        Pattern flat = parse("ignore(x,cycle2d(stone,dirt))");
        assertEquals(at(flat, c, 0, 0, 0), at(flat, c, 5, 0, 0), "the same all along x");
        assertNotEquals(at(flat, c, 0, 0, 0), at(flat, c, 0, 0, 1), "but not along z");
        Pattern rel = parse("relative(cycle3d(stone,dirt))");
        assertEquals("stone", at(rel, c, 11, 10, 10), "the first block is (0,0,0) of the pattern");
        assertEquals("dirt", at(parse("cycle3d(stone,dirt)"), c, 11, 10, 10), "not measured from it, 31 is odd");
        assertEquals("dirt", at(rel, c, 12, 10, 10));
    }

    @Test
    void spreadTakesFromNearbyAndSolidSpreadOnlySolidBlocks() {
        MapWorld w = new MapWorld().put(0, 0, 0, "stone");
        Pattern spread = parse("spread(1,1,1,same())");
        Pattern solid = parse("solidspread(1,1,1,same())");
        int stone = 0, air = 0;
        for (int i = 0; i < 400; i++) {
            // one cell gives one answer per seed: the spread is sampled across seeds
            PatternContext c = SessionPatternContext.of(w, "11111111-2222-3333-4444-555555555555", i);
            String s = at(spread, c, 0, 0, 0);
            if (s == null || s.equals("stone")) stone++;   // took itself: kept
            else if (s.equals("air")) air++;
            assertEquals("stone", at(solid, c, 0, 0, 0), "only the stone itself is solid around: always it");
        }
        assertTrue(air > 300 && stone > 0, "26 of 27 cells near it are air: " + air + " air, " + stone + " stone");
        assertThrows(IllegalArgumentException.class, () -> parse("spread(1,2,stone)"), "2 or 4 arguments");
    }

    @Test
    void typeswapKeepsTheState() {
        Map<String, String> props = new HashMap<>();
        props.put("facing", "east");
        props.put("half", "top");
        MapWorld w = new MapWorld();
        w.blocks.put(BlockPos3i.of(0, 0, 0), new SimpleBlock("minecraft:oak_stairs", props));
        w.put(1, 0, 0, "birch_planks").put(2, 0, 0, "stone");
        PatternContext c = ctx(w);
        Pattern ts = parse("typeswap(oak,spruce)");
        Block out = ts.apply(c, BlockPos3i.of(0, 0, 0), w.getBlock(BlockPos3i.of(0, 0, 0)));
        assertEquals("minecraft:spruce_stairs", out.getId());
        assertEquals("east", out.getProperties().get("facing"));
        assertEquals("top", out.getProperties().get("half"));
        assertEquals("jungle_planks", at(parse("typeswap((oak,birch),jungle)"), c, 1, 0, 0), "grouped list swaps any of them");
        assertNull(at(ts, c, 2, 0, 0), "nothing to swap: keep");
    }

    @Test
    void bufferSetsEachBlockOncePerStroke() {
        PatternContext c = ctx(new MapWorld());
        Pattern b = parse("once(cycle(stone,dirt))");
        assertEquals("stone", at(b, c, 0, 0, 0));
        assertNull(at(b, c, 0, 0, 0), "the same block again this stroke: keep");
        assertEquals("dirt", at(b, c, 1, 0, 0));
        Pattern b2 = parse("once2d(stone)");
        assertEquals("stone", at(b2, c, 0, 0, 0));
        assertNull(at(b2, c, 0, 9, 0), "same column");
    }

    @Test
    void noisePatternsPickInPatchesTheSameEveryTime() {
        PatternContext c = ctx(new MapWorld());
        for (String kind : new String[]{"simplex", "perlin", "ridged", "voronoi"}) {
            Pattern p = parse("noise(" + kind + ",stone,dirt,size=10)");
            assertEquals("noise(" + kind + ",minecraft:stone,minecraft:dirt,size=10)", p.toString());
            int stone = 0, changes = 0, pairs = 0;
            for (int x = 0; x < 40; x++) {
                for (int z = 0; z < 40; z++) {
                    String here = at(p, c, x, 64, z);
                    assertEquals(here, at(p, c, x, 64, z), kind + " answers the same each time");
                    if ("stone".equals(here)) stone++;
                    if (x > 0) {
                        pairs++;
                        if (!here.equals(at(p, c, x - 1, 64, z))) changes++;
                    }
                }
            }
            assertTrue(stone > 40 && stone < 1560, kind + " uses both: " + stone + " stone of 1600");
            assertTrue(changes < pairs * 0.3, kind + " comes in patches: " + changes + " changes in " + pairs);
        }
        Pattern heavy = parse("noise(simplex,weight(90,stone),weight(10,dirt),size=10)");
        int stone = 0;
        for (int x = 0; x < 40; x++) for (int z = 0; z < 40; z++) if ("stone".equals(at(heavy, c, x, 64, z))) stone++;
        assertTrue(stone > 1100, "weights count: " + stone);
    }

    @Test
    void colourPatternsPickByTheBlocksOwnColour() {
        // without the game the palette is the 49 concretes, wools and terracottas, coloured as the default pack draws them
        MapWorld w = new MapWorld().put(0, 0, 0, "white_wool").put(1, 0, 0, "white_concrete").put(2, 0, 0, "red_wool")
            .put(3, 0, 0, "glass");
        PatternContext c = ctx(w);
        assertEquals("white_concrete", at(parse("darken()"), c, 0, 0, 0), "the nearest darker one");
        assertEquals("white_wool", at(parse("lighten()"), c, 1, 0, 0), "the nearest lighter one");
        assertNull(at(parse("lighten()"), c, 0, 0, 0), "nothing is lighter than white wool: keep");
        // all grey at red wool's lightness: the nearest is cyan terracotta, which is grey to the eye
        String grey = at(parse("desaturate(percent(100))"), c, 2, 0, 0);
        double[] lab = Oklab.fromRgb(PlatformBlockInfo.get().colorOf(grey));
        assertTrue(Math.hypot(lab[1], lab[2]) < 3, "all grey: " + grey);
        assertEquals(Oklab.lightness(PlatformBlockInfo.get().colorOf("red_wool")), lab[0], 3, "same lightness: " + grey);
        assertTrue(at(parse("saturate(255,0,0)"), c, 0, 0, 0).startsWith("red_"), "white times red is red");
        assertTrue(at(parse("saturate(red)"), c, 0, 0, 0).contains("red") || at(parse("saturate(red)"), c, 0, 0, 0).contains("brown"),
            "a colour name works too");
        String bluer = at(parse("averagecolor(0,0,255)"), c, 0, 0, 0);
        int col = PlatformBlockInfo.get().colorOf(bluer);
        assertTrue((col & 0xFF) > ((col >> 16) & 0xFF), "halfway to blue is bluer than it is red: " + bluer);
        assertNull(at(parse("darken()"), c, 3, 0, 0), "a block with no known colour (see-through glass) stays");
        MapWorld floor = new MapWorld();
        MapWorld ramp = new MapWorld();
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                floor.put(x, 0, z, "white_wool");
                for (int y = 0; y <= x + 3; y++) ramp.put(x, y, z, "white_wool");   // 45 degrees along x
            }
        }
        assertNull(at(parse("anglecolor()"), ctx(floor), 0, 0, 0), "flat ground: its own colour, so it stays");
        String steep = at(parse("anglecolor()"), ctx(ramp), 0, 3, 0);
        assertNotNull(steep, "a 45-degree slope is shaded");
        assertTrue(BlockColors.luminance(PlatformBlockInfo.get().colorOf(steep))
            < BlockColors.luminance(PlatformBlockInfo.get().colorOf("white_wool")),
            "darker: " + steep);
        assertThrows(IllegalArgumentException.class, () -> parse("averagecolor(1,2)"));

        MapWorld cliff = new MapWorld();   // one drop of four blocks between x 0 and x 1
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) for (int y = 0; y <= (x > 0 ? 4 : 0); y++) cliff.put(x, y, z, "white_wool");
        assertNull(at(parse("anglecolor()"), ctx(cliff), 3, 4, 0), "its neighbours are level");
        assertNotNull(at(parse("anglecolor(3)"), ctx(cliff), 3, 4, 0), "three blocks away the ground drops");
        assertThrows(IllegalArgumentException.class, () -> parse("anglecolor(0)"));
    }

    @Test
    void biomePatternLeavesTheBlockAndNotesTheBiomeForThePlatform() {
        PatternContext c = ctx(new MapWorld().put(0, 0, 0, "stone"));
        String player = "11111111-2222-3333-4444-555555555555";
        PlayerEditState.takeBiomes(player);
        assertNull(at(parse("biome(desert)"), c, 0, 0, 0), "the block stays");
        assertNull(at(parse("biome(minecraft:jungle)"), c, 5, 0, 0));
        Map<BlockPos3i, String> noted = PlayerEditState.takeBiomes(player);
        assertEquals("minecraft:desert", noted.get(BlockPos3i.of(0, 0, 0)));
        assertEquals("minecraft:jungle", noted.get(BlockPos3i.of(5, 0, 0)));
        assertTrue(PlayerEditState.takeBiomes(player).isEmpty(), "taken once");
        assertTrue(parse("biomesurface()") instanceof BiomePattern, "native biomesurface()");
    }

    @Test
    void hotbarIsTheBoundPlayersBlocks() {
        PatternContext c = ctx(new MapWorld());
        Pattern h = parse("hotbar()");
        HotbarPattern.bind("11111111-2222-3333-4444-555555555555", Arrays.asList("minecraft:gold_block"));
        assertEquals("gold_block", at(h, c, 0, 0, 0));
        HotbarPattern.bind("11111111-2222-3333-4444-555555555555", null);
        assertNull(at(h, c, 0, 0, 0), "an empty hotbar keeps the block");
    }

    @Test
    void weightAndNestedListsWorkNatively() {
        PatternContext c = ctx(new MapWorld());
        assertEquals("poppy", at(parse("weight(1,poppy)"), c, 0, 0, 0));
        assertEquals("stone", at(parse("weight(percent(25),stone)"), c, 3, 0, 0));
        Pattern nested = parse("weight(3,(stone,dirt)),granite");
        assertTrue(nested instanceof WeightedPattern);
        assertEquals("weight(3,(minecraft:stone,minecraft:dirt)),minecraft:granite", nested.toString());
    }

    /** What the GUI's scatter sends: plants only where the block beneath is one of the surface's. */
    @Test
    void scatterPlantsOnlyAboveTheSurfaceBlocks() {
        PatternContext c = ctx(new MapWorld().put(0, 0, 0, "grass_block").put(1, 0, 0, "stone").put(2, 0, 0, "dirt"));
        Pattern one = parse("if(above(grass_block|dirt),weight(100,poppy))");
        assertEquals("poppy", at(one, c, 0, 1, 0));
        assertNull(at(one, c, 1, 1, 0), "above stone: nothing");
        assertEquals("poppy", at(one, c, 2, 1, 0));
        Pattern two = parse("if(above(grass_block),weight(50,poppy),weight(50,dandelion))");
        assertTrue(Arrays.asList("poppy", "dandelion").contains(at(two, c, 0, 1, 0)));
        assertEquals("dandelion", at(two, c, 1, 1, 0));
        assertTrue(parse("scatter(0.3,stone)") instanceof ScatterPattern);
        assertTrue(parse("surfacelayer(2,grass_block)") instanceof SurfaceLayerPattern);
    }

    @Test
    void reservedBareFunctionsAndWorldEditConversions() {
        assertEquals("msg.parse.pattern.left_out",
            assertThrows(dev.buildpali.api.msg.InputException.class, () -> parse("fullcopy()")).getKey());

        dev.buildpali.api.msg.InputException bare = assertThrows(dev.buildpali.api.msg.InputException.class, () -> parse("hand"));
        assertEquals("msg.parse.pattern.function_needs_brackets", bare.getKey());
        assertTrue(Arrays.asList(bare.getArgs()).contains("hand()"));

        assertEquals("cycle(stone,dirt)", WorldEditPatterns.convert("#linear[stone,dirt]"));
        assertEquals("cycle2d(stone,dirt,x=2,z=1)", WorldEditPatterns.convert("#linear2d[stone,dirt][2][1]"));
        assertEquals("cycle3d(stone,dirt)", WorldEditPatterns.convert("#l3d[stone,dirt]"));
        assertEquals("if(above(grass_block|dirt),poppy)", WorldEditPatterns.convert("#mask[>grass_block,dirt][poppy]"));
        assertEquals("if(stone,(gold_block,diamond_block))", WorldEditPatterns.convert("#mask[stone][gold_block,diamond_block]"));
        assertEquals("offset(0,-1,0,same())", WorldEditPatterns.convert("#offset[#existing][0][-1][0]"));
        assertEquals("ignore(x,cycle2d(stone,dirt))", WorldEditPatterns.convert("#!x[#linear2d[stone,dirt]]"));
        assertEquals("relative(cycle3d(stone,dirt))", WorldEditPatterns.convert("#relative[#linear3d[stone,dirt]]"));
        assertEquals("spread(1,1,1,same())", WorldEditPatterns.convert("#spread[#existing][1]"));
        assertEquals("solidspread(1,1,1,same())", WorldEditPatterns.convert("#solidspread[#existing][1]"));
        assertEquals("typeswap(oak,spruce)", WorldEditPatterns.convert("#typeswap[oak][spruce]"));
        assertEquals("once(cycle(stone,dirt))", WorldEditPatterns.convert("#buffer[#linear[stone,dirt]]"));
        assertEquals("once2d(stone)", WorldEditPatterns.convert("#buffer2d[stone]"));
        assertEquals("noise(simplex,weight(90,stone),weight(10,dirt),size=10)", WorldEditPatterns.convert("#simplex[10][90%stone,10%dirt]"));
        assertEquals("noise(ridged,stone,dirt,size=10)", WorldEditPatterns.convert("#rmf[10][stone,dirt]"));
        assertEquals("noise(perlin,stone,dirt,size=20)", WorldEditPatterns.convert("#perlin[0.05](stone,dirt)"));
        assertEquals("scatter(0.3,(stone,dirt))", WorldEditPatterns.convert("#scatter[0.3](stone,dirt)"));
        assertEquals("surfacelayer(2,grass_block)", WorldEditPatterns.convert("%2%grass_block"));
        assertEquals("biome(desert)", WorldEditPatterns.convert("$desert"));
        assertEquals("biomesurface()", WorldEditPatterns.convert("#biome"));
        assertEquals("color(ff0000)", WorldEditPatterns.convert("#color:ff0000"));
        assertEquals("desaturate(0.5)", WorldEditPatterns.convert("#desaturate[50]"));
    }
}
