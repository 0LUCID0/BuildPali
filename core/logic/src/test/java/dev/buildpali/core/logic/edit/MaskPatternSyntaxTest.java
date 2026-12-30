package dev.buildpali.core.logic.edit;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.WorldAwareMask;
import dev.buildpali.core.logic.edit.mask.WorldEditMasks;
import dev.buildpali.core.logic.edit.pattern.ClipboardPattern;
import dev.buildpali.core.logic.edit.pattern.HandPattern;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import java.util.TreeMap;

/**
 * WorldEdit's mask and pattern syntax through BP's parsers, on a small fake world. Every
 * form here used to be refused, or — worse — accepted as a block name that matched nothing
 * (or, negated, everything). The game's side (tags, states, solidity) is a fake
 * {@link PlatformBlockInfo}.
 */
class MaskPatternSyntaxTest {

    private final Map<BlockPos3i, String> ids = new HashMap<>();
    private final Map<BlockPos3i, Map<String, String>> states = new HashMap<>();
    private final Map<BlockPos3i, String> biomes = new HashMap<>();
    private BlockPos3i selMin = BlockPos3i.of(0, 0, 0), selMax = BlockPos3i.of(5, 5, 5);

    private void put(int x, int y, int z, String id, String... kv) {
        BlockPos3i p = BlockPos3i.of(x, y, z);
        ids.put(p, "minecraft:" + id);
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        states.put(p, m);
    }

    private final WorldAwareMask.WorldAccessor world = new WorldAwareMask.WorldAccessor() {
        @Override public String getBlockAt(BlockPos3i pos) { String s = ids.get(pos); return s == null ? "minecraft:air" : s; }
        @Override public Map<String, String> getStateAt(BlockPos3i pos) { Map<String, String> s = states.get(pos); return s == null ? new HashMap<>() : s; }
        @Override public String getBiomeAt(BlockPos3i pos) { String b = biomes.get(pos); return b == null ? "minecraft:plains" : b; }
        @Override public BlockPos3i selectionMin() { return selMin; }
        @Override public BlockPos3i selectionMax() { return selMax; }
    };

    private boolean test(String mask, int x, int y, int z) {
        Mask m = MaskParser.parse(mask);
        WorldAwareMask.bindIfAware(m, world);
        return m.test(BlockPos3i.of(x, y, z), world.getBlockAt(BlockPos3i.of(x, y, z)));
    }

    @BeforeEach
    void setUp() {
        put(0, 0, 0, "stone");
        put(0, 1, 0, "grass_block");
        put(1, 0, 0, "dirt");
        put(2, 0, 0, "water");
        put(3, 0, 0, "poppy");
        put(4, 0, 0, "oak_stairs", "facing", "north", "half", "bottom");
        put(4, 1, 0, "spruce_stairs", "facing", "south", "half", "top");
        put(5, 0, 0, "white_wool");
        for (int x = 10; x <= 12; x++) for (int y = 0; y <= 2; y++) for (int z = 10; z <= 12; z++) put(x, y, z, "stone");
        biomes.put(BlockPos3i.of(1, 0, 0), "minecraft:desert");
        PlatformBlockInfo.install(new FakeGame());
    }

    @AfterEach
    void tearDown() {
        PlatformBlockInfo.install(null);
    }

    // ── masks ────────────────────────────────────────────────────────────────

    @Test
    void offsetMasks() {
        assertTrue(test("above(stone)", 0, 1, 0), "above stone");
        assertFalse(test("above(stone)", 1, 1, 0), "above dirt");
        assertTrue(test("below(grass_block)", 0, 0, 0), "below grass");
        assertFalse(test("below(grass_block)", 1, 0, 0));
    }

    @Test
    void ampersandIsAnd() {
        assertTrue(test("!air&above(stone)", 0, 1, 0));
        assertFalse(test("!air&above(stone)", 1, 1, 0), "air above dirt: used to match (the whole thing was one negated block name)");
        assertFalse(test("!air&above(stone)", 1, 0, 0));
        assertTrue(test("stone&y(0)", 0, 0, 0));
        assertFalse(test("stone&y(1)", 0, 0, 0));
    }

