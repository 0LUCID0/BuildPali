package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.io.WorldAccess;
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
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every pattern function on one small ground: what stands there after the edit, drawn by hand from what the help says
 * about it (help.syntax.pattern.*), never copied from the code's answer; for the random ones, their shares and seeds.
 */
class PatternCellsTest {
    /** A cut through the ground, top row first; the same cut at every z. */
    private static final String[] GROUND = {
        "........",
        "..T.....",   // oak stairs facing east
        "dddd,,dd",   // a cave (cave air) below the open ground
        "ssssssss",
    };
    private static final String PLAYER = "00000000-0000-0000-0000-0000000000ce";

    private static final Map<Character, String> IDS = new HashMap<>();
    static {
        for (String id : new String[]{".air", ",cave_air", "sstone", "ddirt", "Toak_stairs", "Pspruce_stairs", "Ggold_block",
                                      "Iiron_block", "ggrass_block", "Ssand"}) {
            IDS.put(id.charAt(0), "minecraft:" + id.substring(1));
        }
    }

    private static Block blockAt(int x, int y) {
        char c = y < 0 || y >= GROUND.length ? '.' : GROUND[GROUND.length - 1 - y].charAt(Math.max(0, Math.min(7, x)));
        return c == 'T' ? SimpleBlock.of(IDS.get(c), Collections.singletonMap("facing", "east")) : SimpleBlock.of(IDS.get(c));
    }

    private static final WorldAccess WORLD = new WorldAccess() {
        @Override public Block getBlock(BlockPos3i p) { return blockAt(p.getX(), p.getY()); }
        @Override public void setBlock(BlockPos3i p, Block b) { }
        @Override public String getWorldName() { return "ground"; }
        @Override public void flush() { }
    };

    @BeforeEach
    void thePlayerHoldsThings() {
        Map<HandPattern.Source, Block> held = new HashMap<>();
        held.put(HandPattern.Source.HAND, SimpleBlock.of("minecraft:gold_block"));
        held.put(HandPattern.Source.OFFHAND, SimpleBlock.of("minecraft:iron_block"));
        HandPattern.bind(PLAYER, held);
        HandPattern.bindCorner(PLAYER, BlockPos3i.of(0, 1, 0));
        HandPattern.bindSlots(PLAYER, Collections.singletonMap(5, SimpleBlock.of("minecraft:gold_block")));
        PlayerEditState.bindHotbar(PLAYER, Arrays.asList("minecraft:stone", "minecraft:dirt"));
        PlayerEditState.bindSelection(PLAYER, BlockPos3i.of(0, 0, 0), BlockPos3i.of(7, 3, 0));
        // gold and iron side by side, copied from its first block
        ClipboardPattern.bind(PLAYER, p -> p.getY() != 0 || p.getZ() != 0 ? null
            : p.getX() == 0 ? "minecraft:gold_block" : p.getX() == 1 ? "minecraft:iron_block" : null, BlockPos3i.of(1, 0, 0));
        BiomePattern.bind(PLAYER, p -> p.getX() >= 4 ? "minecraft:desert" : "minecraft:plains");
    }

    @AfterEach
    void asBefore() {
        HandPattern.bind(PLAYER, null);
        HandPattern.bindCorner(PLAYER, null);
        PlayerEditState.bindHotbar(PLAYER, null);
        PlayerEditState.bindSelection(PLAYER, null, null);
        PlayerEditState.takeBiomes(PLAYER);
        ClipboardPattern.unbind(PLAYER);
        BiomePattern.unbind(PLAYER);
    }

    private static Pattern parse(String text) {
        return PatternParser.parse(text, SimpleBlock::of);
    }

    private static Block put(Pattern p, PatternContext ctx, int x, int y, int z) {
        Block now = blockAt(x, y);
        Block b = p.apply(ctx, BlockPos3i.of(x, y, z), now);
        return b == null ? now : b;
    }

    /** What stands on the ground's cut after {@code /bp edit set <pattern>}, as rows like {@link #GROUND}. */
    private static String after(String pattern) {
        Map<String, Character> letters = new HashMap<>();
        IDS.forEach((c, id) -> letters.put(id, c));
        Pattern p = parse(pattern);
        PatternContext ctx = SessionPatternContext.of(WORLD, PLAYER, 42);
        StringBuilder out = new StringBuilder();
        for (int y = GROUND.length - 1; y >= 0; y--) {
            for (int x = 0; x < 8; x++) {
                Block b = put(p, ctx, x, y, 0);
                out.append(letters.getOrDefault(PlatformBlockInfo.namespaced(b.getId()), '?'));
            }
            out.append('\n');
        }
        return out.toString();
    }

