package dev.buildpali.core.platform.fabric.v1_21_1.identity;
import net.minecraft.util.math.BlockPos;


import dev.buildpali.api.identity.Player;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Vector3f;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Objects;
import java.util.UUID;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;

/**
 * Lets core logic read a server player's id, name and position, message them and check operator level (any permission name means op level 2).
 * Wraps Minecraft ServerPlayerEntity.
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
        return minecraftPlayer.hasPermissionLevel(2);
    }

    @Override
    public String toString() {
        return "FabricPlayer{" + minecraftPlayer.getName().getString() + "}";
    }
}


