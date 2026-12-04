package dev.buildpali.core.logic.preset;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.WeightedPattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that preset pack imports refuse silent overwrites, keep enable state across reloads, and read legacy alias files.
 */
class PresetPackManagerTest {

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
        pack.getAliases().put("fw", "/bp edit fill {pat:pattern=$myWall}");
        pack.getMacros().put("stair_prep", Arrays.asList("/bp sel expand 1 y", "/bp edit walls stone"));

        String json = PresetPackCodec.encode(pack);
        PresetPack decoded = PresetPackCodec.decode(json, "fallback");
        assertNotNull(decoded);
        assertEquals("builder_pack", decoded.getName());
        assertEquals("stone:3, dirt:1", decoded.getPatterns().get("myWall"));
        assertEquals("air & above(stone)", decoded.getMasks().get("floorMask"));
        assertEquals("y + sin(x*0.3)", decoded.getDeform().get("wave").get("y"));
        assertEquals("/bp edit fill {pat:pattern=$myWall}", decoded.getAliases().get("fw"));
        assertEquals(2, decoded.getMacros().get("stair_prep").size());

        // Legacy buildpali_aliases: 1 format
        PresetPack legacyAlias = PresetPackCodec.decode("{\"buildpali_aliases\":1,\"aliases\":{\"w\":\"/bp edit walls\"}}", "legacy");
        assertNotNull(legacyAlias);
        assertEquals("/bp edit walls", legacyAlias.getAliases().get("w"));

        // Flat legacy map (e.g. we_compat.json)
        PresetPack flat = PresetPackCodec.decode("{\"pos1\":\"/bp sel pos1\",\"pos2\":\"/bp sel pos2\"}", "we_compat");
        assertNotNull(flat);
        assertEquals("we_compat", flat.getName());
        assertEquals("/bp sel pos1", flat.getAliases().get("pos1"));
    }

    @Test
    void conflictDetectionAndEnableDisablePersistence(@TempDir Path dir) throws Exception {
        PresetPackManager mgr = new PresetPackManager();
        mgr.loadDirectory(dir);

        PresetPack first = new PresetPack("pack_a", "");
        first.getPatterns().put("wallMix", "stone:3, dirt:1");
        first.getAliases().put("wa", "/bp edit fill $wallMix");
        PresetPackManager.ImportResult r1 = mgr.importPack(first, false);
        assertTrue(r1.imported);
        assertFalse(r1.hasConflicts);
        assertTrue(Files.isRegularFile(dir.resolve("pack_a.json")));
        assertEquals("stone:3, dirt:1", mgr.resolvePatternOrMask("wallmix"));

        // Overlapping pattern name without overwrite -> must fail cleanly without overwriting
        PresetPack conflicting = new PresetPack("pack_b", "");
        conflicting.getPatterns().put("wallMix", "oak_planks");
        PresetPackManager.ImportResult r2 = mgr.importPack(conflicting, false);
        assertFalse(r2.imported);
        assertTrue(r2.hasConflicts);
        assertTrue(r2.conflicts.contains("pattern:wallMix"));
        assertEquals("stone:3, dirt:1", mgr.resolvePatternOrMask("wallMix"));

        // Overwrite same pack name
        PresetPack updated = new PresetPack("pack_a", "Updated");
        updated.getPatterns().put("wallMix", "cobblestone:2, stone:1");
        PresetPackManager.ImportResult r3 = mgr.importPack(updated, true);
        assertTrue(r3.imported);
        assertEquals("cobblestone:2, stone:1", mgr.resolvePatternOrMask("wallMix"));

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
    void patternParserSupportsCanonicalRatioSyntax() {
        PatternParser.BlockResolver resolver = name -> new SimpleBlock(name.startsWith("minecraft:") ? name : "minecraft:" + name);

        Pattern p = PatternParser.parse("stone:3, minecraft:dirt:1", resolver);
        assertTrue(p instanceof WeightedPattern);

        Pattern single = PatternParser.parse("minecraft:oak_stairs[facing=north]:4", resolver);
        assertNotNull(single);

        Pattern plainNamespaced = PatternParser.parse("minecraft:stone", resolver);
        assertNotNull(plainNamespaced);
        assertEquals("minecraft:stone", plainNamespaced.apply(null, BlockPos3i.of(0, 0, 0), null).getId());
    }
}
