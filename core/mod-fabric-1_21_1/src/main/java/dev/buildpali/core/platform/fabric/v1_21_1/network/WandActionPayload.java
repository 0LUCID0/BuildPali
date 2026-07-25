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
    
    public static final CustomPayload.Id<WandActionPayload> ID = 
        new CustomPayload.Id<>(Identifier.of("buildpali", "wand_action"));
    
    public static final PacketCodec<PacketByteBuf, WandActionPayload> CODEC = 
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    buf.writeString(payload != null && payload.action != null ? payload.action : "", 32767);
                } catch (Throwable t) {
                    buf.writeString("", 32767);
                }
            },
            buf -> {
                try {
                    return new WandActionPayload(buf.readString(32767));
                } catch (Throwable t) {
                    return new WandActionPayload("");
                }
            }
        );
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
