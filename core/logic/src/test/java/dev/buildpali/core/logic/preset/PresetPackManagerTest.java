package dev.buildpali.core.logic.preset;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.command.alias.AliasArgs;
import dev.buildpali.core.logic.command.alias.AliasTemplate;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.WeightedPattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that preset pack imports refuse silent overwrites, keep enable state across reloads, and read alias export files.
 */
class PresetPackManagerTest {

    @Test
    void builtInShortNamesPackStaysUnderBpAndCanBeDisabledNotRemoved(@TempDir Path dir) throws Exception {
        PresetPackManager m = new PresetPackManager();
        assertTrue(m.addBuiltIn(getClass().getClassLoader(), "presets/short_names.json"));
        m.loadDirectory(dir);
        PresetPack pack = m.getPack("short_names");
        assertNotNull(pack, "the built-in pack loads with the folder");
        assertFalse(pack.isRootCommands(), "short names work only under /bp");
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("sel", "selection");
        expected.put("gen", "generate");
        expected.put("clip", "clipboard");
        expected.put("schem", "schematic");
        expected.put("sys", "system");
        expected.put("nav", "navigate");
        Map<String, String> bpOnly = m.allEnabledAliases(false);
        for (Map.Entry<String, String> e : expected.entrySet()) {
            assertEquals("bp " + e.getValue(), bpOnly.get(e.getKey()), e.getKey());
        }
        assertTrue(m.allEnabledAliases(true).isEmpty(), "no top-level aliases by default");
        Map<String, String> words = m.allEnabledWords();
        assertEquals("up", words.get("u"), "short keyword words come from the pack, not the keyword enums");
        assertEquals("north", words.get("n"));
        assertEquals("division", words.get("div"));
        assertEquals("voronoi", words.get("worley"));
        assertEquals(words, PresetPackCodec.decode(PresetPackCodec.encode(pack), null).getWords(),
            "word aliases survive export and import");

        assertFalse(m.removePack("short_names"), "a built-in pack is not removed");
        assertTrue(m.setEnabled("short_names", false));
        m.loadDirectory(dir);
        assertTrue(m.allEnabledAliases(false).isEmpty(), "disabling survives a reload");
        assertTrue(m.allEnabledWords().isEmpty(), "a disabled pack's word aliases go with it");

        // a folder file of the same name replaces the built-in one
        Files.write(dir.resolve("short_names.json"),
            "{\"buildpali_presets\": 1, \"name\": \"short_names\", \"aliases\": {\"g\": \"bp generate $...\"}}"
                .getBytes(StandardCharsets.UTF_8));
        m.setEnabled("short_names", true);
        m.loadDirectory(dir);
        assertFalse(m.isBuiltIn("short_names"));
        assertEquals("bp generate $...", m.allEnabledAliases(true).get("g"));
        assertTrue(m.removePack("short_names"));
    }

    @Test
    void stateFileCannotBeUsedAsPackName(@TempDir Path dir) {
        PresetPackManager manager = new PresetPackManager();
        manager.loadDirectory(dir);
        assertFalse(manager.importPack(new PresetPack("Preset.State", ""), true).imported);
        assertNull(manager.getPack("preset_state"));
    }

    @Test
    void conflictingPatternsUseTheListedValue(@TempDir Path dir) {
        PresetPackManager manager = new PresetPackManager();
        manager.loadDirectory(dir);
        PresetPack first = new PresetPack("a", "");
        first.getPatterns().put("Wall", "stone");
        PresetPack second = new PresetPack("b", "");
        second.getPatterns().put("wall", "brick");
        assertTrue(manager.importPack(first, false).imported);
        assertTrue(manager.importPack(second, true).imported);
        assertEquals("brick", manager.resolvePatternOrMask("WALL"));
        manager.loadDirectory(dir);
        assertEquals(manager.allEnabledPatterns().get("wall"), manager.resolvePatternOrMask("Wall"));
    }

