package dev.buildpali.core.platform.fabric.v1_21_1.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** The packet every version must be able to read: its name and first fields are fixed, and what follows them is skipped. */
class VersionPayloadTest {

    @Test
    void nameAndBytesNeverChange() {
        assertEquals("buildpali:version", VersionPayload.ID.id().toString());
        PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
        VersionPayload.CODEC.encode(buf, new VersionPayload(3, "1.2"));
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        assertArrayEquals(new byte[] {3, 3, '1', '.', '2'}, bytes);
    }

    @Test
    void readsWhatALaterVersionAdds() {
        PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
        VersionPayload.CODEC.encode(buf, new VersionPayload(9, "2.0.0"));
        buf.writeString("something new").writeInt(5);
        assertEquals(new VersionPayload(9, "2.0.0"), VersionPayload.CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());   // bytes left over would cut the connection
    }

    @Test
    void theOthersCarryTheNumber() {
        assertEquals("buildpali:w" + WireFormat.NUMBER + "/editor_action", EditorActionPayload.ID.id().toString());
    }
}
