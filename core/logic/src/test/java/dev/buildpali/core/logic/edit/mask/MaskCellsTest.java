package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.PlayerEditState;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every mask function against one small ground: which cells it takes, drawn by hand from what the help says about it
 * (help.syntax.mask.*), never copied from the code's answer.
 * Parts: the ground and what the game knows about its blocks · the cases, one or more a function · what a mask cannot know · masks that read a
 * slope, a noise or a seed · the guard that no registered function is left out.
 */
class MaskCellsTest {
    /** A cut through the ground, top row first; the same cut at every z, and the edge columns go on sideways. */
    static final String[] GROUND = {
        "...........s",   // the highest layer of the world: stone with the void above it
        ".LLL........",
        ".LlL........",
        "..l..C..Hf..",   // a trunk, a chest, a waterlogged slab, short grass
        "ggggggwwgggg",
        "ddddSSSwSddd",   // a pond with sand round it
        "sss,,ssSSoss",   // a cave (cave air) and a coal ore
        "sssT,sssssss",   // stairs on the cave's floor
        "bbbbbbbbbbbb",   // the lowest layer: bedrock with the void below it
    };
    static final int HEIGHT = GROUND.length;
    static final int WIDTH = GROUND[0].length();
    /** Where the edit starts. */
    static final BlockPos3i START = BlockPos3i.of(5, 4, 0);
    private static final String PLAYER = "mask-cells";

    private static final Map<Character, String> IDS = new HashMap<>();
    private static final Map<Character, Map<String, String>> STATES = new HashMap<>();
    private static final Map<String, List<String>> TAGS = new HashMap<>();
    static {
        String[] ids = {".air", ",cave_air", "sstone", "ddirt", "ggrass_block", "Ssand", "wwater", "bbedrock", "ocoal_ore",
                        "loak_log", "Loak_leaves", "Cchest", "Hoak_slab", "Toak_stairs", "fshort_grass"};
        for (String id : ids) IDS.put(id.charAt(0), "minecraft:" + id.substring(1));
        STATES.put('l', state("axis", "y"));
        STATES.put('L', state("waterlogged", "false"));
        STATES.put('C', state("facing", "north", "waterlogged", "false"));
        STATES.put('H', state("type", "bottom", "waterlogged", "true"));
        STATES.put('T', state("facing", "east", "waterlogged", "false"));
        TAGS.put("minecraft:logs", Arrays.asList("minecraft:oak_log"));
        TAGS.put("minecraft:leaves", Arrays.asList("minecraft:oak_leaves"));
        TAGS.put("minecraft:dirt", Arrays.asList("minecraft:dirt", "minecraft:grass_block"));
        TAGS.put("minecraft:sand", Arrays.asList("minecraft:sand"));
        TAGS.put("minecraft:base_stone_overworld", Arrays.asList("minecraft:stone"));
        TAGS.put("c:ores", Arrays.asList("minecraft:coal_ore"));
    }

