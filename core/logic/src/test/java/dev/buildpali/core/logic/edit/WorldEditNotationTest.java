package dev.buildpali.core.logic.edit;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.WorldEditMasks;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.WorldEditPatterns;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pattern and mask forms the public WorldEdit and FastAsyncWorldEdit guides list, as BuildPali's aliases take them:
 * each gives the native form next to it, and that form is one the native parser reads.
 */
class WorldEditNotationTest {

    private static final String[][] PATTERNS = {
        {"stone", "stone"},
        {"stone,dirt", "stone,dirt"},
        {"20%stone,80%dirt", "weight(20,stone),weight(80,dirt)"},
        {"oak_stairs[facing=north]", "oak_stairs[facing=north]"},
        {"hand", "hand()"},
        {"offhand", "offhand()"},
        {"pos1", "pos1()"},
        {"hand[facing=east]", "hand([facing=east])"},
        {"pos1[half=top,facing=east]", "pos1([half=top,facing=east])"},
        {"#clipboard", "clipboard()"},
        {"##wool", "#wool"},
        {"##*wool", "anystate(#wool)"},
        {"*oak_log", "anystate(oak_log)"},
        {"^oak_stairs", "keep(oak_stairs)"},
        {"^##wool", "keep(#wool)"},
        {"^[facing=east]", "keep([facing=east])"},
        {"red", "red_wool"},
        {"50%red,50%light_blue", "weight(50,red_wool),weight(50,light_blue_wool)"},
        {"oak_sign|Hello|World", "sign(oak_sign,'Hello','World')"},
        {"oak_sign[rotation=8]|It's $5", "sign(oak_sign[rotation=8],'It''s $$5')"},
        {"player_head|dinnerbone", "nbt(player_head,'{profile:{name:\"dinnerbone\"}}')"},
        {"spawner|squid", "nbt(spawner,'{SpawnData:{entity:{id:\"minecraft:squid\"}}}')"},
        {"20%spawner|pig,stone", "weight(20,nbt(spawner,'{SpawnData:{entity:{id:\"minecraft:pig\"}}}')),stone"},
        {"#color[255][0][0]", "color(255,0,0)"},
        {"#offset[stone][3]", "offset(3,3,3,stone)"},
        {"#offset[stone][0][-1][0]", "offset(0,-1,0,stone)"},
        {"#simplex[10][stone,dirt]", "noise(simplex,stone,dirt,size=10)"},
        {"#linear[stone,dirt]", "cycle(stone,dirt)"},
        {"35:14", "red_wool"},
        {"35", "white_wool"},
        {"1,3", "stone,dirt"},
        {"50%35:14,50%1", "weight(50,red_wool),weight(50,stone)"},
        {"53:2", "oak_stairs[half=bottom,shape=straight,facing=south]"},
        {"=x%16", "expr(x%16)"},
        {"slot5", "slot(5)"},
        {"slot5[facing=east]", "slot(5,[facing=east])"},
        {"#anglecolor", "anglecolor()"},
        {"#anglecolor[4]", "anglecolor(4)"},
        {"#spread[#existing][1]", "spread(1,1,1,same())"},
    };

    private static final String[][] MASKS = {
        {"stone,dirt", "stone|dirt"},
        {"!stone", "!stone"},
        {"![stone,dirt]", "!(stone|dirt)"},
        {">[stone]", "above(stone)"},
        {">stone", "above(stone)"},
        {"<[air]", "below(air)"},
        {"$desert", "biome(desert)"},
        {"$[desert]", "biome(desert)"},
        {"%50", "chance(percent(50))"},
        {"%[50]", "chance(percent(50))"},
        {"#fullcube", "fullcube()"},
        {"#solid", "solid()"},
        {"#existing", "notair()"},
        {"##wool", "#wool"},
        {"~[stone][2][4]", "touching(stone,2..4)"},
        {"|[air][1][2]", "beside(air,1..2)"},
        {"stone |[air][1][2]", "stone&beside(air,1..2)"},
        {"/[0d][45d]", "angle(0..45)"},
        {"\\[0d][45d]", "angle(0..45)"},
        {"[facing=north]", "[facing=north]"},
        {"![facing=north]", "![facing=north]"},
        {"#clipboard", "clipboard()"},
        {"#copy", "clipboard()"},
        {"35:14", "red_wool"},
        {"!35:14,1", "!(red_wool|stone)"},
        {"53", "oak_stairs"},
    };

    @BeforeEach
    void game() {
        PlatformBlockInfo.install(new PlatformBlockInfo() {
            @Override public boolean blockExists(String id) { return true; }
            @Override public boolean tagExists(String id) { return "minecraft:wool".equals(id); }
            @Override public boolean inTag(String id, String tag) { return id.endsWith("_wool"); }
            @Override public List<String> tagBlocks(String tag) { return Arrays.asList("minecraft:white_wool", "minecraft:red_wool"); }
            @Override public boolean isSolid(String id) { return true; }
            @Override public List<Map<String, String>> allStates(String id) { return Collections.singletonList(Collections.emptyMap()); }
            @Override public boolean biomeExists(String id) { return true; }
        });
    }

    @AfterEach
    void noGame() {
        PlatformBlockInfo.install(null);
    }

    private static void parsePattern(String text) {
        PatternParser.parse(text, name -> new SimpleBlock(name.contains(":") ? name : "minecraft:" + name));
    }

    @Test
    void everyListedPatternBecomesANativeOne() {
        for (String[] row : PATTERNS) {
            assertEquals(row[1], WorldEditPatterns.convert(row[0]), row[0]);
            parsePattern(row[1]);
        }
    }

    @Test
    void everyListedMaskBecomesANativeOne() {
        for (String[] row : MASKS) {
            assertEquals(row[1], WorldEditMasks.convert(row[0]), row[0]);
            MaskParser.parse(row[1]);
        }
    }

    @Test
    void invalidNumbersNeverBecomeWeightedBlocksOrNegatedUnknownMasks() {
        for (String number : new String[]{"0:99", "0:1", "0:999", "0:1.0", "0:0:2", "9999"}) {
            for (String pattern : new String[]{number, "stone," + number, "50%" + number}) {
                InputException error = assertThrows(InputException.class, () -> WorldEditPatterns.convert(pattern), pattern);
                assertTrue(Arrays.asList(error.getArgs()).contains(number));
            }
            InputException error = assertThrows(InputException.class, () -> WorldEditMasks.convert("!" + number));
            assertTrue(Arrays.asList(error.getArgs()).contains(number));
        }
        assertEquals("weight(2,stone)", WorldEditPatterns.convert("stone:2"));
    }

    /** /bp itself takes one spelling: it refuses these and names the block. */
    @Test
    void theCommandRefusesNumbersAndNamesTheBlock() {
        for (String typed : new String[]{"35:14", "35", "slot5", "=x%16", "stone,35:14"}) {
            InputException e = assertThrows(InputException.class, () -> parsePattern(typed), typed);
            assertTrue(Arrays.asList(e.getArgs()).contains(WorldEditPatterns.convert(typed)), typed + ": " + Arrays.asList(e.getArgs()));
        }
    }

    /** FROM_WORLDEDIT lists these with the reason: refusing is right, building something else would not be. */
    @Test
    void whatIsNotTakenIsRefused() {
        for (String pattern : new String[]{"#fullcopy", "slot36"}) {
            assertThrows(InputException.class, () -> parsePattern(WorldEditPatterns.convert(pattern)), pattern);
        }
    }
}
