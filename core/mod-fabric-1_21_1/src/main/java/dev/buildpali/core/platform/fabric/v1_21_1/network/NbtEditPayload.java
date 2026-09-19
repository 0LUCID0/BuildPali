package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * C2S: the NBT editor. {@code target} is {@code block:x,y,z} (a block entity) or
 * {@code entity:<uuid>}; an empty {@code snbt} asks for the target's NBT, any other is merged
 * into it (as vanilla's /data merge). Answered with {@link NbtViewPayload}.
 */
public record NbtEditPayload(String target, String snbt) implements CustomPayload {

    public static final int MAX_SNBT = 32_000;

    public static final Id<NbtEditPayload> ID = new Id<>(Identifier.of("buildpali", "nbt_edit"));

    public static final PacketCodec<PacketByteBuf, NbtEditPayload> CODEC = PacketCodec.of(
        (p, buf) -> {
            buf.writeString(p.target() == null ? "" : p.target(), 128);
            buf.writeString(p.snbt() == null ? "" : p.snbt(), MAX_SNBT);
        },
        buf -> new NbtEditPayload(buf.readString(128), buf.readString(MAX_SNBT)));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
