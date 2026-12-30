package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Shared network payload for wand actions.
 * Used by both client and server for packet encoding/decoding.
 */
public record WandActionPayload(String action) implements CustomPayload {

    /** Longest action: a word and three coordinates. */
    public static final int MAX_ACTION = 64;
    
    public static final CustomPayload.Id<WandActionPayload> ID = 
        new CustomPayload.Id<>(Identifier.of("buildpali", "wand_action"));
    
    public static final PacketCodec<PacketByteBuf, WandActionPayload> CODEC = 
        PacketCodec.of(
            (payload, buf) -> buf.writeString(payload.action(), MAX_ACTION),
            buf -> new WandActionPayload(buf.readString(MAX_ACTION)));
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
