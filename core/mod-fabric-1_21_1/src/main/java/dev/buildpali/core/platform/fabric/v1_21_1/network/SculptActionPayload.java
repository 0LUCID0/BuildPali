package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public record SculptActionPayload(
    String op,
    String falloff,
    BlockPos center,
    int radius,
    float strength,
    String material
) implements CustomPayload {

    public static final Id<SculptActionPayload> ID =
        new Id<>(Identifier.of("buildpali", "sculpt_action"));

    public static final PacketCodec<PacketByteBuf, SculptActionPayload> CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    buf.writeString(payload != null && payload.op() != null ? payload.op() : "", 32);
                    buf.writeString(payload != null && payload.falloff() != null ? payload.falloff() : "", 32);
                    buf.writeBlockPos(payload != null && payload.center() != null ? payload.center() : BlockPos.ORIGIN);
                    buf.writeInt(payload != null ? payload.radius() : 0);
                    buf.writeFloat(payload != null ? payload.strength() : 0f);
                    buf.writeString(payload != null && payload.material() != null ? payload.material() : "", 256);
                } catch (Throwable t) {
                    buf.writeString("", 32);
                    buf.writeString("", 32);
                    buf.writeBlockPos(BlockPos.ORIGIN);
                    buf.writeInt(0);
                    buf.writeFloat(0f);
                    buf.writeString("", 256);
                }
            },
            buf -> {
                try {
                    String op = buf.readString(32);
                    String falloff = buf.readString(32);
                    BlockPos center = buf.readBlockPos();
                    int radius = buf.readInt();
                    float strength = buf.readFloat();
                    String material = buf.readString(256);
                    int remaining = buf.readableBytes();
                    if (remaining > 0) {
                        buf.skipBytes(remaining);
                    }
                    return new SculptActionPayload(op, falloff, center, radius, strength, material);
                } catch (Throwable t) {
                    return new SculptActionPayload("", "", BlockPos.ORIGIN, 0, 0f, "");
                }
            }
        );

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
