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
import java.nio.file.Paths;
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
        Files.write(dir.resolve("preset_state.json"), "[]".getBytes(StandardCharsets.UTF_8));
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
    void weCompatExamplePackDecodesAndExpandsWorldEditAliases() throws Exception {
        Path root = Paths.get("").toAbsolutePath();
        Path weCompat = null;
        for (Path cur = root; cur != null; cur = cur.getParent()) {
            Path candidate = cur.resolve("examples").resolve("presets").resolve("we_compat.json");
            if (Files.isRegularFile(candidate)) {
                weCompat = candidate;
                break;
            }
        }
        assertNotNull(weCompat, "examples/presets/we_compat.json must exist above " + root);

        String json = new String(Files.readAllBytes(weCompat), StandardCharsets.UTF_8);
        PresetPack decoded = PresetPackCodec.decode(json, "we_compat");
        assertNotNull(decoded);
        assertEquals("we_compat", decoded.getName());
        assertTrue(decoded.getAliases().size() >= 30, "expected >= 30 aliases in we_compat.json");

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
}
