package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * S2C: the NBT editor's target as it is now, SNBT; empty when it can't be edited (the player was
 * told why in chat).
 */
public record NbtViewPayload(String target, String snbt) implements CustomPayload {

    public static final Id<NbtViewPayload> ID = new Id<>(Identifier.of("buildpali", "nbt_view"));

    public static final PacketCodec<PacketByteBuf, NbtViewPayload> CODEC = PacketCodec.of(
        (p, buf) -> {
            buf.writeString(p.target() == null ? "" : p.target(), 128);
            buf.writeString(p.snbt() == null ? "" : p.snbt(), NbtEditPayload.MAX_SNBT);
        },
        buf -> new NbtViewPayload(buf.readString(128), buf.readString(NbtEditPayload.MAX_SNBT)));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
