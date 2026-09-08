package dev.buildpali.core.platform.fabric.v1_21_1.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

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

        // Simulate reload from disk
        service.deleteMacro(playerId, macroName);
        assertNull(service.getMacro(playerId, macroName));

        MacroStorage.load(file, service);
        // After load, macro is restored
        assertNotNull(service.getMacro(playerId, macroName));
        assertEquals(3, service.getMacro(playerId, macroName).size());
    }
}