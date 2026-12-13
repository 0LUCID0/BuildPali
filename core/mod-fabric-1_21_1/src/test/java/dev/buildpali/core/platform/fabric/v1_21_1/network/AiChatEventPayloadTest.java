package dev.buildpali.core.platform.fabric.v1_21_1.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that the AI chat event packet round-trips every field and clamps oversized ids, text and command lists.
 */
class AiChatEventPayloadTest {

    @Test
    void roundTripsNormalPayloadAndEmptyCommands() {
        AiChatEventPayload original = new AiChatEventPayload(
            "t_abc123",
            "reply",
            "Built a stone watchtower near you.",
            List.of("bp generate cylinder stone_bricks 4 8 hollow", "setblock 0 64 0 oak_door"),
            1,
            2,
            true,
            "ai_agent_42"
        );

        PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
        AiChatEventPayload.CODEC.encode(buf, original);
        AiChatEventPayload decoded = AiChatEventPayload.CODEC.decode(buf);

        assertEquals("t_abc123", decoded.turnId());
        assertEquals("reply", decoded.kind());
        assertEquals("Built a stone watchtower near you.", decoded.text());
        assertEquals(original.commands(), decoded.commands());
        assertEquals(1, decoded.current());
        assertEquals(2, decoded.total());
        assertTrue(decoded.pendingApproval());
        assertEquals("ai_agent_42", decoded.jobId());
        assertEquals(0, buf.readableBytes());

        AiChatEventPayload chatOnly = new AiChatEventPayload("t_chat", "reply", "Hello!", List.of(), 0, 0, false, "");
        PacketByteBuf buf2 = new PacketByteBuf(Unpooled.buffer());
        AiChatEventPayload.CODEC.encode(buf2, chatOnly);
        AiChatEventPayload decoded2 = AiChatEventPayload.CODEC.decode(buf2);
        assertEquals("t_chat", decoded2.turnId());
        assertEquals("Hello!", decoded2.text());
        assertTrue(decoded2.commands().isEmpty());
        assertFalse(decoded2.pendingApproval());
        assertEquals(0, buf2.readableBytes());
    }

    @Test
    void clampsOversizedTextAndCommandsSafely() {
        String longTurn = "t".repeat(AiChatEventPayload.MAX_TURN_ID + 20);
        String longKind = "k".repeat(AiChatEventPayload.MAX_KIND + 10);
        String longText = "x".repeat(AiChatEventPayload.MAX_TEXT + 500);
        String longJob = "j".repeat(AiChatEventPayload.MAX_JOB_ID + 30);

        List<String> tooManyCmds = new ArrayList<>();
        for (int i = 0; i < AiChatEventPayload.MAX_COMMANDS + 25; i++) {
            tooManyCmds.add("cmd_" + i + "_" + "a".repeat(AiChatEventPayload.MAX_COMMAND_LEN + 50));
        }

        AiChatEventPayload payload = new AiChatEventPayload(
            longTurn, longKind, longText, tooManyCmds, 5, 10, false, longJob
        );

        assertEquals(AiChatEventPayload.MAX_TURN_ID, payload.turnId().length());
        assertEquals(AiChatEventPayload.MAX_KIND, payload.kind().length());
        assertEquals(AiChatEventPayload.MAX_TEXT, payload.text().length());
        assertEquals(AiChatEventPayload.MAX_JOB_ID, payload.jobId().length());
        assertEquals(AiChatEventPayload.MAX_COMMANDS, payload.commands().size());
        assertEquals(AiChatEventPayload.MAX_COMMAND_LEN, payload.commands().get(0).length());

        PacketByteBuf buf = new PacketByteBuf(Unpooled.buffer());
        AiChatEventPayload.CODEC.encode(buf, payload);
        AiChatEventPayload decoded = AiChatEventPayload.CODEC.decode(buf);

        assertEquals(AiChatEventPayload.MAX_TEXT, decoded.text().length());
        assertEquals(AiChatEventPayload.MAX_COMMANDS, decoded.commands().size());
        assertEquals(AiChatEventPayload.MAX_COMMAND_LEN, decoded.commands().get(0).length());
        assertEquals(0, buf.readableBytes());
    }
}
