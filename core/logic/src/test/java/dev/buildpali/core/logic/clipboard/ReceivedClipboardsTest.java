package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Verifies {@link ReceivedClipboards} keeps shared snapshots newest-first in an isolated bounded inbox.
 */
class ReceivedClipboardsTest {

    private static ClipboardImpl sample(String blockId) {
        ClipboardImpl c = new ClipboardImpl(new ClipboardMetadataImpl());
        c.set(BlockPos3i.of(0, 0, 0), SimpleBlock.of(blockId), null);
        return c;
    }

    @Test
    void addsNewestFirstAndBoundsInboxSize() {
        ReceivedClipboards inbox = new ReceivedClipboards(2);
        inbox.add("bob", "alice", sample("minecraft:stone"), 1L);
        inbox.add("bob", "carol", sample("minecraft:oak_planks"), 2L);
        inbox.add("bob", "dave", sample("minecraft:glass"), 3L);

        List<ReceivedClipboards.Entry> list = inbox.list("bob");
        assertEquals(2, list.size());
        assertEquals("dave", list.get(0).senderName());
        assertEquals("carol", list.get(1).senderName());
    }

    @Test
    void takeRemovesOnlySelectedEntryAndReturnsNullOutOfRange() {
        ReceivedClipboards inbox = new ReceivedClipboards();
        inbox.add("bob", "alice", sample("minecraft:stone"), 1L);
        inbox.add("bob", "carol", sample("minecraft:glass"), 2L);

        assertNull(inbox.take("bob", -1));
        assertNull(inbox.take("bob", 2));
        ReceivedClipboards.Entry picked = inbox.take("bob", 1);
        assertNotNull(picked);
        assertEquals("alice", picked.senderName());
        assertEquals(1, picked.blockCount());
        assertEquals(1, inbox.list("bob").size());
        assertEquals("carol", inbox.list("bob").get(0).senderName());
    }
}
