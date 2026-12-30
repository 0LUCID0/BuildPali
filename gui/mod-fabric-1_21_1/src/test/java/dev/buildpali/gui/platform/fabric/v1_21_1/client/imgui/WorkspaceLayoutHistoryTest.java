package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks bounded undo/redo history for workspace layout JSON snapshots, deduplication, and redo clearing.
 */
class WorkspaceLayoutHistoryTest {

    @Test
    void undoRedoRoundTripsAndClearsRedoOnNewEdit() {
        WorkspaceLayoutHistory history = new WorkspaceLayoutHistory(2);
        history.reset("v0");
        assertFalse(history.canUndo());
        assertFalse(history.canRedo());

        assertFalse(history.record("v0"));
        assertTrue(history.record("v1"));
        assertTrue(history.record("v2"));
        assertTrue(history.record("v3")); // evicts v0 because maxSteps == 2

        assertEquals("v2", history.undo());
        assertEquals("v1", history.undo());
        assertNull(history.undo());

        assertEquals("v2", history.redo());
        assertTrue(history.record("v2b"));
        assertFalse(history.canRedo());
        assertEquals("v2", history.undo());
    }
}
