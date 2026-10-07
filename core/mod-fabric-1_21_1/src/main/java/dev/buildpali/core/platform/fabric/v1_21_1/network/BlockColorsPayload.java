package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * C2S: one piece of the block colours the player's pack draws ({@code BlockColorTable}'s text form), so
 * the colour patterns and pictures they run pick from what they see. A table takes as many pieces as it
 * needs; {@code first} starts it, {@code last} ends it.
 */
public record BlockColorsPayload(boolean first, boolean last, String chunk) implements CustomPayload {

    /** Most characters in one piece (a client-to-server packet holds 32767 bytes). */
    public static final int MAX_CHUNK = 30_000;

    public static final CustomPayload.Id<BlockColorsPayload> ID =
        new CustomPayload.Id<>(Identifier.of("buildpali", "block_colors"));

    public static final PacketCodec<PacketByteBuf, BlockColorsPayload> CODEC = PacketCodec.of(
        (payload, buf) -> {
            buf.writeBoolean(payload.first());
            buf.writeBoolean(payload.last());
            buf.writeString(payload.chunk() == null ? "" : payload.chunk(), MAX_CHUNK);
        },
        buf -> new BlockColorsPayload(buf.readBoolean(), buf.readBoolean(), buf.readString(MAX_CHUNK)));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
