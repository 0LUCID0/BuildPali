package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench.BenchPacketBytes;
import net.minecraft.network.PacketCallbacks;
import net.minecraft.network.packet.Packet;
import net.minecraft.server.network.ServerCommonNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands every packet the integrated server sends a player to the speed bench's byte count (applied in bench runs only). */
@Mixin(ServerCommonNetworkHandler.class)
public abstract class ServerPacketBytesMixin {

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/PacketCallbacks;)V", at = @At("HEAD"))
    private void buildpali$countBytes(Packet<?> packet, PacketCallbacks callbacks, CallbackInfo ci) {
        BenchPacketBytes.sent(packet);
    }
}
