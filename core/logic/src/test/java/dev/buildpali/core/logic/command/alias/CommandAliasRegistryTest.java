package dev.buildpali.core.logic.command.alias;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CommandAliasRegistryTest {

    private CommandAliasRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new CommandAliasRegistry();
    }

    @Test
    void testPresetsLoadedFromResourceByDefault() {
        // Selection
        assertTrue(registry.hasAlias("wand"));
        assertTrue(registry.hasAlias("pos1"));
        assertTrue(registry.hasAlias("pos2"));
        assertTrue(registry.hasAlias("expand"));

        // Edit
        assertTrue(registry.hasAlias("set"));
        assertTrue(registry.hasAlias("replace"));
        assertTrue(registry.hasAlias("walls"));

        // Shapes
        assertTrue(registry.hasAlias("sphere"));
        assertTrue(registry.hasAlias("cyl"));

        // Clipboard & History
        assertTrue(registry.hasAlias("copy"));
        assertTrue(registry.hasAlias("paste"));
        assertTrue(registry.hasAlias("undo"));
        assertTrue(registry.hasAlias("redo"));

        assertEquals("bp edit set", registry.resolveAlias("set"));
        assertEquals("bp sel wand", registry.resolveAlias("wand"));
        assertEquals("bp history undo", registry.resolveAlias("undo"));
    }

    @Test
    void testPlayerCanOverridePresetAlias() {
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
        String json = "{\"fastbrush\": \"bp brush sphere 5\", \"clearsel\": \"bp sel clear\"}";
        Map<String, String> parsed = PresetAliasLoader.loadFromJson(new StringReader(json));

        assertEquals(2, parsed.size());
        assertEquals("bp brush sphere 5", parsed.get("fastbrush"));
        assertEquals("bp sel clear", parsed.get("clearsel"));
    }

    @Test
    void testPresetDirectorySyncAndLoading(@TempDir Path tempDir) throws Exception {
        Path presetDir = tempDir.resolve("presets");
        Map<String, String> loaded = PresetAliasLoader.loadPresetsFromDirectory(
            presetDir,
            getClass().getClassLoader(),
            "presets/we_compat.json",
            "we_compat.json"
        );

        assertNotNull(loaded);
        assertTrue(loaded.size() >= 40);
        assertTrue(Files.exists(presetDir.resolve("we_compat.json")));
        assertEquals("bp edit set", loaded.get("set"));
    }
}