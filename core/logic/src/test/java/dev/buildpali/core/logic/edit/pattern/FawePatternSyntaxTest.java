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
    void linearTakesTheListInTurnOrByPosition() {
        PatternContext c = ctx(new MapWorld());
        Pattern seq = parse("#linear[stone,dirt]");
        assertEquals(Arrays.asList("stone", "dirt", "stone", "dirt"),
            Arrays.asList(at(seq, c, 9, 9, 9), at(seq, c, 9, 9, 9), at(seq, c, 0, 0, 0), at(seq, c, 5, 5, 5)));
        Pattern plane = parse("#linear2d[stone,dirt,gold_block][2][1]");
        assertEquals("stone", at(plane, c, 0, 0, 0));
        assertEquals("stone", at(plane, c, 1, 7, 0), "x/2 still 0; y doesn't count");
        assertEquals("dirt", at(plane, c, 2, 0, 0));
        assertEquals("dirt", at(plane, c, 0, 0, 1));
        assertEquals("gold_block", at(plane, c, -1, 0, 0), "floor(-1/2) = -1, the last of three");
        Pattern space = parse("#l3d[stone,dirt]");
        assertEquals("stone", at(space, c, 0, 0, 0));
        assertEquals("dirt", at(space, c, 0, 1, 0));
        assertEquals("stone", at(space, c, 1, 1, 0));
    }

    @Test
    void maskPicksByWhatIsThere() {
        MapWorld w = new MapWorld().put(0, 0, 0, "stone").put(1, 0, 0, "dirt");
        PatternContext c = ctx(w);
        Pattern both = parse("#mask[stone][gold_block][diamond_block]");
        assertEquals("gold_block", at(both, c, 0, 0, 0));
        assertEquals("diamond_block", at(both, c, 1, 0, 0));
        assertNull(at(parse("#mask[stone][gold_block]"), c, 1, 0, 0), "no else: keep");
        assertEquals("gold_block", at(parse("#mask[>dirt][gold_block]"), c, 1, 1, 0), "a mask that reads a neighbour");
    }

    @Test
    void offsetNoAxisAndRelativeEvaluateElsewhere() {
        MapWorld w = new MapWorld().put(0, -1, 0, "gold_block");
        PatternContext c = ctx(w);
        assertEquals("gold_block", at(parse("#offset[#existing][0][-1][0]"), c, 0, 0, 0), "copies the block below up");
        assertEquals("air", at(parse("#offset[#existing][0][-1][0]"), c, 5, 0, 5), "air below: air");
        Pattern flat = parse("#!x[#linear2d[stone,dirt]]");
        assertEquals(at(flat, c, 0, 0, 0), at(flat, c, 5, 0, 0), "the same all along x");
        assertNotEquals(at(flat, c, 0, 0, 0), at(flat, c, 0, 0, 1), "but not along z");
        Pattern rel = parse("#relative[#linear3d[stone,dirt]]");
        assertEquals("stone", at(rel, c, 11, 10, 10), "the first block is (0,0,0) of the pattern");
        assertEquals("dirt", at(parse("#linear3d[stone,dirt]"), c, 11, 10, 10), "not measured from it, 31 is odd");
        assertEquals("dirt", at(rel, c, 12, 10, 10));
    }

    @Test
    void spreadTakesFromNearbyAndSolidSpreadOnlySolidBlocks() {
        MapWorld w = new MapWorld().put(0, 0, 0, "stone");
        PatternContext c = ctx(w);
        Pattern spread = parse("#spread[#existing][1]");
        Pattern solid = parse("#solidspread[#existing][1]");
        int stone = 0, air = 0;
        for (int i = 0; i < 400; i++) {
            String s = at(spread, c, 0, 0, 0);
            if (s == null || s.equals("stone")) stone++;   // took itself: kept
            else if (s.equals("air")) air++;
            assertEquals("stone", at(solid, c, 0, 0, 0), "only the stone itself is solid around: always it");
        }
        assertTrue(air > 300 && stone > 0, "26 of 27 cells near it are air: " + air + " air, " + stone + " stone");
        assertThrows(IllegalArgumentException.class, () -> parse("#spread[stone][1][2]"), "2 or 4 arguments");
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
        Pattern ts = parse("#typeswap[oak][spruce]");
        Block out = ts.apply(c, BlockPos3i.of(0, 0, 0), w.getBlock(BlockPos3i.of(0, 0, 0)));
        assertEquals("minecraft:spruce_stairs", out.getId());
        assertEquals("east", out.getProperties().get("facing"));
        assertEquals("top", out.getProperties().get("half"));
        assertEquals("jungle_planks", at(parse("#ts[oak,birch][jungle]"), c, 1, 0, 0), "a list swaps any of them");
        assertNull(at(ts, c, 2, 0, 0), "nothing to swap: keep");
    }

    @Test
    void bufferSetsEachBlockOncePerStroke() {
        PatternContext c = ctx(new MapWorld());
        Pattern b = parse("#buffer[#linear[stone,dirt]]");
        assertEquals("stone", at(b, c, 0, 0, 0));
        assertNull(at(b, c, 0, 0, 0), "the same block again this stroke: keep");
        assertEquals("dirt", at(b, c, 1, 0, 0));
        Pattern b2 = parse("#buffer2d[stone]");
        assertEquals("stone", at(b2, c, 0, 0, 0));
        assertNull(at(b2, c, 0, 9, 0), "same column");
    }

    @Test
    void noisePatternsPickInPatchesTheSameEveryTime() {
        PatternContext c = ctx(new MapWorld());
        for (String name : new String[]{"#simplex", "#perlin", "#rmf", "#voronoi"}) {
            Pattern p = parse(name + "[10][stone,dirt]");
            int stone = 0, changes = 0, pairs = 0;
            for (int x = 0; x < 40; x++) {
                for (int z = 0; z < 40; z++) {
                    String here = at(p, c, x, 64, z);
                    assertEquals(here, at(p, c, x, 64, z), name + " answers the same each time");
                    if ("stone".equals(here)) stone++;
                    if (x > 0) {
                        pairs++;
                        if (!here.equals(at(p, c, x - 1, 64, z))) changes++;
                    }
                }
            }
            assertTrue(stone > 40 && stone < 1560, name + " uses both: " + stone + " stone of 1600");
            assertTrue(changes < pairs * 0.3, name + " comes in patches: " + changes + " changes in " + pairs);
        }
        Pattern heavy = parse("#simplex[10][90%stone,10%dirt]");
        int stone = 0;
        for (int x = 0; x < 40; x++) for (int z = 0; z < 40; z++) if ("stone".equals(at(heavy, c, x, 64, z))) stone++;
        assertTrue(stone > 1100, "weights count: " + stone);
        assertTrue(parse("#perlin[0.05](stone,dirt)") instanceof NoisePattern, "BP's own #perlin spelling is still BP's");
    }

    @Test
    void colourPatternsPickByTheBlocksOwnColour() {
        // without the game the palette is the 49 concretes, wools and terracottas, coloured as the default pack draws them
        MapWorld w = new MapWorld().put(0, 0, 0, "white_wool").put(1, 0, 0, "white_concrete").put(2, 0, 0, "red_wool")
            .put(3, 0, 0, "glass");
        PatternContext c = ctx(w);
        assertEquals("white_concrete", at(parse("#darken"), c, 0, 0, 0), "the nearest darker one");
        assertEquals("white_wool", at(parse("#lighten"), c, 1, 0, 0), "the nearest lighter one");
        assertNull(at(parse("#lighten"), c, 0, 0, 0), "nothing is lighter than white wool: keep");
        // all grey at red wool's lightness: the nearest is cyan terracotta, which is grey to the eye
        String grey = at(parse("#desaturate[100]"), c, 2, 0, 0);
        double[] lab = Oklab.fromRgb(PlatformBlockInfo.get().colorOf(grey));
        assertTrue(Math.hypot(lab[1], lab[2]) < 3, "all grey: " + grey);
        assertEquals(Oklab.lightness(PlatformBlockInfo.get().colorOf("red_wool")), lab[0], 3, "same lightness: " + grey);
        assertTrue(at(parse("#saturate[255][0][0]"), c, 0, 0, 0).startsWith("red_"), "white times red is red");
        assertTrue(at(parse("#saturate[red]"), c, 0, 0, 0).contains("red") || at(parse("#saturate[red]"), c, 0, 0, 0).contains("brown"),
            "a colour name works too");
        String bluer = at(parse("#averagecolor[0][0][255][255]"), c, 0, 0, 0);
        int col = PlatformBlockInfo.get().colorOf(bluer);
        assertTrue((col & 0xFF) > ((col >> 16) & 0xFF), "halfway to blue is bluer than it is red: " + bluer);
        assertNull(at(parse("#darken"), c, 3, 0, 0), "a block with no known colour (see-through glass) stays");
        MapWorld floor = new MapWorld();
        MapWorld ramp = new MapWorld();
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                floor.put(x, 0, z, "white_wool");
                for (int y = 0; y <= x + 3; y++) ramp.put(x, y, z, "white_wool");   // 45 degrees along x
            }
        }
        assertNull(at(parse("#anglecolor"), ctx(floor), 0, 0, 0), "flat ground: its own colour, so it stays");
        String steep = at(parse("#anglecolor"), ctx(ramp), 0, 3, 0);
        assertNotNull(steep, "a 45-degree slope is shaded");
        assertTrue(BlockColors.luminance(PlatformBlockInfo.get().colorOf(steep))
            < BlockColors.luminance(PlatformBlockInfo.get().colorOf("white_wool")),
            "darker: " + steep);
        assertThrows(IllegalArgumentException.class, () -> parse("#averagecolor[1][2]"));
    }

    @Test
    void biomePatternLeavesTheBlockAndNotesTheBiomeForThePlatform() {
        PatternContext c = ctx(new MapWorld().put(0, 0, 0, "stone"));
        String player = "11111111-2222-3333-4444-555555555555";
        PlayerEditState.takeBiomes(player);
        assertNull(at(parse("$desert"), c, 0, 0, 0), "the block stays");
        assertNull(at(parse("#biome[minecraft:jungle]"), c, 5, 0, 0));
        java.util.Map<BlockPos3i, String> noted = PlayerEditState.takeBiomes(player);
        assertEquals("minecraft:desert", noted.get(BlockPos3i.of(0, 0, 0)));
        assertEquals("minecraft:jungle", noted.get(BlockPos3i.of(5, 0, 0)));
        assertTrue(PlayerEditState.takeBiomes(player).isEmpty(), "taken once");
        assertTrue(parse("#biome") instanceof BiomePattern, "BP's own bare #biome is still BP's");
    }

    @Test
    void hotbarIsTheBoundPlayersBlocks() {
        PatternContext c = ctx(new MapWorld());
        Pattern h = parse("#hotbar");
        HotbarPattern.bind("11111111-2222-3333-4444-555555555555", Arrays.asList("minecraft:gold_block"));
        assertEquals("gold_block", at(h, c, 0, 0, 0));
        HotbarPattern.bind("11111111-2222-3333-4444-555555555555", null);
        assertNull(at(h, c, 0, 0, 0), "an empty hotbar keeps the block");
    }

    @Test
    void aWeightedListOfOneIsThatBlock() {
        PatternContext c = ctx(new MapWorld());
        assertEquals("poppy", at(parse("100%poppy"), c, 0, 0, 0));
        assertEquals("stone", at(parse("25%stone"), c, 3, 0, 0));
    }

    /** What the GUI's scatter sends: plants only where the block beneath is one of the surface's. */
    @Test
    void scatterPlantsOnlyAboveTheSurfaceBlocks() {
        PatternContext c = ctx(new MapWorld().put(0, 0, 0, "grass_block").put(1, 0, 0, "stone").put(2, 0, 0, "dirt"));
        Pattern one = parse("#mask[>grass_block,dirt][100%poppy]");
        assertEquals("poppy", at(one, c, 0, 1, 0));
        assertNull(at(one, c, 1, 1, 0), "above stone: nothing");
        assertEquals("poppy", at(one, c, 2, 1, 0));
        Pattern two = parse("#mask[>grass_block][50%poppy,50%dandelion]");
        assertTrue(Arrays.asList("poppy", "dandelion").contains(at(two, c, 0, 1, 0)));
        assertNull(at(two, c, 1, 1, 0));
    }
}