    @Test
    void expressions() {
        assertTrue(test("expr(y>0)", 0, 1, 0));
        assertFalse(test("expr(y>0)", 0, 0, 0));
        assertTrue(test("expr(x<1&&y==0)", 0, 0, 0), "&& stays inside the expression");
        assertFalse(test("expr(x<1&&y==0)", 1, 0, 0));
        assertTrue(test("stone&expr(x<1||y>5)", 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("expr(y>)"));
    }

    @Test
    void selectionAliasesReadTheBinding() {
        for (String m : new String[]{"#region", "#selection", "#sel", "#dregion", "#dsel"}) {
            assertTrue(test(WorldEditMasks.convert(m), 2, 2, 2), m + " inside");
            assertFalse(test(WorldEditMasks.convert(m), 9, 9, 9), m + " outside");
        }
        assertTrue(test("!region()", 9, 9, 9), "a composite passes the binding down");
        assertFalse(test("!region()", 2, 2, 2));
    }

    @Test
    void worldMasksInsideCompositesAreBound() {
        assertFalse(test("surface() & stone", 11, 1, 11), "enclosed stone: #surface used to stay unbound (pass-all) inside &");
        assertTrue(test("surface() & stone", 10, 0, 10));
        assertTrue(test("offset(0,-1,0,stone) | dirt", 0, 1, 0));
    }

    @Test
    void stateMasks() {
        assertTrue(test("oak_stairs[facing=north]", 4, 0, 0));
        assertFalse(test("oak_stairs[facing=south]", 4, 0, 0));
        assertTrue(test("[facing=north]", 4, 0, 0));
        assertFalse(test("[facing=north]", 4, 1, 0));
        assertFalse(test("[facing=north]", 0, 0, 0), "stone has no facing: every listed property must be there");
        assertTrue(test("[facing]", 4, 0, 0), "a bare name: has the property");
        assertFalse(test("[facing]", 0, 0, 0));
        assertTrue(test(WorldEditMasks.convert("^[facing=north]"), 0, 0, 0), "WorldEdit's ^[..]: a block without it passes");
        assertFalse(test(WorldEditMasks.convert("^[facing=north]"), 4, 1, 0));
        assertFalse(test(WorldEditMasks.convert("^=[facing=north]"), 0, 0, 0), "WorldEdit's strict form: it must be there");
        assertTrue(test("stone|oak_stairs[half=bottom]", 4, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("^oak_stairs"), "^type is a pattern");
    }

    @Test
    void biomeTagSolid() {
        assertTrue(test("biome(desert)", 1, 0, 0));
        assertFalse(test("biome(desert)", 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("biome(not_a_biome)"));
        assertTrue(test("#wool", 5, 0, 0));
        assertFalse(test("#wool", 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("#no_such_tag"));
        assertTrue(test("solid()", 0, 0, 0));
        assertFalse(test("solid()", 2, 0, 0), "water is not solid");
        assertFalse(test("solid()", 3, 0, 0), "a flower is not solid");
    }

    @Test
    void randomAndPlainForms() {
        assertTrue(test("stone|dirt", 1, 0, 0));
        assertTrue(test("!stone", 1, 0, 0));
        assertTrue(test("existing()", 0, 0, 0));
        assertTrue(test("air()", 7, 7, 7));
        assertTrue(test("true", 0, 0, 0));
        assertFalse(test("false", 0, 0, 0));
        Mask half = MaskParser.parse("chance(0.5)");
        int n = 0;
        for (int i = 0; i < 2000; i++) if (half.test(BlockPos3i.of(i, 64, i * 7), "minecraft:stone")) n++;
        assertTrue(n > 700 && n < 1300, "about half: " + n);
    }

    @Test
    void nonsenseIsRefusedNotSilentlyEmpty() {
        // WorldEdit spellings are refused with the rewrite; these have none and say why
        for (String bad : new String[]{"~", "*oak_log", "stone!", "not a block", "$", "##", "^[]", "@stone"}) {
            assertThrows(IllegalArgumentException.class, () -> MaskParser.parse(bad), bad);
        }
        assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("stonee"), "unknown block (the game says)");
        IllegalArgumentException bare = assertThrows(IllegalArgumentException.class, () -> MaskParser.parse("solid"));
        assertTrue(bare.getMessage().contains("solid()"), "a function name without () shows the call: " + bare.getMessage());
        assertTrue(test("air", 7, 7, 7), "air is a block, so the bare word stays the block");
    }

    // ── patterns ─────────────────────────────────────────────────────────────

    private static Block resolve(String name) {
        String id = name.contains(":") ? name : "minecraft:" + name;
        int open = id.indexOf('[');
        if (open < 0) return new SimpleBlock(id);
        Map<String, String> props = new HashMap<>();
        for (String kv : id.substring(open + 1, id.length() - 1).split(",")) {
            String[] a = kv.split("=");
            props.put(a[0], a[1]);
        }
        return new SimpleBlock(id.substring(0, open), props);
    }

    private static String show(Block b) {
        return b.getProperties().isEmpty() ? b.getId() : b.getId() + new TreeMap<>(b.getProperties());
    }

    private static Set<String> outputs(String pattern, Block current) {
        Pattern p = PatternParser.parse(pattern, MaskPatternSyntaxTest::resolve);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 400; i++) seen.add(show(p.apply(null, BlockPos3i.of(i, 0, 0), current)));
        return seen;
    }

    @Test
    void typeAndStateApply() {
        Block stairs = resolve("spruce_stairs[facing=east,half=top]");
        assertEquals(Collections.singleton("minecraft:oak_stairs{facing=east, half=top}"), outputs("keep(oak_stairs)", stairs));
        assertEquals(Collections.singleton("minecraft:spruce_stairs{facing=north, half=top}"), outputs("keep([facing=north])", stairs));
        assertEquals(Collections.singleton("minecraft:oak_stairs{facing=north, half=top}"), outputs("keep(oak_stairs[facing=north])", stairs));
        Block air = resolve("air");
        assertSame(air, PatternParser.parse("keep(oak_stairs)", MaskPatternSyntaxTest::resolve).apply(null, BlockPos3i.of(0, 0, 0), air),
            "nothing to change on air: the current block comes back (the session skips it)");
    }

    @Test
    void randomStateAndTags() {
        assertEquals(new HashSet<>(Arrays.asList("minecraft:oak_stairs{facing=north, half=bottom}",
                "minecraft:oak_stairs{facing=south, half=bottom}")), outputs("anystate(oak_stairs[half=bottom])", null));
        assertEquals(Collections.singleton("minecraft:oak_stairs{facing=south, half=top}"),
            outputs("anystate(oak_stairs[facing=south,half=top])", null));
        assertThrows(IllegalArgumentException.class, () -> outputs("anystate(oak_stairs[half=sideways])", null));
        assertEquals(new HashSet<>(Arrays.asList("minecraft:oak_log{axis=x}", "minecraft:oak_log{axis=y}", "minecraft:oak_log{axis=z}")),
            outputs("anystate(oak_log)", null));
        assertDoesNotThrow(() -> PatternParser.parse("#wool,weight(3,stone)", MaskPatternSyntaxTest::resolve));
        assertDoesNotThrow(() -> PatternParser.parse("weight(3,stone),#wool", MaskPatternSyntaxTest::resolve));
        assertEquals(new HashSet<>(Arrays.asList("minecraft:white_wool", "minecraft:red_wool")), outputs("#wool", null));
        assertEquals(new HashSet<>(Arrays.asList("minecraft:white_wool", "minecraft:red_wool")), outputs("anystate(#wool)", null));
        assertThrows(IllegalArgumentException.class, () -> PatternParser.parse("#no_such_tag", MaskPatternSyntaxTest::resolve));
        Block kept = resolve("dirt");
        assertSame(kept, PatternParser.parse("existing()", MaskPatternSyntaxTest::resolve).apply(null, BlockPos3i.of(0, 0, 0), kept),
            "existing() keeps the block");
    }

    @Test
    void clipboardAndHandForms() {
        assertTrue(PatternParser.parse("clipboard()", MaskPatternSyntaxTest::resolve) instanceof ClipboardPattern);
        assertTrue(PatternParser.parse("clipboard(1,0,-2)", MaskPatternSyntaxTest::resolve) instanceof ClipboardPattern);
        assertTrue(PatternParser.parse("hand()", MaskPatternSyntaxTest::resolve) instanceof HandPattern);
        Block kept = resolve("dirt");
        assertSame(kept, new ClipboardPattern().apply(null, BlockPos3i.of(0, 0, 0), kept), "no context: keeps the block, no NPE");
        assertSame(kept, PatternParser.parse("pos1([half=top])", MaskPatternSyntaxTest::resolve).apply(null, BlockPos3i.of(0, 0, 0), kept));
    }

    @Test
    void handOffhandAndPos1GiveWhatTheyAreBoundToWithStatesOverIt() {
        String player = "11111111-2222-3333-4444-555555555555";
        BlockPos3i first = BlockPos3i.of(5, 6, 7);
        Block stairs = resolve("oak_stairs").withProperty("facing", "north").withProperty("half", "top");
        WorldAccess world = (WorldAccess) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{WorldAccess.class},
            (proxy, method, args) -> method.getName().equals("getBlock") && first.equals(args[0]) ? stairs : null);
        dev.buildpali.api.edit.pattern.PatternContext ctx = SessionPatternContext.of(world, player);
        BlockPos3i at = BlockPos3i.of(0, 0, 0);
        Block kept = resolve("dirt");
        Map<HandPattern.Source, Block> held = new HashMap<>();
        held.put(HandPattern.Source.OFFHAND, resolve("stone"));
        HandPattern.bind(player, held);
        HandPattern.bindCorner(player, first);
        try {
            assertEquals("minecraft:stone", parsePattern("offhand()").apply(ctx, at, kept).getId());
            assertSame(kept, parsePattern("hand()").apply(ctx, at, kept), "an empty hand keeps the block");
            held.put(HandPattern.Source.OFFHAND, resolve("oak_leaves"));
            assertEquals("true", parsePattern("offhand()").apply(ctx, at, kept).getProperties().get("persistent"), "leaves from an item stay");
            assertEquals("false", parsePattern("offhand([persistent=false])").apply(ctx, at, kept).getProperties().get("persistent"));
            Block corner = parsePattern("pos1([facing=east])").apply(ctx, at, kept);
            assertEquals("minecraft:oak_stairs", corner.getId());
            Map<String, String> states = new HashMap<>();
            states.put("facing", "east");
            states.put("half", "top");
            assertEquals(states, corner.getProperties());
        } finally {
            HandPattern.bind(player, Collections.emptyMap());
            HandPattern.bindCorner(player, null);
        }
        assertSame(kept, parsePattern("offhand()").apply(ctx, at, kept));
        assertSame(kept, parsePattern("pos1()").apply(ctx, at, kept), "no corner keeps the block");
        assertTrue(parsePattern("weight(9,stone),pos1()").readDistance() > 0, "the corner is read as it was before the edit");
        assertThrows(dev.buildpali.api.msg.InputException.class, () -> parsePattern("hand(stone)"));
    }

    @Test
    void keepOfATagTakesABlockOfTheTagAndTheStateThatIsThere() {
        Set<String> ids = new HashSet<>();
        Pattern keep = parsePattern("keep(#wool)");
        Block there = resolve("stone").withProperty("axis", "x");
        for (int x = 0; x < 64; x++) {
            Block out = keep.apply(SessionPatternContext.of(null, null), BlockPos3i.of(x, 0, 0), there);
            ids.add(out.getId());
            assertEquals("x", out.getProperties().get("axis"));
        }
        assertEquals(new HashSet<>(Arrays.asList("minecraft:white_wool", "minecraft:red_wool")), ids);
    }

    private static Pattern parsePattern(String text) {
        return PatternParser.parse(text, MaskPatternSyntaxTest::resolve);
    }

    @Test
    void worldEditPatternFormsAreRefusedWithNativeRewrite() {
        for (String legacy : new String[]{"50%stone,50%dirt", "stone:3,dirt:1", "##wool", "##*wool", "*oak_log", "^oak_stairs", "#existing", "##", "#copy", "#clipboard@[1,0,-2]", "$desert"}) {
            dev.buildpali.api.msg.InputException ex = assertThrows(dev.buildpali.api.msg.InputException.class,
                () -> PatternParser.parse(legacy, MaskPatternSyntaxTest::resolve), legacy);
            assertEquals("msg.parse.pattern.worldedit_form", ex.getKey(), legacy);
        }
    }

    /** The game's answers, for a handful of blocks. */
    private static final class FakeGame implements PlatformBlockInfo {
        private final Set<String> blocks = new HashSet<>(Arrays.asList(
            "minecraft:stone", "minecraft:dirt", "minecraft:grass_block", "minecraft:water", "minecraft:poppy",
            "minecraft:oak_stairs", "minecraft:spruce_stairs", "minecraft:white_wool", "minecraft:red_wool",
            "minecraft:oak_log", "minecraft:air"));
        @Override public boolean blockExists(String blockId) { return blocks.contains(blockId); }
        @Override public boolean tagExists(String tagId) { return tagId.equals("minecraft:wool"); }
        @Override public boolean inTag(String blockId, String tagId) { return tagExists(tagId) && blockId.endsWith("_wool"); }
        @Override public List<String> tagBlocks(String tagId) {
            return tagExists(tagId) ? Arrays.asList("minecraft:white_wool", "minecraft:red_wool") : Collections.<String>emptyList();
        }
        @Override public boolean isSolid(String blockId) {
            return !blockId.endsWith(":air") && !blockId.endsWith("water") && !blockId.endsWith("poppy");
        }
        @Override public List<Map<String, String>> allStates(String blockId) {
            List<Map<String, String>> out = new ArrayList<>();
            if (blockId.equals("minecraft:oak_log")) {
                for (String a : new String[]{"x", "y", "z"}) out.add(Collections.singletonMap("axis", a));
            } else if (blockId.equals("minecraft:oak_stairs")) {
                for (String facing : Arrays.asList("north", "south")) {
                    for (String half : Arrays.asList("bottom", "top")) {
                        Map<String, String> state = new HashMap<>();
                        state.put("facing", facing);
                        state.put("half", half);
                        out.add(state);
                    }
                }
            } else {
                out.add(Collections.<String, String>emptyMap());
            }
            return out;
        }
        @Override public boolean biomeExists(String biomeId) { return biomeId.equals("minecraft:desert") || biomeId.equals("minecraft:plains"); }
    }
}
