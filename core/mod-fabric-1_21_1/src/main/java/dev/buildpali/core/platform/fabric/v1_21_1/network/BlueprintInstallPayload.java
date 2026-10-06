package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * C2S: install a blueprint from a share code (Axiom's Clipboard Installation) — the editor
 * found a {@code bpstruct1:} code on the OS clipboard and the player chose to install it. The
 * code is under 32 000 characters: a custom payload from the client can't carry much more.
 */
public record BlueprintInstallPayload(String code) implements CustomPayload {

    public static final int MAX_CODE = 32_000;

    public static final Id<BlueprintInstallPayload> ID = new Id<>(Identifier.of("buildpali", "blueprint_install"));

    public static final PacketCodec<PacketByteBuf, BlueprintInstallPayload> CODEC = PacketCodec.of(
        (p, buf) -> buf.writeString(p.code() == null ? "" : p.code(), MAX_CODE),
        buf -> new BlueprintInstallPayload(buf.readString(MAX_CODE)));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