    @Test
    void codecRoundTripPreservesAllSectionsAndLegacyFormats() {
        PresetPack pack = new PresetPack("builder_pack", "Test pack");
        pack.getPatterns().put("myWall", "stone:3, dirt:1");
        pack.getMasks().put("floorMask", "air & above(stone)");
        Map<String, String> wave = new LinkedHashMap<>();
        wave.put("x", "x");
        wave.put("y", "y + sin(x*0.3)");
        wave.put("z", "z");
        pack.getDeform().put("wave", wave);
        pack.getAliases().put("fw", "'/bp edit fill $pat' pat=pattern(default=$myWall)");
        pack.getMacros().put("stair_prep", Arrays.asList("/bp selection expand 1 y", "/bp edit walls stone"));

        String json = PresetPackCodec.encode(pack);
        PresetPack decoded = PresetPackCodec.decode(json, "fallback");
        assertNotNull(decoded);
        assertEquals("builder_pack", decoded.getName());
        assertEquals("stone:3, dirt:1", decoded.getPatterns().get("myWall"));
        assertEquals("air & above(stone)", decoded.getMasks().get("floorMask"));
        assertEquals("y + sin(x*0.3)", decoded.getDeform().get("wave").get("y"));
        assertEquals("'/bp edit fill $pat' pat=pattern(default=$myWall)", decoded.getAliases().get("fw"));
        assertEquals(2, decoded.getMacros().get("stair_prep").size());

        // Legacy buildpali_aliases: 1 format
        PresetPack legacyAlias = PresetPackCodec.decode("{\"buildpali_aliases\":1,\"aliases\":{\"w\":\"/bp edit walls\"}}", "legacy");
        assertNotNull(legacyAlias);
        assertEquals("/bp edit walls", legacyAlias.getAliases().get("w"));

        // Flat legacy map (e.g. we_compat.json)
        PresetPack flat = PresetPackCodec.decode("{\"pos1\":\"/bp selection pos1\",\"pos2\":\"/bp selection pos2\"}", "we_compat");
        assertNotNull(flat);
        assertEquals("we_compat", flat.getName());
        assertEquals("/bp selection pos1", flat.getAliases().get("pos1"));
    }