    private static final Map<String, String> CASES = new LinkedHashMap<>();

    private static void gives(String pattern, String... rows) {
        CASES.put(pattern, String.join("\n", rows) + "\n");
    }

    static {
        gives("gold_block", "GGGGGGGG", "GGGGGGGG", "GGGGGGGG", "GGGGGGGG");
        gives("same()", GROUND);
        gives("hand()", "GGGGGGGG", "GGGGGGGG", "GGGGGGGG", "GGGGGGGG");
        gives("offhand()", "IIIIIIII", "IIIIIIII", "IIIIIIII", "IIIIIIII");
        gives("slot(5)", "GGGGGGGG", "GGGGGGGG", "GGGGGGGG", "GGGGGGGG");
        gives("slot(6)", GROUND);   // nothing there: the blocks stay
        // 1 is stone, 3 dirt, 254 was no block
        gives("expr(x%2*2+1)", "sdsdsdsd", "sdsdsdsd", "sdsdsdsd", "sdsdsdsd");
        gives("expr(min(y,1)*253+1)", "........", "..T.....", "dddd,,dd", "ssssssss");
        // the block at the first corner, 0,1,0
        gives("pos1()", "dddddddd", "dddddddd", "dddddddd", "dddddddd");
        // one copy, where it was taken from; outside it the blocks stay
        gives("clipboard()", "........", "..T.....", "dddd,,dd", "sGIsssss");
        gives("clipboard(1,0,0)", "........", "..T.....", "dddd,,dd", "GIssssss");
        // another type for what is there; air stays air
        gives("keep(spruce_stairs)", "........", "..P.....", "PPPP,,PP", "PPPPPPPP");
        gives("typeswap(oak,spruce)", "........", "..P.....", "dddd,,dd", "ssssssss");
        gives("if(stone,gold_block,iron_block)", "IIIIIIII", "IIIIIIII", "IIIIIIII", "GGGGGGGG");
        gives("if(dirt,gold_block)", "........", "..T.....", "GGGG,,GG", "ssssssss");
        gives("if(region()&dirt,gold_block)", "........", "..T.....", "GGGG,,GG", "ssssssss");
        gives("height(0..0,gold_block,2..3,iron_block)", "IIIIIIII", "IIIIIIII", "dddd,,dd", "GGGGGGGG");
        gives("cycle(stone,dirt,gold_block)", "sdGsdGsd", "GsdGsdGs", "dGsdGsdG", "sdGsdGsd");
        gives("cycle2d(stone,gold_block,x=2,z=1)", "ssGGssGG", "ssGGssGG", "ssGGssGG", "ssGGssGG");
        gives("cycle3d(stone,gold_block,x=2,y=2,z=1)", "GGssGGss", "GGssGGss", "ssGGssGG", "ssGGssGG");
        // what stands one lower; below the ground there is nothing
        gives("offset(0,-1,0,same())", "..T.....", "dddd,,dd", "ssssssss", "........");
        gives("ignore(x,cycle(stone,gold_block))", "GGGGGGGG", "ssssssss", "GGGGGGGG", "ssssssss");
        gives("gradient(y,stone,dirt,gold_block,iron_block,from=0,to=3)", "IIIIIIII", "GGGGGGGG", "dddddddd", "ssssssss");
        gives("gradient(-y,stone,dirt,gold_block,iron_block,from=0,to=3)", "ssssssss", "dddddddd", "GGGGGGGG", "IIIIIIII");
        // the top layer of every floor, the cave's too; under the stairs is no top, and air is none either
        gives("surfacelayer(1,gold_block)", "........", "..G.....", "GGdG,,GG", "ssssGGss");
        gives("surfacelayer(2,gold_block)", "........", "..G.....", "GGGG,,GG", "GGsGGGGG");
        gives("biomesurface()", "ggggSSSS", "ggggSSSS", "ggggSSSS", "ggggSSSS");
        // the biome changes, the blocks stay
        gives("biome(desert)", GROUND);
    }

