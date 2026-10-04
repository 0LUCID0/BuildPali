package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.service.EditorCameraChunks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerChunkLoadingManager;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.entity.EntityLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The chunks a player is sent, and their chunk tickets, centred on their editor camera while it is away from them
 * ({@link EditorCameraChunks}): where the player's position is read to place them, the camera's is given instead.
 */
@Mixin(ServerChunkLoadingManager.class)
public abstract class ServerChunkLoadingManagerCameraMixin {

    /** The centre of the chunks sent (and of the client's chunk map). */
    @Redirect(method = "sendWatchPackets(Lnet/minecraft/server/network/ServerPlayerEntity;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getChunkPos()Lnet/minecraft/util/math/ChunkPos;"),
        require = 1)
    private ChunkPos buildpali$watchCentre(ServerPlayerEntity player) {
        ChunkPos camera = EditorCameraChunks.cameraChunk(player);
        return camera != null ? camera : player.getChunkPos();
    }

    /** The section the player's tickets and watched section are placed at. */
    @Redirect(method = { "updatePosition", "updateWatchedSection", "handlePlayerAddedOrRemoved" },
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/ChunkSectionPos;from(Lnet/minecraft/world/entity/EntityLike;)Lnet/minecraft/util/math/ChunkSectionPos;"),
        require = 3)
    private ChunkSectionPos buildpali$watchedSection(EntityLike entity) {
        if (entity instanceof ServerPlayerEntity player) {
            ChunkSectionPos camera = EditorCameraChunks.cameraSection(player);
            if (camera != null) return camera;
        }
        return ChunkSectionPos.from(entity);
    }
}
