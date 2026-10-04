package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The game centres the grid of chunk sections it builds and draws on the player, not on the camera. With the editor
 * camera flown away from the player, the sections round the camera were outside that grid and never drawn, though
 * their chunks had arrived (the server sends the chunks round the camera, EditorCameraChunks). While the editor
 * camera is on, the grid is centred on it. Optional (require 0): a renderer that replaces this method (Sodium) draws
 * round the camera itself.
 */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererCameraCentreMixin {

    @Redirect(method = "setupTerrain", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getX()D"), require = 0)
    private double buildpali$centreX(ClientPlayerEntity player) {
        return EditorCameraManager.isActive() ? EditorCameraManager.getPos().x : player.getX();
    }

    @Redirect(method = "setupTerrain", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getY()D"), require = 0)
    private double buildpali$centreY(ClientPlayerEntity player) {
        return EditorCameraManager.isActive() ? EditorCameraManager.getPos().y : player.getY();
    }

    @Redirect(method = "setupTerrain", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getZ()D"), require = 0)
    private double buildpali$centreZ(ClientPlayerEntity player) {
        return EditorCameraManager.isActive() ? EditorCameraManager.getPos().z : player.getZ();
    }
}
