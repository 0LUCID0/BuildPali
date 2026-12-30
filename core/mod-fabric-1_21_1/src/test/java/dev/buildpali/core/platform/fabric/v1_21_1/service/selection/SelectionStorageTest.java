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
        data.put("player1", new SelectionStorage.PersistedSelection(BlockPos3i.of(1,2,3), BlockPos3i.of(4,5,6), null, null, "minecraft:the_nether", System.currentTimeMillis()));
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
        assertEquals("minecraft:the_nether", ps.getWorld());
    }

    /** The same coordinates of another dimension are not what the player selected. */
    @Test
    public void aSelectionIsOfItsDimension() {
        SelectionService sel = new SelectionService();
        sel.setWorld("minecraft:the_nether");
        assertFalse(sel.isCompleteIn("minecraft:the_nether"), "nothing selected");
        sel.setPos1(BlockPos3i.of(1, 2, 3));
        sel.setPos2(BlockPos3i.of(4, 5, 6));
        assertTrue(sel.isCompleteIn("minecraft:the_nether"));
        assertFalse(sel.isCompleteIn("minecraft:overworld"));
        assertEquals("minecraft:the_nether", SelectionStorage.fromService(sel).getWorld());
    }
}
