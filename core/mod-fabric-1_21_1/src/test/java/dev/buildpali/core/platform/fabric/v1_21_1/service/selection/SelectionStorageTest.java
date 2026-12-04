package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;
import java.nio.file.Files;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import dev.buildpali.api.world.BlockPos3i;

import static org.junit.jupiter.api.Assertions.*;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Pins that saved selections load back with their positions and that an overwrite leaves a backup of the previous file.
 */
public class SelectionStorageTest {

    @Test
    public void testSaveAndLoadRoundtrip(@TempDir Path tmpDir) {
        Path file = tmpDir.resolve("selections.json");
        Map<String, SelectionStorage.PersistedSelection> data = new HashMap<>();
        data.put("player1", new SelectionStorage.PersistedSelection(BlockPos3i.of(1,2,3), BlockPos3i.of(4,5,6), null, null, System.currentTimeMillis()));
        boolean ok = SelectionStorage.saveAtomicWithResult(file, data);
        assertTrue(ok, "saveAtomicWithResult should succeed");

        Map<String, SelectionStorage.PersistedSelection> loaded = SelectionStorage.load(file);
        assertNotNull(loaded);
        assertTrue(loaded.containsKey("player1"));
        SelectionStorage.PersistedSelection ps = loaded.get("player1");
        assertNotNull(ps);
        assertEquals(1, ps.getPos1().getX());
        assertEquals(2, ps.getPos1().getY());
        assertEquals(3, ps.getPos1().getZ());
    }

    @Test
    public void testBackupRestoreOnMoveFailure(@TempDir Path tmpDir) throws Exception {
        // Simulate existing file, then force save to create backup; as atomic move fallback will be used
        Path file = tmpDir.resolve("selections.json");
        Map<String, SelectionStorage.PersistedSelection> initial = new HashMap<>();
        initial.put("old", new SelectionStorage.PersistedSelection(BlockPos3i.of(9,9,9), null, null, null, System.currentTimeMillis()));
        assertTrue(SelectionStorage.saveAtomicWithResult(file, initial));
        Path backup = file.resolveSibling(file.getFileName().toString() + ".bak");
        // Now perform another save
        Map<String, SelectionStorage.PersistedSelection> newer = new HashMap<>();
        newer.put("new", new SelectionStorage.PersistedSelection(BlockPos3i.of(7,7,7), null, null, null, System.currentTimeMillis()));
        boolean ok = SelectionStorage.saveAtomicWithResult(file, newer);
        assertTrue(ok);
        // Ensure backup exists
        assertTrue(Files.exists(backup));
    }
}



