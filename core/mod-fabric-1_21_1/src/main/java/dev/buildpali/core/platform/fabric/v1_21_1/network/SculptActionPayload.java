package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * Client-to-server packet for one sculpt stroke: operation, falloff, center, radius, strength, material, shape and mask.
 */
public record SculptActionPayload(
    String op,
    String falloff,
    BlockPos center,
    int radius,
    float strength,
    String material,
    String shape,
    String mask
) implements CustomPayload {

    /** Longest material pattern and mask one stroke carries. */
    public static final int MAX_MATERIAL = 4096, MAX_MASK = 1024;

    /** No field is null, so that writing it cannot fail half way. */
    public SculptActionPayload {
        op = op == null ? "" : op;
        falloff = falloff == null ? "" : falloff;
        center = center == null ? BlockPos.ORIGIN : center;
        material = material == null ? "" : material;
        shape = shape == null ? "sphere" : shape;
        mask = mask == null ? "" : mask;
    }

    public SculptActionPayload(String op, String falloff, BlockPos center, int radius, float strength, String material) {
        this(op, falloff, center, radius, strength, material, "sphere", "");
    }

    public static final Id<SculptActionPayload> ID =
        new Id<>(Identifier.of("buildpali", "sculpt_action"));

    public static final PacketCodec<PacketByteBuf, SculptActionPayload> CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                buf.writeString(payload.op(), 32);
                buf.writeString(payload.falloff(), 32);
                buf.writeBlockPos(payload.center());
                buf.writeInt(payload.radius());
                buf.writeFloat(payload.strength());
                buf.writeString(payload.material(), MAX_MATERIAL);
                buf.writeString(payload.shape(), 32);
                buf.writeString(payload.mask(), MAX_MASK);
            },
            buf -> new SculptActionPayload(buf.readString(32), buf.readString(32), buf.readBlockPos(), buf.readInt(),
                buf.readFloat(), buf.readString(MAX_MATERIAL), buf.readString(32), buf.readString(MAX_MASK)));

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
