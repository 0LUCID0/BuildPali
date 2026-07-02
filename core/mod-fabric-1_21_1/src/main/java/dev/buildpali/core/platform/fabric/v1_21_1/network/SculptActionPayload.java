package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.core.logic.shape.MeshDeformEngine;

/**
 * Client → Server packet for sculpt / mesh-deform operations.
 *
 * <p>Instead of sending a full command string through the chat channel,
 * the client sends a compact structured payload.  The server applies
 * the deformation directly via {@link MeshDeformEngine}
 * without involving the command parser.</p>
 *
 * <h3>Responsibility boundaries</h3>
 * <ul>
 *   <li><strong>Client</strong>: mouse input, rate-limiting, raytracing,
 *       visualisation (circle, ghost blocks) — sends this packet.</li>
 *   <li><strong>Server</strong>: validates, executes deformation,
 *       modifies world blocks — receives this packet.</li>
 * </ul>
 *
 * @author BuildPali
 * @since 0.8.0
 */
public record SculptActionPayload(
    /** Operation type: "raise", "lower", "smooth", "spike", "flatten". */
    String op,
    /** Falloff type: "cosine", "gaussian", "linear", "sharp". */
    String falloff,
    /** Centre block position in world space. */
    BlockPos center,
    /** Brush radius in blocks. */
    int radius,
    /** Deformation strength (max displacement). */
    float strength,
    /** Block ID to place (e.g. "minecraft:grass_block"). Ignored for remove ops. */
    String material
) implements CustomPayload {

    public static final Id<SculptActionPayload> ID =
        new Id<>(Identifier.of("buildpali", "sculpt_action"));

    public static final PacketCodec<PacketByteBuf, SculptActionPayload> CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                buf.writeString(payload.op());
                buf.writeString(payload.falloff());
                buf.writeBlockPos(payload.center());
                buf.writeInt(payload.radius());
                buf.writeFloat(payload.strength());
                buf.writeString(payload.material());
            },
            buf -> new SculptActionPayload(
                buf.readString(32),
                buf.readString(32),
                buf.readBlockPos(),
                buf.readInt(),
                buf.readFloat(),
                buf.readString(256)
            )
        );

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}



