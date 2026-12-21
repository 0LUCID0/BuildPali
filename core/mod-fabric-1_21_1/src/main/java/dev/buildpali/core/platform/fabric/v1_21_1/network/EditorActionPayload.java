package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * C2S payload for the editor GUI's interactive tools (AXIOM-style: no chat
 * commands). One payload covers the whole tool lifecycle:
 *
 * <ul>
 *   <li>{@code configure} — bind the GUI brush ({@code tool}=brush: brushType +
 *       block + radius + amount).</li>
 *   <li>{@code apply} — trigger the tool at {@code center}
 *       ({@code tool}=brush uses the bound GUI brush; {@code tool}=shape uses
 *       brushType/block/radius/amount as the shape spec).</li>
 *   <li>{@code stroke_begin} / {@code stroke_end} — open/close a history
 *       compound so a whole drag collapses into one undo step.</li>
 * </ul>
 */
public record EditorActionPayload(
    String tool,       // "brush" | "shape"
    String action,     // "configure" | "apply" | "stroke_begin" | "stroke_end"
    String brushType,  // "sphere" | "smooth" | "erode" | "raise" | "lower" | shape type
    String block,
    int radius,
    int amount,
    BlockPos center,
    String mask
) implements CustomPayload {

    /** Longest block / pattern text one action carries (a palette replace's #remap can be long). */
    public static final int MAX_BLOCK = 4096;


    public static final Id<EditorActionPayload> ID =
        new Id<>(Identifier.of("buildpali", "editor_action"));

    public static final PacketCodec<PacketByteBuf, EditorActionPayload> CODEC =
        PacketCodec.of(
            (p, buf) -> {
                buf.writeString(safe(p == null ? null : p.tool, "brush"), 16);
                buf.writeString(safe(p == null ? null : p.action, "apply"), 16);
                // an op's slot is its direction or axis, where empty means "the op's own default": a brush shape
                // there turned "rotate the selection" into "edit rotate 90 sphere", which the command refuses
                boolean op = p != null && "op".equals(p.tool);
                buf.writeString(op ? (p.brushType == null ? "" : p.brushType)
                    : safe(p == null ? null : p.brushType, "sphere"), 32);
                buf.writeString(safe(p == null ? null : p.block, "stone"), MAX_BLOCK);
                buf.writeInt(p == null ? 1 : p.radius);
                buf.writeInt(p == null ? 1 : p.amount);
                buf.writeBlockPos(p != null && p.center != null ? p.center : BlockPos.ORIGIN);
                buf.writeString(safe(p == null ? null : p.mask, ""), 128);
            },
            buf -> {
                try {
                    String tool = buf.readString(16);
                    String action = buf.readString(16);
                    String brushType = buf.readString(32);
                    String block = buf.readString(MAX_BLOCK);
                    int radius = buf.readInt();
                    int amount = buf.readInt();
                    BlockPos center = buf.readBlockPos();
                    String mask = buf.readableBytes() > 0 ? buf.readString(128) : "";
                    if (buf.readableBytes() > 0) buf.skipBytes(buf.readableBytes());
                    return new EditorActionPayload(tool, action, brushType, block, radius, amount, center, mask);
                } catch (Throwable t) {
                    return new EditorActionPayload("brush", "apply", "sphere", "stone", 1, 1, BlockPos.ORIGIN, "");
                }
            }
        );

    private static String safe(String s, String fallback) {
        return s == null || s.isEmpty() ? fallback : s;
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
