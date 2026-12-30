package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import dev.buildpali.core.logic.command.macro.MacroStep;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pins that macros are saved with every change and come back in their order after a restart, steps that are off included. */
class MacroStorageTest {

    private static final String PLAYER = "test-player";

    private static MacroService reopened(Path file) {
        MacroService service = new MacroService();
        service.initStorage(file);
        return service;
    }

    @Test
    void whatIsRecordedAndReorderedComesBack(@TempDir Path dir) {
        Path file = dir.resolve("config/buildpali_macros.json");
        MacroService service = reopened(file);
        service.startRecording(PLAYER, "탑 쌓기");
        for (String line : List.of("/bp edit set stone", "/fill 1 2 3 4 5 6 stone", "edit walls <b>")) {
            assertTrue(service.record(PLAYER, MacroStep.of(line)));
        }
        MacroService.Recording done = service.endRecording(PLAYER);
        assertNull(service.recording(PLAYER));
        assertNull(service.steps(PLAYER, "탑 쌓기"), "ending a recording does not save it by itself");
        assertTrue(service.set(PLAYER, done.name(), done.steps()));
        List<MacroStep> steps = MacroStep.moved(service.steps(PLAYER, "탑 쌓기"), 2, 0);
        steps.set(1, steps.get(1).on(false));
        assertTrue(service.set(PLAYER, "탑 쌓기", steps));

        MacroService later = reopened(file);
        assertEquals(steps, later.steps(PLAYER, "탑 쌓기"));
        assertEquals(List.of("edit walls <b>", "#edit set stone", "run fill 1 2 3 4 5 6 stone"), later.writtenOf(PLAYER).get("탑 쌓기"));
        assertTrue(later.rename(PLAYER, "탑 쌓기", "tower"));
        assertTrue(later.delete(PLAYER, "tower"));
        assertTrue(reopened(file).own(PLAYER).isEmpty(), "a delete is saved too");
    }

    @Test
    void aPlayersOwnMacroStandsBeforeASharedOne(@TempDir Path dir) {
        MacroService service = reopened(dir.resolve("m.json"));
        service.setShared(Map.of("wall", List.of("edit walls stone"), "roof", List.of("edit set oak_slab")));
        assertEquals(Set.of("roof", "wall"), service.shared(PLAYER).keySet());
        service.set(PLAYER, "wall", MacroStep.all(List.of("edit walls dirt")));
        assertEquals("edit walls dirt", service.steps(PLAYER, "wall").get(0).command());
        assertEquals(Set.of("roof"), service.shared(PLAYER).keySet());
        assertFalse(service.rename(PLAYER, "roof", "attic"), "a shared one is not the player's to rename");
        assertFalse(service.delete(PLAYER, "roof"));
    }

    /** A file cut off half way (a crash, a full disk): the next save keeps what was in it. */
    @Test
    void aBrokenFileIsKept(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("m.json");
        Files.writeString(file, "{\"a\": {\"b\": ");
        assertTrue(reopened(file).set(PLAYER, "wall", MacroStep.all(List.of("edit walls stone"))));
        assertEquals("{\"a\": {\"b\": ", Files.readString(dir.resolve("m.json.broken")));
    }

    @Test
    void aMacroHasAnEnd(@TempDir Path dir) {
        MacroService service = reopened(dir.resolve("m.json"));
        MacroStep step = MacroStep.of("edit set stone");
        assertTrue(service.set(PLAYER, "full", Collections.nCopies(MacroService.MAX_STEPS, step)));
        assertFalse(service.set(PLAYER, "full", Collections.nCopies(MacroService.MAX_STEPS + 1, step)));
        assertEquals(MacroService.MAX_STEPS, service.steps(PLAYER, "full").size());
    }
}
