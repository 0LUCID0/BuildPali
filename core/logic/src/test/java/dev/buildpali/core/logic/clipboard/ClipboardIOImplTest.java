package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ClipboardIOImplTest {

    private final ClipboardIOImpl io = new ClipboardIOImpl("bp", "BuildPali");

    @Test
    @DisplayName(".bpschem round trip keeps properties and block-entity data")
    void roundTripKeepsPropertiesAndData() throws IOException {
        ClipboardImpl cb = new ClipboardImpl(new ClipboardIOImpl.ClipboardMetadataImpl());
        Map<String, String> props = new HashMap<>();
        props.put("facing", "north");
        // big enough to overflow writeUTF's 64 KB limit
        StringBuilder big = new StringBuilder("{id:\"minecraft:chest\",Items:[");
        for (int i = 0; i < 4000; i++) big.append("{Slot:0b,id:\"minecraft:written_book\",count:1},");
        String data = big.append("]}").toString();
        cb.set(BlockPos3i.of(0, 0, 0), new TestBlock("minecraft:chest", props, data), null);
        cb.set(BlockPos3i.of(1, 0, 0), new TestBlock("minecraft:stone", Collections.<String, String>emptyMap(), null), null);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        io.write(new Data(cb), out);
        Clipboard back = io.read(new ByteArrayInputStream(out.toByteArray())).getClipboard();

        Map<BlockPos3i, Block> byPos = new HashMap<>();
        for (Object o : back.streamBlocks().toArray()) {
            ClipboardBlockEntry e = (ClipboardBlockEntry) o;
            byPos.put(e.position(), e.block());
        }
        Block chest = byPos.get(BlockPos3i.of(0, 0, 0));
        assertEquals("minecraft:chest", chest.getId());
        assertEquals("north", chest.getProperties().get("facing"));
        assertEquals(data, chest.getDataKey(), "block-entity data must come back intact");
        assertNull(byPos.get(BlockPos3i.of(1, 0, 0)).getDataKey());
    }

    @Test
    @DisplayName("Version 1 files (no data field) still load")
    void readsVersion1() throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(raw);
        out.writeUTF("BPCB");
        out.writeInt(1);
        out.writeUTF("old");
        out.writeInt(0); out.writeInt(0); out.writeInt(0);   // origin
        out.writeInt(1);                                        // one block
        out.writeInt(2); out.writeInt(3); out.writeInt(4);
        out.writeUTF("minecraft:oak_log");
        out.writeInt(1);
        out.writeUTF("axis");
        out.writeUTF("x");
        out.flush();

        Clipboard back = io.read(new ByteArrayInputStream(raw.toByteArray())).getClipboard();
        ClipboardBlockEntry e = back.streamBlocks().findFirst().get();
        assertEquals(BlockPos3i.of(2, 3, 4), e.position());
        assertEquals("x", e.block().getProperties().get("axis"));
        assertNull(e.block().getDataKey());
    }

    private static final class Data implements ClipboardData {
        private final Clipboard clipboard;
        Data(Clipboard clipboard) { this.clipboard = clipboard; }
        @Override public String getId() { return "test"; }
        @Override public Clipboard getClipboard() { return clipboard; }
        @Override public ClipboardMetadata getMetadata() { return clipboard.getMetadata(); }
    }

    private static final class TestBlock implements Block {
        private final String id;
        private final Map<String, String> props;
        private final String data;
        TestBlock(String id, Map<String, String> props, String data) {
            this.id = id; this.props = props; this.data = data;
        }
        @Override public String getId() { return id; }
        @Override public Map<String, String> getProperties() { return props; }
        @Override public Block withProperty(String name, String value) { return this; }
        @Override public String getDataKey() { return data; }
    }
}
