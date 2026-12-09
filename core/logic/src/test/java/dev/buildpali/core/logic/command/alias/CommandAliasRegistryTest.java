package dev.buildpali.core.logic.command.alias;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that a player's own alias overrides a preset alias for that player only, and that preset JSON files load as aliases.
 */
class CommandAliasRegistryTest {

    private CommandAliasRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new CommandAliasRegistry();
    }

    @Test
    void startsWithoutPackAliases() {
        assertTrue(registry.getAllAliasesWithOwners().isEmpty());
    }

    @Test
    void testPlayerCanOverridePresetAlias() {
        PresetAliasLoader.registerIntoRegistry(java.util.Collections.singletonMap("set", "bp edit set"),
            PresetAliasLoader.DEFAULT_PRESET_OWNER, "Presets", registry);
        String p1 = "uuid-player-1";
        assertEquals("bp edit set", registry.resolveAliasForOwner(p1, "set"));

        // Player customizes 'set' to always default to stone
        boolean registered = registry.registerAlias(p1, "Player1", "set", "bp edit set stone");
        assertTrue(registered);

        // p1 gets customized version
        assertEquals("bp edit set stone", registry.resolveAliasForOwner(p1, "set"));

        // Another player still gets the default preset version
        assertEquals("bp edit set", registry.resolveAliasForOwner("uuid-player-2", "set"));
    }

    @Test
    void testPresetAliasLoaderDirectParsing() {
        String json = "{\"fastbrush\": \"bp brush sphere 5\", \"clearsel\": \"bp selection clear\"}";
        Map<String, String> parsed = PresetAliasLoader.loadFromJson(new StringReader(json));

        assertEquals(2, parsed.size());
        assertEquals("bp brush sphere 5", parsed.get("fastbrush"));
        assertEquals("bp selection clear", parsed.get("clearsel"));
    }

    @Test
    void testPresetDirectorySyncAndLoading(@TempDir Path tempDir) throws Exception {
        Path presetDir = tempDir.resolve("presets");
        assertTrue(PresetAliasLoader.loadPresetsFromDirectory(presetDir, null, null, null).isEmpty());
        Files.write(presetDir.resolve("we_compat.json"), "{\"set\":\"bp edit set\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Map<String, String> loaded = PresetAliasLoader.loadPresetsFromDirectory(presetDir, null, null, null);
        assertEquals("bp edit set", loaded.get("set"));
    }
}
