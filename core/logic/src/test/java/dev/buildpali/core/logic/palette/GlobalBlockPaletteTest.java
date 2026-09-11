package dev.buildpali.core.logic.palette;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The palette hands every later placement the first Block registered for a key, so the
 * key decides whose data a placed block gets. Ids are unique per test ("test:...") because
 * the palette is global.
 */
class GlobalBlockPaletteTest {

    @Test
    @DisplayName("Plain states with the same id and properties share one entry")
    void plainStatesDedupe() {
        Map<String, String> props = new HashMap<>();
        props.put("facing", "east");
        int a = GlobalBlockPalette.getOrCreateId(SimpleBlock.of("test:plain_stairs", props));
        int b = GlobalBlockPalette.getOrCreateId(SimpleBlock.of("test:plain_stairs", new HashMap<>(props)));
        assertEquals(a, b);
    }

    @Test
    @DisplayName("A block carrying data never gets a plain block's entry, nor another data's")
    void dataBlocksKeepTheirOwnEntry() {
        int plain = GlobalBlockPalette.getOrCreateId(SimpleBlock.of("test:chest"));
        Block full = new DataBlock("test:chest", "{Items:[{Slot:0b,id:\"diamond\",count:5}]}");
        Block other = new DataBlock("test:chest", "{Items:[{Slot:0b,id:\"emerald\",count:3}]}");

        int fullId = GlobalBlockPalette.getOrCreateId(full);
        int otherId = GlobalBlockPalette.getOrCreateId(other);

        assertNotEquals(plain, fullId, "a plain chest would receive (or erase) the diamonds");
        assertNotEquals(fullId, otherId, "chests with different contents must not share an entry");
        assertSame(full, GlobalBlockPalette.getBlock(fullId));
        assertSame(other, GlobalBlockPalette.getBlock(otherId));
        assertNull(GlobalBlockPalette.getBlock(plain).getDataKey());
    }

    @Test
    @DisplayName("Blocks with identical data share an entry")
    void identicalDataDedupes() {
        int a = GlobalBlockPalette.getOrCreateId(new DataBlock("test:sign", "{front_text:\"hi\"}"));
        int b = GlobalBlockPalette.getOrCreateId(new DataBlock("test:sign", "{front_text:\"hi\"}"));
        assertEquals(a, b);
    }

    /** A block with per-instance data, like the platform's block-entity carrier. */
    private static final class DataBlock implements Block {
        private final String id;
        private final String data;

        DataBlock(String id, String data) {
            this.id = id;
            this.data = data;
        }

        @Override public String getId() { return id; }
        @Override public Map<String, String> getProperties() { return Collections.emptyMap(); }
        @Override public Block withProperty(String name, String value) { return this; }
        @Override public String getDataKey() { return data; }
    }
}
