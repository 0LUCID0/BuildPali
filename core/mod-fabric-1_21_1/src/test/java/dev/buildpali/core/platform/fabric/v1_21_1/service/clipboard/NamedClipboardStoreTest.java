package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies named clipboard slot lifecycle, snapshot isolation, origin preservation, and slot limit enforcement.
 */
class NamedClipboardStoreTest {

    private static final String PLAYER = "player-test-1";

    @AfterEach
    void cleanup() {
        NamedClipboardStore.clearPlayer(PLAYER);
    }

    @Test
    void saveLoadListAndDeleteRoundTripWithOriginAndIsolation() {
        ClipboardImpl src = new ClipboardImpl(new ClipboardMetadataImpl());
        src.set(BlockPos3i.of(0, 0, 0), new SimpleBlock("minecraft:stone"), null);
        src.set(BlockPos3i.of(1, 0, 0), new SimpleBlock("minecraft:gold_block"), null);
        Clipboard withOrigin = src.withOrigin(BlockPos3i.of(10, 64, -5));

        int savedCount = NamedClipboardStore.save(PLAYER, "wall", withOrigin);
        assertEquals(2, savedCount);
        assertEquals(List.of("wall"), NamedClipboardStore.list(PLAYER));
        assertEquals(2, NamedClipboardStore.size(PLAYER, "wall"));

        // Mutating original does not change the saved slot
        src.set(BlockPos3i.of(2, 0, 0), new SimpleBlock("minecraft:diamond_block"), null);
        Clipboard loaded = NamedClipboardStore.load(PLAYER, "wall");
        assertNotNull(loaded);
        assertEquals(2, loaded.getBlockCount());
        assertEquals(BlockPos3i.of(10, 64, -5), loaded.getOrigin());

        assertTrue(NamedClipboardStore.delete(PLAYER, "wall"));
        assertFalse(NamedClipboardStore.delete(PLAYER, "wall"));
        assertNull(NamedClipboardStore.load(PLAYER, "wall"));
    }

    @Test
    void rejectsEmptyClipboardAndEnforcesSlotCap() {
        ClipboardImpl empty = new ClipboardImpl(new ClipboardMetadataImpl());
        assertEquals(-1, NamedClipboardStore.save(PLAYER, "empty", empty));

        ClipboardImpl one = new ClipboardImpl(new ClipboardMetadataImpl());
        one.set(BlockPos3i.ORIGIN, new SimpleBlock("minecraft:stone"), null);
        for (int i = 0; i < NamedClipboardStore.MAX_SLOTS_PER_PLAYER; i++) {
            assertEquals(1, NamedClipboardStore.save(PLAYER, "slot_" + i, one));
        }
        assertEquals(-2, NamedClipboardStore.save(PLAYER, "overflow", one));
        // Overwriting an existing slot succeeds even at capacity
        assertEquals(1, NamedClipboardStore.save(PLAYER, "slot_0", one));
    }
}
