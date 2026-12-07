package dev.buildpali.core.platform.fabric.v1_21_1.identity;
import net.minecraft.util.math.BlockPos;


import dev.buildpali.api.identity.Player;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Vector3f;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Objects;
import java.util.UUID;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;

/**
 * Wraps Minecraft {@link ServerPlayerEntity} for core logic: id, name, position, messaging, and
 * node-based permission checks delegated to {@link BuildPaliCoreFabricMod#hasPermission} (fallback OP level 2).
 */
public class FabricPlayer implements Player {
    private final ServerPlayerEntity minecraftPlayer;

    public FabricPlayer(ServerPlayerEntity minecraftPlayer) {
        this.minecraftPlayer = Objects.requireNonNull(minecraftPlayer);
    }

    public ServerPlayerEntity getMinecraftPlayer() {
        return minecraftPlayer;
    }

    @Override
    public UUID getUniqueId() {
        return minecraftPlayer.getUuid();
    }

    @Override
    public String getName() {
        return minecraftPlayer.getName().getString();
    }

    @Override
    public Vector3f getPosition() {
        return new Vector3f(
            (float) minecraftPlayer.getX(),
            (float) minecraftPlayer.getY(),
            (float) minecraftPlayer.getZ()
        );
    }

    @Override
    public BlockPos3i getBlockPosition() {
        BlockPos pos = minecraftPlayer.getBlockPos();
        return new BlockPos3i(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public void sendMessage(String message) {
        minecraftPlayer.sendMessage(Text.literal(LocalizationService.groupBlockCounts(message)), false);
    }

    @Override
    public boolean hasPermission(String permission) {
        if (permission == null || permission.isBlank()) {
            return minecraftPlayer.hasPermissionLevel(2);
        }
        return BuildPaliCoreFabricMod.hasPermission(minecraftPlayer.getCommandSource(), permission, 2);
    }

    @Override
    public String toString() {
        return "FabricPlayer{" + minecraftPlayer.getName().getString() + "}";
    }
}


