package dev.buildpali.core.platform.fabric.v1_21_1.config;

import dev.buildpali.core.logic.command.alias.AliasStorage;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.logic.command.syntax.FlagDictionary;
import dev.buildpali.core.logic.command.syntax.FlagStorage;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A saved file cut off half way (a crash, a full disk) or emptied: the server starts, and the next save keeps what was in it. */
class BrokenFilesTest {

    private static final String CUT_OFF = "{\"a\": {\"b\": ";

    @TempDir Path dir;

    /** Reads a cut-off file and saves over it: the old content must be beside the new file. */
    private void readsAndSaves(String name, Consumer<Path> load, Consumer<Path> save) throws Exception {
        Path file = dir.resolve(name);
        Files.writeString(file, CUT_OFF);
        load.accept(file);
        save.accept(file);
        assertTrue(Files.exists(file), name + " was not saved again");
        assertEquals(CUT_OFF, Files.readString(dir.resolve(name + ".broken")), name + " lost what was in it");
    }

    @Test
    void flags() throws Exception {
        FlagDictionary flags = new FlagDictionary();
        readsAndSaves("flags.json", f -> FlagStorage.load(f, flags), f -> FlagStorage.save(f, flags));
    }

    @Test
    void aliases() throws Exception {
        CommandAliasRegistry registry = new CommandAliasRegistry();
        readsAndSaves("aliases.json", f -> AliasStorage.load(f, registry), f -> AliasStorage.save(f, registry));
    }

    @Test
    void selections() throws Exception {
        readsAndSaves("selections.json", f -> assertTrue(SelectionStorage.load(f).isEmpty()),
            f -> SelectionStorage.save(f, new HashMap<>()));
    }

    @Test
    void settings() throws Exception {
        BuildPaliConfigLoader loader = new BuildPaliConfigLoader(dir);
        Path file = loader.getConfigPath();
        Files.createDirectories(file.getParent());
        for (String content : new String[]{CUT_OFF, ""}) {
            Files.writeString(file, content);
            BuildPaliConfig read = loader.load();
            assertNotNull(read);
            loader.save(read);
        }
        assertEquals(CUT_OFF, Files.readString(file.resolveSibling(file.getFileName() + ".broken")));
        assertEquals("", Files.readString(file.resolveSibling(file.getFileName() + ".broken2")));
    }
}
