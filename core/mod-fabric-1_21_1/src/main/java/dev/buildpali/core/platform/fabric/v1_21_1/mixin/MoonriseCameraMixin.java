package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.EditorCameraChunks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * With Moonrise, a player's chunks are loaded and sent by its player chunk loader, centred where {@code add()} and
 * {@code update()} read the player's chunk: the editor camera's is given there while it is away from the player
 * (ServerChunkLoadingManagerCameraMixin does this for the game's own chunk loading; only one of the two applies,
 * BuildPaliMixinPlugin).
 */
@Pseudo
@Mixin(targets = "ca.spottedleaf.moonrise.patches.chunk_system.player.RegionizedPlayerChunkLoader$PlayerChunkLoaderData")
public abstract class MoonriseCameraMixin {

    @Redirect(method = {"add", "update"}, remap = false,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getChunkPos()Lnet/minecraft/util/math/ChunkPos;", remap = true),
        require = 0)
    private ChunkPos buildpali$loaderCentre(ServerPlayerEntity player) {
        ChunkPos camera = EditorCameraChunks.cameraChunk(player);
        return camera != null ? camera : player.getChunkPos();
    }
}
