package dev.buildpali.core.platform.fabric.v1_21_1;

import dev.buildpali.core.platform.fabric.v1_21_1.network.ClientPackets;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.WandActionPayload;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.EditorOpLine;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What clients send: each packet says who may send it and how often, and one too long or cut short is refused. */
class ClientPacketsTest {

    private static PacketByteBuf buf() {
        return new PacketByteBuf(Unpooled.buffer());
    }

    @Test
    void everyPacketHasAPermissionAndALimit() {
        BuildPaliNetworking.register(LoggerFactory.getLogger("buildpali-test"));
        Set<String> open = new HashSet<>();
        for (ClientPackets.Registered r : ClientPackets.all()) {
            String name = r.id().id().getPath().replaceFirst("^w[0-9]+/", "");   // without the number of the wire format
            assertTrue(r.burst() <= 400 && r.perSecond() <= 100, name + " may come too often");
            if (r.access().node() == null) {
                assertTrue(!r.access().reason().isBlank(), name + " says neither its node nor why it needs none");
                if (r.access().reason().startsWith("the sender's own")) open.add(name);
            }
        }
        // a packet anybody may send changes nothing but the sender's own state: think before adding one here
        assertEquals(Set.of("visualizer_handshake", "block_colors", "obj_thumb_upload"), open);
        assertEquals(8, ClientPackets.all().size());
    }

    @Test
    void anOperationsEmptySlotsArriveEmpty() {
        PacketByteBuf b = buf();
        EditorActionPayload.CODEC.encode(b, new EditorActionPayload("op", "paste_at", "", "", 1, 1, new BlockPos(1, 2, 3), ""));
        EditorActionPayload got = EditorActionPayload.CODEC.decode(b);
        assertEquals("", got.brushType());
        assertEquals("", got.block());
        assertEquals("clipboard paste at=1,2,3", EditorOpLine.of(got.action(), got.block(), got.brushType(), got.mask(),
            got.amount(), got.radius(), BlockPos3i.of(1, 2, 3)));
    }

    @Test
    void aWandActionIsShort() {
        PacketByteBuf b = buf();
        b.writeString("pos1:" + "1".repeat(30_000), 32_767);
        assertThrows(RuntimeException.class, () -> WandActionPayload.CODEC.decode(b));
        PacketByteBuf ok = buf();
        WandActionPayload.CODEC.encode(ok, new WandActionPayload("pos1:-30000000,-20000000,-30000000"));
        assertEquals("pos1:-30000000,-20000000,-30000000", WandActionPayload.CODEC.decode(ok).action());
    }

    @Test
    void aBrokenPacketIsNotReadAsAnotherAction() {
        // it was read as "place a stone sphere at 0 0 0"
        PacketByteBuf cut = buf();
        cut.writeString("op", 16);
        assertThrows(RuntimeException.class, () -> EditorActionPayload.CODEC.decode(cut));
        PacketByteBuf sculpt = buf();
        sculpt.writeString("raise", 32);
        assertThrows(RuntimeException.class, () -> SculptActionPayload.CODEC.decode(sculpt));
    }

    @Test
    void aStrokeWithALongPatternArrivesWhole() {
        // over 256 characters it was written half and arrived as grass
        String pattern = "stone,".repeat(200) + "dirt";
        PacketByteBuf b = buf();
        SculptActionPayload.CODEC.encode(b, new SculptActionPayload("raise", "cosine", BlockPos.ORIGIN, 4, 1f, pattern));
        assertEquals(pattern, SculptActionPayload.CODEC.decode(b).material());
    }
}