    @Test
    void eachFunctionPutsWhatItsHelpSays() {
        List<String> wrong = new ArrayList<>();
        for (Map.Entry<String, String> c : CASES.entrySet()) {
            String got = after(c.getKey());
            if (!got.equals(c.getValue())) wrong.add(c.getKey() + " should give\n" + c.getValue() + "but gives\n" + got);
        }
        assertTrue(wrong.isEmpty(), () -> wrong.size() + " patterns:\n" + String.join("\n", wrong));
    }

    /** Functions whose promise is checked by a test of their own : the class that does it. */
    private static final Map<String, String> ELSEWHERE = new TreeMap<>();
    static {
        for (String fn : new String[]{"relative", "once", "once2d", "color", "lighten", "darken", "anglecolor", "desaturate",
                                      "saturate", "averagecolor"}) ELSEWHERE.put(fn, "FawePatternSyntaxTest");
        for (String fn : new String[]{"nbt", "sign"}) ELSEWHERE.put(fn, "NbtFunctionsTest");
        ELSEWHERE.put("exact", "ExactPatternTest");
        ELSEWHERE.put("surfacepaint", "SurfacePaintTest");
    }

    @Test
    void noFunctionIsLeftOut() {
        Set<String> missing = new TreeSet<>(PatternFunctions.USAGE.keySet());
        List<String> tried = new ArrayList<>(CASES.keySet());
        tried.addAll(SHARES.keySet());
        tried.addAll(Arrays.asList(NEARBY));
        tried.addAll(Arrays.asList(NOT_BY_COMMAND_SEED));
        for (String pattern : tried) missing.remove(pattern.replaceAll("\\(.*", ""));
        missing.removeAll(ELSEWHERE.keySet());

        assertTrue(missing.isEmpty(), () -> "nothing drawn for " + missing + ": add a case from what the help says");
    }

    // ---- The random ones ----

    /** Pattern, then the share of the cells each block should have. */
    private static final Map<String, Object[]> SHARES = new LinkedHashMap<>();
    static {
        SHARES.put("stone,dirt", new Object[]{"stone", 0.5, "dirt", 0.5});
        SHARES.put("weight(3,stone),dirt", new Object[]{"stone", 0.75, "dirt", 0.25});
        SHARES.put("(weight(3,stone),dirt),gold_block", new Object[]{"stone", 0.375, "dirt", 0.125, "gold_block", 0.5});
        SHARES.put("scatter(0.3,stone)", new Object[]{"stone", 0.3, "air", 0.7});
        SHARES.put("hotbar()", new Object[]{"stone", 0.5, "dirt", 0.5});
        SHARES.put("anystate(stone)", new Object[]{"stone", 1.0});
        SHARES.put("pick(stone)", new Object[]{"stone", 1.0});
    }
    /** Patterns without a fixed share: seeded all the same. */
    private static final String[] NEARBY = {
        "spread(2,2,2,cycle3d(stone,dirt,gold_block))", "randomoffset(2,2,2,cycle3d(stone,dirt,gold_block))",
        "solidspread(2,2,2,cycle3d(stone,dirt,gold_block))", "spaced(4,stone)", "spaced2d(4,stone)"};
    private static final String[] NOT_BY_COMMAND_SEED = {"surfacespread(2,cycle3d(stone,dirt,gold_block))", "noise(simplex,stone,dirt,size=9)"};

    /** The blocks a pattern puts into 24 x 24 x 24 cells of open air. */
    private static String[] cube(String pattern, long seed) {
        Pattern p = parse(pattern);
        PatternContext ctx = SessionPatternContext.of(WORLD, PLAYER, seed);
        String[] out = new String[24 * 24 * 24];
        for (int i = 0; i < out.length; i++) {
            Block b = put(p, ctx, i % 24, 50 + i / 24 % 24, i / 576);
            out[i] = b.getId().replace("minecraft:", "");
        }
        return out;
    }

    @Test
    void mixesKeepTheirShares() {
        SHARES.forEach((pattern, shares) -> {
            List<String> cells = Arrays.asList(cube(pattern, 5));
            for (int i = 0; i < shares.length; i += 2) {
                assertEquals((Double) shares[i + 1], Collections.frequency(cells, shares[i]) / (double) cells.size(), 0.02,
                    pattern + ": " + shares[i]);
            }
        });
    }