    private static Map<String, String> state(String... pairs) {
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) out.put(pairs[i], pairs[i + 1]);
        return out;
    }

    static char at(int x, int y) {
        if (y < 0 || y >= HEIGHT) return 'v';
        return GROUND[HEIGHT - 1 - y].charAt(Math.max(0, Math.min(WIDTH - 1, x)));
    }

    static String idAt(int x, int y) {
        char c = at(x, y);
        return c == 'v' ? "minecraft:void_air" : IDS.get(c);
    }

    /** The ground as an edit reads it, with biomes and light; the game answers void_air below the lowest layer. */
    static class Ground implements WorldAccess {
        @Override public Block getBlock(BlockPos3i p) {
            Map<String, String> s = STATES.get(at(p.getX(), p.getY()));
            return SimpleBlock.of(idAt(p.getX(), p.getY()), s == null ? Collections.<String, String>emptyMap() : s);
        }
        @Override public void setBlock(BlockPos3i p, Block block) { }
        @Override public String getWorldName() { return "ground"; }
        @Override public void flush() { }
        @Override public int lowestY() { return 0; }
        /** Desert from x 6 on. */
        @Override public String getBiome(BlockPos3i p) { return p.getX() >= 6 ? "minecraft:desert" : "minecraft:plains"; }
        /** As many as the column. */
        @Override public int getBlockLight(BlockPos3i p) { return p.getX(); }
        /** As many as the layer. */
        @Override public int getSkyLight(BlockPos3i p) { return p.getY(); }
    }

    /** {@code mask} bound as an edit of a player with a selection binds it. */
    static Mask bound(String mask, WorldAccess world, long seed) {
        return MaskBinding.bind(MaskParser.parse(mask), world, BlockPos3i.of(2, 1, 0), BlockPos3i.of(5, 4, 0), START, PLAYER, seed);
    }

    @BeforeEach
    void theGameKnowsTheBlocks() {
        PlatformBlockInfo.install(new PlatformBlockInfo() {
            @Override public boolean blockExists(String id) { return true; }
            @Override public boolean tagExists(String tag) { return TAGS.containsKey(tag); }
            @Override public boolean inTag(String id, String tag) { return tagBlocks(tag).contains(id); }
            @Override public List<String> tagBlocks(String tag) {
                return TAGS.containsKey(tag) ? TAGS.get(tag) : Collections.<String>emptyList();
            }
            @Override public boolean isSolid(String id) {
                return !Mask.isAir(id) && !id.equals("minecraft:water") && !id.equals("minecraft:short_grass");
            }
            @Override public boolean isFullCube(String id) {
                return isSolid(id) && !id.matches("minecraft:(chest|oak_slab|oak_stairs)");
            }
            @Override public List<Map<String, String>> allStates(String id) { return Collections.emptyList(); }
            @Override public boolean biomeExists(String id) { return true; }
        });
        PlayerEditState.bindHotbar(PLAYER, Arrays.asList("minecraft:stone", "minecraft:chest"));
        Map<BlockPos3i, Block> copied = new HashMap<>();
        copied.put(BlockPos3i.of(3, 1, 0), SimpleBlock.of("minecraft:oak_stairs", state("facing", "east")));
        copied.put(BlockPos3i.of(5, 1, 0), SimpleBlock.of("minecraft:stone"));
        copied.put(BlockPos3i.of(5, 2, 0), SimpleBlock.of("minecraft:dirt"));
        copied.put(BlockPos3i.of(5, 5, 0), SimpleBlock.of("minecraft:chest", state("facing", "south")));
        MaskBinding.installClipboards(id -> PLAYER.equals(id) ? copied::get : null);
    }

    @AfterEach
    void asBefore() {
        PlatformBlockInfo.install(null);
        MaskBinding.installClipboards(null);
        PlayerEditState.bindHotbar(PLAYER, Collections.<String>emptyList());
    }

    @Test
    void clipboardIsResolvedAgainAtEachWorldBinding() {
        BlockPos3i pos = BlockPos3i.of(5, 1, 0);
        Mask mask = bound("clipboard()", new Ground(), 42);
        assertTrue(mask.test(pos, "minecraft:stone"));
        MaskBinding.installClipboards(id -> p -> SimpleBlock.of("minecraft:dirt"));
        MaskBinding.bind(mask, new Ground(), null, null, START, PLAYER);
        assertFalse(mask.test(pos, "minecraft:stone"));
        assertTrue(mask.test(pos, "minecraft:dirt"));
        MaskBinding.installClipboards(null);
        MaskBinding.bind(mask, new Ground(), null, null, START, PLAYER);
        assertFalse(mask.test(pos, "minecraft:dirt"));
    }

    /** The cells {@code mask} takes, as rows like {@link #GROUND}. */
    static String cells(String mask, WorldAccess world) {
        Mask m = bound(mask, world, 42);
        StringBuilder out = new StringBuilder();
        for (int y = HEIGHT - 1; y >= 0; y--) {
            for (int x = 0; x < WIDTH; x++) out.append(m.test(BlockPos3i.of(x, y, 0), idAt(x, y)) ? '#' : '.');
            out.append('\n');
        }
        return out.toString();
    }

    // ---- The cases ----

    private static final String NONE = "............";
    private static final String ALL = "############";
    private static final Map<String, String> CASES = new LinkedHashMap<>();

    private static void takes(String mask, String... rows) {
        assertEquals(HEIGHT, rows.length, mask);
        CASES.put(mask, String.join("\n", rows) + "\n");
    }

    static {
        takes("notair()", "...........#", ".###........", ".###........", "..#..#..##..", ALL, ALL, "###..#######", "####.#######", ALL);
        // cave air is air too
        takes("air()", "###########.", "#...########", "#...########", "##.##.##..##", NONE, NONE, "...##.......", "....#.......", NONE);
        // what stops a player: not water, not short grass
        takes("solid()", "...........#", ".###........", ".###........", "..#..#..#...", "######..####", "#######.####", "###..#######", "####.#######", ALL);
        // a chest, a slab and stairs leave part of their cell open
        takes("fullcube()", "...........#", ".###........", ".###........", "..#.........", "######..####", "#######.####", "###..#######", "###..#######", ALL);
        // grass under short grass, the slab, the trunk or the chest touches no air; water does.
        // above the highest layer is open sky, below the lowest is nothing: bedrock shows only where the cave opens above it
        takes("surface()", "...........#", ".###........", ".#.#........", "..#..#..##..", "##.##.##..##", "...##.......", "..#..#......", "...#.#......", "....#.......");
        // the open side decides, whatever is above
        takes("wall()", "...........#", ".#.#........", ".#.#........", "..#..#..##..", NONE, NONE, "..#..#......", "...#.#......", NONE);
        takes("underground()", NONE, NONE, "..#.........", NONE, "..#..#..##..", "###..#######", "##....######", "###...######", "####.#######");
        // the selection's box, air in it included
        takes("region()", NONE, NONE, NONE, NONE, "..####......", "..####......", "..####......", "..####......", NONE);
        // bedrock and ores are not part of it
        takes("natural()", "...........#", NONE, NONE, NONE, "######..####", "#######.####", "###..####.##", "###..#######", NONE);
        takes("ores()", NONE, NONE, NONE, NONE, NONE, NONE, ".........#..", NONE, NONE);
        takes("logs()", NONE, NONE, "..#.........", "..#.........", NONE, NONE, NONE, NONE, NONE);
        takes("leaves()", NONE, ".###........", ".#.#........", NONE, NONE, NONE, NONE, NONE, NONE);
        // a waterlogged slab is a slab
        takes("liquid()", NONE, NONE, NONE, NONE, "......##....", ".......#....", NONE, NONE, NONE);
        // stone and a chest are in it
        takes("hotbar()", "...........#", NONE, NONE, ".....#......", NONE, NONE, "###..##...##", "###..#######", NONE);
        // copied: the stairs and the stone beside them as they stand, dirt where stone is now, the chest turned round
        takes("clipboard()", NONE, NONE, NONE, NONE, NONE, NONE, NONE, "...#.#......", NONE);

        takes("y(3..4)", NONE, NONE, NONE, NONE, ALL, ALL, NONE, NONE, NONE);
        takes("y(7..)", ALL, ALL, NONE, NONE, NONE, NONE, NONE, NONE, NONE);
        takes("axis(x)", rows(HEIGHT, ".....#......"));
        takes("axis(y)", NONE, NONE, NONE, NONE, ALL, NONE, NONE, NONE, NONE);
        takes("axis(z)", rows(HEIGHT, ALL));
        // the block below is stone
        takes("above(stone)", NONE, NONE, NONE, NONE, NONE, "###..##...##", "###..#######", NONE, NONE);
        // the block above is stone
        takes("below(stone)", NONE, "...........#", NONE, NONE, NONE, NONE, NONE, "###..##...##", "###..#######");
        takes("offset(0,-1,0,stone)", NONE, NONE, NONE, NONE, NONE, "###..##...##", "###..#######", NONE, NONE);
        takes("offset(2,0,0,water)", NONE, NONE, NONE, NONE, "....##......", ".....#......", NONE, NONE, NONE);
        takes("within(position(6,4,0),1)", NONE, NONE, NONE, "......#.....", ".....###....", "......#.....", NONE, NONE, NONE);
        // water goes on along z, so each water cell has two water neighbours there; the one at 7,4 has four in all
        takes("touching(water,1..3)", NONE, NONE, NONE, "......##....", ".....##.#...", "......###...", ".......#....", NONE, NONE);
        takes("beside(water)", NONE, NONE, NONE, NONE, ".....####...", "......###...", NONE, NONE, NONE);
        takes("around(water,8..26)", NONE, NONE, NONE, NONE, "......##....", "......##....", NONE, NONE, NONE);
        // straight distance, the ore itself included
        takes("near(ores(),2)", NONE, NONE, NONE, NONE, ".........#..", "........###.", ".......#####", "........###.", ".........#..");
        takes("biome(desert)", rows(HEIGHT, "......######"));
        takes("brightness(0..4)", rows(HEIGHT, "#####......."));
        takes("brightness(7..15,sky)", ALL, ALL, NONE, NONE, NONE, NONE, NONE, NONE, NONE);
        // from where the edit starts
        takes("radius(1..1)", NONE, NONE, NONE, ".....#......", "....#.#.....", ".....#......", NONE, NONE, NONE);
        takes("expr(y>7 && x<2)", "##..........", NONE, NONE, NONE, NONE, NONE, NONE, NONE, NONE);
        takes("regex('minecraft:oak_.*')", NONE, ".###........", ".###........", "..#.....#...", NONE, NONE, NONE, "...#........", NONE);

        // the forms without a name
        takes("stone|dirt", "...........#", NONE, NONE, NONE, NONE, "####.....###", "###..##...##", "###..#######", NONE);
        takes("oak_stairs[facing=east]", NONE, NONE, NONE, NONE, NONE, NONE, NONE, "...#........", NONE);
        takes("oak_stairs[facing=north]", rows(HEIGHT, NONE));
        takes("[waterlogged]", NONE, ".###........", ".#.#........", ".....#..#...", NONE, NONE, NONE, "...#........", NONE);
        takes("[waterlogged=true]", NONE, NONE, NONE, "........#...", NONE, NONE, NONE, NONE, NONE);
        takes("#logs", NONE, NONE, "..#.........", "..#.........", NONE, NONE, NONE, NONE, NONE);
    }

    private static String[] rows(int count, String row) {
        String[] out = new String[count];
        Arrays.fill(out, row);
        return out;
    }

    @Test
    void eachFunctionTakesTheCellsItsHelpNames() {
        List<String> wrong = new ArrayList<>();
        for (Map.Entry<String, String> c : CASES.entrySet()) {
            String got = cells(c.getKey(), new Ground());
            if (!got.equals(c.getValue())) wrong.add(c.getKey() + " should take\n" + c.getValue() + "but takes\n" + got);
        }
        assertTrue(wrong.isEmpty(), () -> wrong.size() + " masks:\n" + String.join("\n", wrong));
    }

    /** The functions checked by a test of their own below. */
    private static final List<String> OWN_TEST = Arrays.asList("angle", "bend", "peaks", "pits", "surfaceangle", "noise", "chance");

    @Test
    void noFunctionIsLeftOut() {
        Set<String> missing = new TreeSet<>(MaskFunctions.USAGE.keySet());
        for (String mask : CASES.keySet()) missing.remove(mask.replaceAll("\\(.*", ""));
        missing.removeAll(OWN_TEST);
        assertTrue(missing.isEmpty(), () -> "no cells drawn for " + missing + ": add a case from what the help says");
    }

    // ---- What a mask cannot know is never "everything" ----

    @Test
    void aRegionMaskWithoutASelectionRefusesThePlayersEdit() {
        for (String mask : new String[]{"region()", "!region()", "stone&region()", "near(region(),2)", "surface()|region()"}) {
            InputException e = assertThrows(InputException.class,
                () -> MaskBinding.bind(MaskParser.parse(mask), new Ground(), null, null, START, PLAYER), mask);
            assertEquals("msg.engine.no_selection", e.getKey(), mask);
        }
        Mask nobody = MaskBinding.bind(MaskParser.parse("region()"), new Ground(), null, null, START, null);
        assertFalse(nobody.test(START, "minecraft:stone"), "nobody's selection holds no cell");
    }

    @Test
    void lightTheWorldCannotTellIsNotAMatch() {
        WorldAccess dark = new Ground() {
            @Override public int getBlockLight(BlockPos3i p) { return -1; }
            @Override public int getSkyLight(BlockPos3i p) { return -1; }
        };
        assertFalse(bound("brightness(0..15)", dark, 1).test(START, "minecraft:stone"));
        assertFalse(bound("brightness(0..15,sky)", dark, 1).test(START, "minecraft:stone"));
        assertFalse(MaskParser.parse("brightness(0..15)").test(START, "minecraft:stone"), "no world at all");
    }

    // ---- Masks that read a slope, a noise or a seed ----

    /** Ground height by column: flat, a rise of one a block, flat, a cliff of three, flat with a bump of one. */
    private static final int[] HEIGHTS = {3, 3, 3, 4, 5, 6, 6, 6, 3, 3, 4, 3};

    /** The columns whose topmost block {@code mask} takes. */
    private static String columns(String mask, int below) {
        WorldAwareMask.WorldAccessor slopes = p -> p.getY() <= HEIGHTS[Math.max(0, Math.min(11, p.getX()))] && p.getY() >= 0
            ? "minecraft:stone" : "minecraft:air";
        Mask m = WorldAwareMask.bindIfAware(MaskParser.parse(mask), slopes);
        StringBuilder out = new StringBuilder();
        for (int x = 0; x < 12; x++) out.append(m.test(BlockPos3i.of(x, HEIGHTS[x] - below, 0), "minecraft:stone") ? '#' : '.');
        return out.toString();
    }

    @Test
    void slopeMasksReadTheGroundAround() {
        // rise over the two neighbouring columns: one block is 27 degrees, two are 45, three are 56
        assertEquals("###..##..###", columns("angle(0..30)", 0));
        assertEquals("...##.......", columns("angle(40..50)", 0));
        assertEquals(".......##...", columns("angle(50..89)", 0));
        // the ground's slope holds for the blocks under it; exposed leaves those out
        assertEquals("###..##..###", columns("angle(0..30)", 1));
        assertEquals("###..##..###", columns("angle(0..30,exposed)", 0));
        assertEquals("............", columns("angle(0..30,exposed)", 2));
        // where the slope changes: up at the foot of a rise, down at its edge
        assertEquals("..#.....##.#", columns("bend(0.5..2)", 0));
        assertEquals(".......#..#.", columns("bend(-2..-1)", 0));
        // only where both sides fall: the bump
        assertEquals("..........#.", columns("peaks(0.5..1.5)", 0));
        assertEquals("............", columns("pits(0..)", 0));
        assertEquals("............", columns("peaks(2..)", 0), "the bump falls by one");
    }

    @Test
    void surfaceAngleIsMeasuredFromStraightUp() {
        WorldAwareMask.WorldAccessor floor = p -> p.getY() <= 0 ? "stone" : "air";
        WorldAwareMask.WorldAccessor wall = p -> p.getX() <= 0 ? "stone" : "air";
        WorldAwareMask.WorldAccessor ceiling = p -> p.getY() >= 0 ? "stone" : "air";
        String[] masks = {"surfaceangle(0..45)", "surfaceangle(80..100)", "surfaceangle(135..180)"};
        WorldAwareMask.WorldAccessor[] worlds = {floor, wall, ceiling};
        for (int m = 0; m < 3; m++) {
            for (int w = 0; w < 3; w++) {
                Mask mask = WorldAwareMask.bindIfAware(MaskParser.parse(masks[m]), worlds[w]);
                assertEquals(m == w, mask.test(BlockPos3i.of(0, 0, 0), "stone"), masks[m] + " world " + w);
            }
        }
        Mask all = WorldAwareMask.bindIfAware(MaskParser.parse("surfaceangle(0..180)"), floor);
        assertEquals(false, all.test(BlockPos3i.of(0, -5, 0), "stone"), "buried: no surface");
        assertEquals(false, all.test(BlockPos3i.of(0, 1, 0), "air"), "air has no surface");
    }

    /** The cells of a 24-block cube {@code mask} takes with {@code seed}. */
    private static Set<Integer> cube(String mask, long seed) {
        Mask m = bound(mask, new Ground(), seed);
        Set<Integer> out = new TreeSet<>();
        for (int i = 0; i < 24 * 24 * 24; i++) {
            if (m.test(BlockPos3i.of(i % 24 * 3, i / 24 % 24 * 3, i / 576 * 3), "minecraft:stone")) out.add(i);
        }
        return out;
    }

    @Test
    void chanceTakesItsShareAndRepeatsWithTheSeed() {
        double all = 24 * 24 * 24;
        assertEquals(0.5, cube("chance(0.5)", 1).size() / all, 0.02);
        assertEquals(0.1, cube("chance(0.1)", 1).size() / all, 0.02);
        assertEquals(0, cube("chance(0)", 1).size());
        assertEquals((int) all, cube("chance(1)", 1).size());
        assertEquals(cube("chance(0.5)", 1), cube("chance(0.5)", 1));
        assertNotEquals(cube("chance(0.5)", 1), cube("chance(0.5)", 2));
        assertEquals(cube("chance(0.5)", 1), cube("chance(percent(50))", 1), "two ways to write one half");
    }

    @Test
    void noiseBandsSplitTheSpaceAndKeepTheirPlace() {
        double all = 24 * 24 * 24;
        for (String kind : new String[]{"simplex", "perlin", "ridged", "voronoi"}) {
            Set<Integer> low = cube("noise(" + kind + ",0..0.5,size=20)", 1);
            Set<Integer> high = cube("noise(" + kind + ",0.5..1,size=20)", 1);
            assertTrue(low.size() > all * 0.05 && high.size() > all * 0.05, kind + ": " + low.size() + " and " + high.size());
            Set<Integer> both = new TreeSet<>(low);
            both.addAll(high);
            assertEquals((int) all, both.size(), kind + ": every value is in 0..1");
            assertEquals(low, cube("noise(" + kind + ",0..0.5,size=20)", 2), kind + ": its own seed, not the edit's");
            assertNotEquals(low, cube("noise(" + kind + ",0..0.5,size=20,seed=7)", 1), kind);
        }
    }
}