    @Test
    void conflictDetectionAndEnableDisablePersistence(@TempDir Path dir) throws Exception {
        PresetPackManager mgr = new PresetPackManager();
        mgr.loadDirectory(dir);

        PresetPack first = new PresetPack("pack_a", "");
        first.getPatterns().put("wallMix", "weight(3,stone),dirt");
        first.getAliases().put("wa", "/bp edit fill $wallMix");
        PresetPackManager.ImportResult r1 = mgr.importPack(first, false);
        assertTrue(r1.imported);
        assertFalse(r1.hasConflicts);
        assertTrue(Files.isRegularFile(dir.resolve("pack_a.json")));
        assertEquals("weight(3,stone),dirt", mgr.resolvePatternOrMask("wallmix"));

        // Overlapping pattern name without overwrite -> must fail cleanly without overwriting
        PresetPack conflicting = new PresetPack("pack_b", "");
        conflicting.getPatterns().put("wallMix", "oak_planks");
        PresetPackManager.ImportResult r2 = mgr.importPack(conflicting, false);
        assertFalse(r2.imported);
        assertTrue(r2.hasConflicts);
        assertTrue(r2.conflicts.contains("pattern:wallMix"));
        assertEquals("weight(3,stone),dirt", mgr.resolvePatternOrMask("wallMix"));

        // Overwrite same pack name
        PresetPack updated = new PresetPack("pack_a", "Updated");
        updated.getPatterns().put("wallMix", "weight(2,cobblestone),stone");
        PresetPackManager.ImportResult r3 = mgr.importPack(updated, true);
        assertTrue(r3.imported);
        assertEquals("weight(2,cobblestone),stone", mgr.resolvePatternOrMask("wallMix"));

        // Disable pack -> pattern stops resolving, persisted across directory reload
        assertTrue(mgr.setEnabled("pack_a", false));
        assertFalse(mgr.isEnabled("pack_a"));
        assertNull(mgr.resolvePatternOrMask("wallMix"));

        PresetPackManager reloaded = new PresetPackManager();
        reloaded.loadDirectory(dir);
        assertFalse(reloaded.isEnabled("pack_a"));
        assertNull(reloaded.resolvePatternOrMask("wallMix"));

        // Clean legacy JSON write check (Java 8 compatible)
        Files.write(dir.resolve("preset_state.json"), "{}".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void patternParserSupportsNativeWeightSyntax() {
        PatternParser.BlockResolver resolver = name -> new SimpleBlock(name.startsWith("minecraft:") ? name : "minecraft:" + name);

        Pattern p = PatternParser.parse("weight(3,stone), minecraft:dirt", resolver);
        assertTrue(p instanceof WeightedPattern);
        assertEquals("weight(3,minecraft:stone),minecraft:dirt", p.toString());

        Pattern single = PatternParser.parse("weight(4,minecraft:oak_stairs[facing=north])", resolver);
        assertNotNull(single);

        Pattern plainNamespaced = PatternParser.parse("minecraft:stone", resolver);
        assertNotNull(plainNamespaced);
        assertEquals("minecraft:stone", plainNamespaced.apply(null, BlockPos3i.of(0, 0, 0), null).getId());

        dev.buildpali.api.msg.InputException legacy = assertThrows(dev.buildpali.api.msg.InputException.class,
            () -> PatternParser.parse("stone:3, minecraft:dirt:1", resolver));
        assertEquals("msg.parse.pattern.worldedit_form", legacy.getKey());
    }

    @Test
    void examplePacksUseTheFormTheCommandsTake() throws Exception {
        PatternParser.BlockResolver resolver = name -> new SimpleBlock(name.startsWith("minecraft:") ? name : "minecraft:" + name);
        int read = 0;
        try (java.nio.file.DirectoryStream<Path> files = Files.newDirectoryStream(
            java.nio.file.Paths.get("../../examples/presets"), "*.json")) {
            for (Path file : files) {
                PresetPack pack = PresetPackCodec.decode(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), null);
                for (Map.Entry<String, String> e : pack.getPatterns().entrySet()) {
                    assertDoesNotThrow(() -> PatternParser.parse(e.getValue(), resolver), file.getFileName() + " " + e.getKey());
                    read++;
                }
            }
        }
        assertTrue(read > 0, "no example pattern was read");
    }

    @Test
    void weCompatPackDecodesAndExpandsWorldEditAliases() throws Exception {
        PresetPackManager builtIn = new PresetPackManager();
        assertTrue(builtIn.addBuiltIn(getClass().getClassLoader(), "presets/we_compat.json"));
        PresetPack decoded = builtIn.getPack("we_compat");
        assertNotNull(decoded);
        assertEquals("we_compat", decoded.getName());
        assertTrue(decoded.getAliases().size() >= 30, "expected >= 30 aliases in we_compat");

        assertEquals("'bp edit set $pattern $...' pattern=wepattern", decoded.getAliases().get("set"));
        assertEquals("'bp edit replace $from $to' from=wemask(default=!air) to=wepattern", decoded.getAliases().get("replace"));
        assertEquals("'bp mask set $mask' mask=wemask(default=none)", decoded.getAliases().get("gmask"));

        for (Map.Entry<String, String> entry : decoded.getAliases().entrySet()) {
            assertDoesNotThrow(() -> AliasTemplate.parse(entry.getValue()), entry.getKey());
        }
        // WorldEdit's order is not always the command's: /replacenear <size> <from> <to>
        assertEquals("bp near replace stone glass 5",
            AliasArgs.apply("/replacenear", decoded.getAliases().get("replacenear"), "5 stone glass", AliasArgs.PLAIN).command);
        assertEquals("/forestgen <size:integer> [type:word=tree] [density:number=5]",
            AliasArgs.usage("/forestgen", decoded.getAliases().get("forestgen")));
        assertEquals("bp edit deform", AliasArgs.apply("/deform", decoded.getAliases().get("deform"), "", AliasArgs.PLAIN).command);

        // WorldEdit's percentages and its /forestgen [size] [type] [density] order
        String[][] nature = {
            {"forestgen", "10 oak 30", "bp near forest oak 10 0.3"}, {"forestgen", "10", "bp near forest tree 10 0.05"},
            {"pumpkins", "", "bp near pumpkins 10 0.02"}, {"forest", "oak", "bp edit forest oak 0.05"},
            {"flora", "20", "bp edit flora 0.2"}};
        for (String[] n : nature) {
            assertEquals(n[2], AliasArgs.apply("/" + n[0], decoded.getAliases().get(n[0]), n[1], AliasArgs.PLAIN).command);
        }

        // optional first arguments (//stack [count] [offset]) and the hollow shapes WorldEdit names apart
        String[][] forms = {
            {"stack", "", "bp edit stack 1"}, {"stack", "3", "bp edit stack 3"}, {"stack", "up", "bp edit stack 1 up"},
            {"stack", "3 up -a", "bp edit stack 3 up -a"}, {"move", "north", "bp edit move 1 north"},
            {"cyl", "stone 5", "bp generate cylinder stone 5 1"}, {"cyl", "stone 5 -h", "bp generate cylinder stone 5 1 -h"},
            {"hcyl", "stone 5 8", "bp generate cylinder stone 5 8 hollow=true"},
            {"hsphere", "stone 5", "bp generate sphere stone 5 hollow=true"},
            {"hpyramid", "stone 5", "bp generate pyramid stone 5 hollow=true"}};
        for (String[] f : forms) {
            assertEquals(f[2], AliasArgs.apply("/" + f[0], decoded.getAliases().get(f[0]), f[1], AliasArgs.PLAIN).command, f[0] + " " + f[1]);
        }

        // Verify WorldEdit pattern/mask/rest conversions through AliasArgs.apply
        AliasArgs.Result setRes = AliasArgs.apply("/set", decoded.getAliases().get("set"), "50%stone,50%dirt", AliasArgs.PLAIN);
        assertTrue(setRes.ok(), "set failed: " + setRes.errorKey);
        assertEquals("bp edit set weight(50,stone),weight(50,dirt)", setRes.command);

        AliasArgs.Result setRestRes = AliasArgs.apply("/set", decoded.getAliases().get("set"), "100%stone -a", AliasArgs.PLAIN);
        assertTrue(setRestRes.ok(), "set with rest failed: " + setRestRes.errorKey);
        assertEquals("bp edit set weight(100,stone) -a", setRestRes.command);

        AliasArgs.Result gmaskSet = AliasArgs.apply("/gmask", decoded.getAliases().get("gmask"), ">stone", AliasArgs.PLAIN);
        assertTrue(gmaskSet.ok(), "gmask >stone failed: " + gmaskSet.errorKey);
        assertEquals("bp mask set above(stone)", gmaskSet.command);

        AliasArgs.Result gmaskDefault = AliasArgs.apply("/gmask", decoded.getAliases().get("gmask"), "", AliasArgs.PLAIN);
        assertTrue(gmaskDefault.ok(), "gmask default failed: " + gmaskDefault.errorKey);
        assertEquals("bp mask set none", gmaskDefault.command);

        AliasArgs.Result replaceRes = AliasArgs.apply("/replace", decoded.getAliases().get("replace"), ">stone 50%gold_block,50%iron_block", AliasArgs.PLAIN);
        assertTrue(replaceRes.ok(), "replace failed: " + replaceRes.errorKey);
        assertEquals("bp edit replace above(stone) weight(50,gold_block),weight(50,iron_block)", replaceRes.command);
    }

    @Test
    void weCompatStartsOnAndStepsAsideForWorldEditUnlessSwitchedOn(@TempDir Path dir) {
        PresetPackManager alone = weCompat(dir, false);
        assertTrue(alone.isEnabled("we_compat"), "on from the start");
        assertEquals("", alone.offBecauseOf("we_compat"));
        assertTrue(alone.allEnabledAliases(true).containsKey("set"), "as top-level commands");

        PresetPackManager beside = weCompat(dir, true);
        assertFalse(beside.isEnabled("we_compat"), "WorldEdit's own commands run");
        assertEquals("worldedit", beside.offBecauseOf("we_compat"));
        assertFalse(beside.allEnabledAliases(true).containsKey("set"));

        assertTrue(beside.setEnabled("we_compat", true));
        assertTrue(weCompat(dir, true).isEnabled("we_compat"), "switched on by hand: kept, also after a restart");
        assertTrue(beside.setEnabled("we_compat", false));
        assertFalse(weCompat(dir, false).isEnabled("we_compat"), "switched off by hand: off without WorldEdit too");
        assertEquals("", beside.offBecauseOf("we_compat"), "off by hand, not because of WorldEdit");
        assertEquals("worldedit", PresetPackCodec.decode(PresetPackCodec.encode(beside.getPack("we_compat")), null).getOffWithMod(),
            "survives export and import");
    }

    private PresetPackManager weCompat(Path dir, boolean worldEdit) {
        PresetPackManager m = new PresetPackManager();
        m.setModLoaded(id -> worldEdit && id.equals("worldedit"));
        assertTrue(m.addBuiltIn(getClass().getClassLoader(), "presets/we_compat.json"));
        m.loadDirectory(dir);
        return m;
    }

    /** What WorldEdit and FAWE users type most, with the flags both share, and the /bp line each one runs. */
    @Test
    void theCommonWorldEditLinesRunTheirBpCommand(@TempDir Path dir) {
        Map<String, String> aliases = weCompat(dir, false).allEnabledAliases(true);
        String[][] lines = {
            {"wand", "", "bp tool give selection"}, {"pos1", "", "bp selection pos1 me"},
            {"pos1", "10,64,-3", "bp selection pos1 10 64 -3"}, {"pos2", "~ ~1 ~-2.5", "bp selection pos2 ~ ~1 ~-2.5"}, {"pos2", "aim", "bp selection pos2 aim"},
            {"hpos2", "", "bp selection pos2 aim"},
            {"expand", "10 up", "bp selection expand 10 up"}, {"contract", "5 down", "bp selection contract 5 down"},
            {"shift", "3 north", "bp selection shift 3 north"}, {"size", "", "bp selection info"},
            {"count", "stone", "bp selection count stone"}, {"distr", "", "bp selection distribution"},
            {"set", "stone,dirt", "bp edit set stone,dirt"}, {"replace", "stone", "bp edit replace !air stone"},
            {"replace", "stone,dirt glass", "bp edit replace stone|dirt glass"},
            {"walls", "stone", "bp edit walls stone"}, {"faces", "stone", "bp edit faces stone"},
            {"overlay", "grass_block", "bp edit overlay grass_block"}, {"smooth", "4", "bp edit smooth 4"},
            {"move", "5 up -sa", "bp edit move 5 up -sa"}, {"stack", "3 north -ae", "bp edit stack 3 north -ae"},
            {"copy", "-eb", "bp clipboard copy -eb"}, {"cut", "", "bp clipboard cut"}, {"copy", "", "bp clipboard copy"},
            {"copy", "-bem stone,dirt", "bp clipboard copy -be mask=stone|dirt"}, {"lazycopy", "-m #existing", "bp clipboard copy lazy=true mask=notair()"},
            {"cut", "35:14 -e", "bp clipboard cut fill=red_wool -e"}, {"paste", "-aevb -m !air", "bp clipboard paste -ab mask=!air"},
            {"paste", "-no", "bp clipboard paste -o selectonly=true"}, {"paste", "-e", "bp clipboard paste"},
            {"expand", "vert", "bp selection expand max vertical"}, {"expand", "", "bp selection expand"},
            {"sel", "", "bp selection clear"}, {"sel", "cyl", "bp selection wand mode cylinder"}, {"sel", "convex", "bp selection lasso3d"},
            {"curve", "-h 35:14 2", "bp generate path line red_wool 0.5 2 -h"}, {"curve", "stone", "bp generate path line stone"},
            {"tool", "repl 35:14", "bp tool bind replace red_wool"}, {"tool", "none", "bp tool unbind"}, {"tool", "farwand", "bp tool bind selection"},
            {"tool", "lrbuild 1 35", "bp tool bind longrangebuild stone white_wool"}, {"tool", "stacker 5 1,3", "bp tool bind stacker 5 stone|dirt"},
            {"tool", "floodfill 1 5", "bp tool bind flood stone 5"}, {"flood", "1 5", "bp tool bind flood stone 5"}, {"repl", "35:14", "bp tool bind replace red_wool"},
            {"lrbuild", "", "bp tool bind longrangebuild"}, {"stacker", "5 1,3", "bp tool bind stacker 5 stone|dirt"},
            {"br", "s 35:14 5", "bp tool brush sphere red_wool 5"}, {"brush", "cyl -h 1,35:14 5 3", "bp tool brush cylinder stone,red_wool 5 3 -h"},
            {"br", "grav 5", "bp tool brush gravity 5"}, {"br", "kill 10", "bp tool brush removemobs 10"}, {"br", "splat 1 5", "bp tool brush scatter stone 5 0.5 cells=all edge=5"},
            {"set", "slot5", "bp edit set slot(5)"}, {"set", "=x%16", "bp edit set expr(x%16)"}, {"replace", "#clipboard air", "bp edit replace clipboard() air"},
            {"paste", "-a", "bp clipboard paste -a"}, {"rotate", "90", "bp clipboard rotate 90"},
            {"undo", "5", "bp history undo 5"}, {"redo", "", "bp history redo"},
            {"sphere", "stone 5", "bp generate sphere stone 5"}, {"cyl", "stone 5 10", "bp generate cylinder stone 5 10"},
            {"brush", "sphere stone 5", "bp tool brush sphere stone 5"}, {"br", "smooth 5", "bp tool brush smooth 5"},
            {"brush", "", "bp tool brush"}, {"brush", "sphere chest{Lock:\"a b\"} 5", "bp tool brush sphere chest{Lock:\"a b\"} 5"},
            {"brush", "butcher 10", "bp tool brush removemobs 10"}, {"br", "Dilate 5", "bp tool brush fillgaps 5"},
            {"brush", "splatter stone 5", "bp tool brush scatter stone 5 0.5 cells=all edge=5"},
            {"br", "splatter stone,dirt 8 0.7", "bp tool brush scatter stone,dirt 8 0.7 cells=all edge=8"}, {"brush", "splatter stone", "bp tool brush scatter stone"},
            {"brush", "populateschematic 8 4 6", "bp tool brush scatterclipboard 8 4 6"},
            {"none", "", "bp tool unbind"}, {"drain", "10", "bp near drain 10"}, {"butcher", "20", "bp near remove mobs 20"},
            {"schem", "load house", "bp schematic load house"}, {"schem", "save house", "bp schematic save house"},
            {"up", "10", "bp navigate up 10"}, {"thru", "", "bp navigate through"}, {"restore", "first", "bp history snapshot restore first"}};
        for (String[] l : lines) {
            assertNotNull(aliases.get(l[0]), l[0] + " is in the pack");
            assertEquals(l[2], AliasArgs.apply("/" + l[0], aliases.get(l[0]), l[1], AliasArgs.PLAIN).command, l[0] + " " + l[1]);
        }
    }
}