    @Test
    void theSameSeedRepeatsAndAnotherDoesNot() {
        List<String> seeded = new ArrayList<>(SHARES.keySet());
        seeded.addAll(Arrays.asList(NEARBY));
        for (String pattern : seeded) {
            assertEquals(Arrays.asList(cube(pattern, 1)), Arrays.asList(cube(pattern, 1)), pattern);
            if (new TreeSet<>(Arrays.asList(cube(pattern, 1))).size() > 1) {
                assertNotEquals(Arrays.asList(cube(pattern, 1)), Arrays.asList(cube(pattern, 2)), pattern);
            }
        }
        // noise has a seed of its own: patches stay where they are from one command to the next
        String noise = NOT_BY_COMMAND_SEED[1];
        assertEquals(Arrays.asList(cube(noise, 1)), Arrays.asList(cube(noise, 2)));
        assertNotEquals(Arrays.asList(cube(noise, 1)), Arrays.asList(cube("noise(simplex,stone,dirt,size=9,seed=2)", 1)));
    }

    @Test
    void spreadTakesABlockFromWithinItsReach() {
        // layers a block thick: what a cell gets tells how far it was taken from
        Pattern p = parse("spread(0,2,0,height(50..50,stone,51..51,dirt,52..52,gold_block,53..53,iron_block,54..54,sand))");
        PatternContext ctx = SessionPatternContext.of(WORLD, PLAYER, 3);
        Set<String> seen = new TreeSet<>();
        for (int i = 0; i < 2000; i++) seen.add(put(p, ctx, i % 50, 52, i / 50).getId().replace("minecraft:", ""));
        assertEquals(new TreeSet<>(Arrays.asList("stone", "dirt", "gold_block", "iron_block", "sand")), seen);
        seen.clear();
        for (int i = 0; i < 2000; i++) seen.add(put(p, ctx, i % 50, 51, i / 50).getId().replace("minecraft:", ""));
        assertTrue(!seen.contains("sand"), "three up is out of reach: " + seen);
    }

    @Test
    void surfaceSpreadWalksOverTheSurfaceOnly() {
        // one step from the buried stone below the stairs' floor leads only to cells with an open face
        Pattern p = parse("surfacespread(1,same())");
        PatternContext ctx = SessionPatternContext.of(WORLD, PLAYER, 3);
        Set<String> seen = new TreeSet<>();
        for (int z = 0; z < 200; z++) seen.add(put(p, ctx, 3, 0, z).getId().replace("minecraft:", ""));
        assertEquals(new TreeSet<>(Arrays.asList("dirt", "stone")), seen, "the dirt above and the cave's floor beside it");
    }

    @Test
    void spacedBlocksKeepTheirDistance() {
        for (String pattern : new String[]{"spaced(4,stone)", "spaced2d(4,stone)"}) {
            String[] cells = cube(pattern, 9);
            List<int[]> put = new ArrayList<>();
            for (int i = 0; i < cells.length; i++) if (cells[i].equals("stone")) put.add(new int[]{i % 24, i / 24 % 24, i / 576});
            assertTrue(put.size() > 20, pattern + " puts some: " + put.size());
            boolean flat = pattern.startsWith("spaced2d");
            for (int[] a : put) {
                for (int[] b : put) {
                    int dx = a[0] - b[0], dy = flat ? 0 : a[1] - b[1], dz = a[2] - b[2];
                    int d = dx * dx + dy * dy + dz * dz;
                    assertTrue(d == 0 || d >= 16, pattern + ": " + Arrays.toString(a) + " and " + Arrays.toString(b));
                }
            }
        }
    }

    @Test
    void statesAreKeptOrChangedAsWritten() {
        PatternContext ctx = SessionPatternContext.of(WORLD, PLAYER, 1);
        assertEquals("east", put(parse("keep(spruce_stairs)"), ctx, 2, 2, 0).getProperties().get("facing"));
        assertEquals("east", put(parse("typeswap(oak,spruce)"), ctx, 2, 2, 0).getProperties().get("facing"));
        Block turned = put(parse("keep([facing=north])"), ctx, 2, 2, 0);
        assertEquals("minecraft:oak_stairs", turned.getId());
        assertEquals("north", turned.getProperties().get("facing"));
        assertEquals("west", put(parse("hand([facing=west])"), ctx, 0, 0, 0).getProperties().get("facing"));
    }

    @Test
    void biomeIsNotedForEveryCell() {
        after("biome(desert)");
        Map<BlockPos3i, String> noted = PlayerEditState.takeBiomes(PLAYER);
        assertEquals(32, noted.size());
        assertEquals(Collections.singleton("minecraft:desert"), new TreeSet<>(noted.values()));
    }
}
