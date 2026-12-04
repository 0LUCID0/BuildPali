package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import java.io.IOException;

/**
 * Pins that recorded and global macros are saved to disk when they change and come back the same after a reload.
 */
class MacroStorageTest {

    @Test
    void testMacroSaveAndLoadRoundtrip(@TempDir Path tmpDir) {
        Path file = tmpDir.resolve("buildpali_macros.json");
        MacroService service = MacroService.getInstance();
        service.initStorage(file);

        String playerId = "test-player-uuid";
        String macroName = "build_tower";

        service.startRecording(playerId, macroName);
        service.recordCommand(playerId, "//pos1");
        service.recordCommand(playerId, "//pos2");
        service.recordCommand(playerId, "//set stone");
        int count = service.stopRecording(playerId);

        assertEquals(3, count);
        assertTrue(Files.exists(file), "Macros file should exist on disk after recording");

        List<String> commands = service.getMacro(playerId, macroName);
        assertNotNull(commands);
        assertEquals(3, commands.size());
        assertEquals("//pos1", commands.get(0));
        assertEquals("//pos2", commands.get(1));
        assertEquals("//set stone", commands.get(2));

        // Test global macro
        service.setGlobal("global_spawn", List.of("//pos1", "//set air"));
        assertTrue(service.listMacros(playerId).contains("[G] global_spawn"));

        // Reload from disk: what was saved comes back. A delete is saved too, so the file as it was
        // before the delete is what gets loaded.
        Path saved = tmpDir.resolve("saved.json");
        try {
            Files.copy(file, saved);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        service.deleteMacro(playerId, macroName);
        assertNull(service.getMacro(playerId, macroName));

        MacroStorage.load(saved, service);
        // After load, macro is restored
        assertNotNull(service.getMacro(playerId, macroName));
        assertEquals(3, service.getMacro(playerId, macroName).size());
    }
}