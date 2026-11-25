package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C structured payload for AI chat turns, separating natural-language replies,
 * command plans, live progress updates, and errors from raw vanilla chat strings.
 */
public record AiChatEventPayload(
    String turnId,
    String kind,
    String text,
    List<String> commands,
    int current,
    int total,
    boolean pendingApproval,
    String jobId
) implements CustomPayload {

    public static final int MAX_TURN_ID = 64;
    public static final int MAX_KIND = 32;
    public static final int MAX_TEXT = 16384;
    public static final int MAX_COMMANDS = 256;
    public static final int MAX_COMMAND_LEN = 512;
    public static final int MAX_JOB_ID = 96;

    public static final Id<AiChatEventPayload> ID =
        new Id<>(Identifier.of("buildpali", "ai_chat_event"));

    public AiChatEventPayload {
        turnId = clamp(turnId, MAX_TURN_ID);
        kind = clamp(kind, MAX_KIND);
        text = clamp(text, MAX_TEXT);
        if (commands == null || commands.isEmpty()) {
            commands = List.of();
        } else {
            int count = Math.min(commands.size(), MAX_COMMANDS);
            List<String> clamped = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                clamped.add(clamp(commands.get(i), MAX_COMMAND_LEN));
            }
            commands = List.copyOf(clamped);
        }
        jobId = clamp(jobId, MAX_JOB_ID);
    }

    public static final PacketCodec<PacketByteBuf, AiChatEventPayload> CODEC =
        PacketCodec.of(
            (p, buf) -> {
                AiChatEventPayload safe = p != null
                    ? p
                    : new AiChatEventPayload("", "status", "", List.of(), 0, 0, false, "");
                buf.writeString(safe.turnId(), MAX_TURN_ID);
                buf.writeString(safe.kind(), MAX_KIND);
                buf.writeString(safe.text(), MAX_TEXT);
                List<String> cmds = safe.commands();
                int count = Math.min(cmds.size(), MAX_COMMANDS);
                buf.writeVarInt(count);
                for (int i = 0; i < count; i++) {
                    buf.writeString(clamp(cmds.get(i), MAX_COMMAND_LEN), MAX_COMMAND_LEN);
                }
                buf.writeVarInt(Math.max(0, safe.current()));
                buf.writeVarInt(Math.max(0, safe.total()));
                buf.writeBoolean(safe.pendingApproval());
                buf.writeString(safe.jobId(), MAX_JOB_ID);
            },
            buf -> {
                String turnId = buf.readString(MAX_TURN_ID);
                String kind = buf.readString(MAX_KIND);
                String text = buf.readString(MAX_TEXT);
                int rawCount = buf.readVarInt();
                int count = Math.max(0, Math.min(rawCount, MAX_COMMANDS));
                List<String> cmds = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    cmds.add(buf.readString(MAX_COMMAND_LEN));
                }
                int current = buf.readVarInt();
                int total = buf.readVarInt();
                boolean pendingApproval = buf.readBoolean();
                String jobId = buf.readString(MAX_JOB_ID);
                return new AiChatEventPayload(turnId, kind, text, cmds, current, total, pendingApproval, jobId);
            }
        );

    private static String clamp(String value, int maxLen) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
