package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/**
 * S2C: asks the client to open the BuildPali editor, optionally focusing a specific screen id.
 */
public record OpenEditorPayload(String screen) implements CustomPayload {

    public static final Id<OpenEditorPayload> ID = new Id<>(WireFormat.id("open_editor"));

    public static final PacketCodec<PacketByteBuf, OpenEditorPayload> CODEC = PacketCodec.of(
        (p, buf) -> buf.writeString(p.screen() == null ? "editor" : p.screen(), 64),
        buf -> new OpenEditorPayload(buf.readString(64)));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
