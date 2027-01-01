package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that the server's clipboard history rows show newest first with their slots and that bad rows are skipped.
 */
@DisplayName("ClipboardHistoryStore: the server's clipboard history")
class ClipboardHistoryStoreTest {

    @AfterEach
    void clear() {
        ClipboardHistoryStore.set(null, -1, null, -1);
    }

    @Test
    @DisplayName("rows oldest first become entries newest first, each keeping its server slot")
    void rowsAreShownNewestFirstWithTheirSlots() {
        ClipboardHistoryStore.set(Arrays.asList(
            "10:00:00\t3\t4\t5\t60",
            "10:05:00\t6\t3\t4\t2",
            "10:09:30\t1\t1\t1\t1"), 1, null, -1);
        var entries = ClipboardHistoryStore.getEntries();
        assertEquals(3, entries.size());
        assertEquals(2, entries.get(0).slot(), "the newest is shown first");
        assertEquals("10:09:30", entries.get(0).formattedTime());
        var middle = entries.get(1);
        assertEquals(1, middle.slot());
        assertTrue(middle.current(), "slot 1 is the clipboard now");
        assertEquals(6, middle.width());
        assertEquals(3, middle.height());
        assertEquals(4, middle.depth());
        assertEquals(2, middle.blockCount());
        assertFalse(entries.get(2).current());
    }

    @Test
    @DisplayName("a row it can't read is left out; nothing is an empty list")
    void badRowsAreSkipped() {
        long before = ClipboardHistoryStore.version();
        ClipboardHistoryStore.set(Arrays.asList("10:00:00\tx\t1\t1\t1", "10:01:00\t2\t2\t2\t8", "short"), 0, null, -1);
        assertEquals(1, ClipboardHistoryStore.getEntries().size());
        assertEquals(1, ClipboardHistoryStore.getEntries().get(0).slot());
        assertTrue(ClipboardHistoryStore.version() > before);
        ClipboardHistoryStore.set(null, -1, null, -1);
        assertTrue(ClipboardHistoryStore.getEntries().isEmpty());
    }

    @Test
    @DisplayName("what others sent keeps its order and sender, and counts from 1 as the command does")
    void receivedRowsKeepTheirSender() {
        ClipboardHistoryStore.set(null, -1, Arrays.asList(
            "10:20:00\t3\t1\t1\t3\tAlex", "10:10:00\t2\t2\t2\t8\tSteve", "10:00:00\t2\t2\t2\t8"), 1);
        var received = ClipboardHistoryStore.getReceived();
        assertEquals(2, received.size(), "a row without its sender is left out");
        assertEquals("Alex", received.get(0).sender());
        assertEquals(1, received.get(0).slot());
        assertFalse(received.get(0).current());
        assertEquals("Steve", received.get(1).sender());
        assertEquals(2, received.get(1).slot());
        assertTrue(received.get(1).current());
        assertTrue(ClipboardHistoryStore.getEntries().isEmpty());
    }
}
