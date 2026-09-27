package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.api.region.CuboidRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.Map;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.argument.RegionArgumentExceptions.*;

/**
 * Region parsed from selector syntax (@selection, @here[r=...], @chunk, @look[dist=...]).
 */
public class SelectorParsedRegion implements RegionArgumentType.ParsedRegion {
    private final String identifier;
    private final String targetPlayer; // null = use command source, non-null = find specific player
    private final Map<String, String> args;

    public SelectorParsedRegion(String identifier, String targetPlayer, Map<String, String> args) {
        this.identifier = identifier;
        this.targetPlayer = targetPlayer;
        this.args = args;
    }

    @Override
    public Region resolve(ServerCommandSource source) throws CommandSyntaxException {
        ServerPlayerEntity player = resolveTargetPlayer(source);

        switch (identifier) {
            case "selection":
            case "sel":
            case "s":
                return resolveSelection(player);

            case "here":
            case "me":
            case "h":
                return resolveHere(player);

            case "chunk":
            case "c":
                return resolveChunk(player);

            case "look":
            case "l":
                return resolveLook(player);

            default:
                throw UNKNOWN_SELECTOR.create(identifier);
        }
    }

    private Region resolveSelection(ServerPlayerEntity player) throws CommandSyntaxException {
        String playerId = player.getUuidAsString();
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);

        if (selection == null) {
            throw NO_SELECTION.create();
        }

        if (!selection.isComplete()) {
            throw INCOMPLETE_SELECTION.create();
        }

        return new CuboidRegion(selection.getPos1(), selection.getPos2());
    }

    private Region resolveHere(ServerPlayerEntity player) throws CommandSyntaxException {
        int radius = getIntArg("r", 5);
        int height = getIntArg("h", radius);

        BlockPos pos = player.getBlockPos();

        return new CuboidRegion(
            new BlockPos3i(pos.getX() - radius, pos.getY() - height, pos.getZ() - radius),
            new BlockPos3i(pos.getX() + radius, pos.getY() + height, pos.getZ() + radius)
        );
    }

    private Region resolveChunk(ServerPlayerEntity player) {
        ChunkPos chunkPos = player.getChunkPos();
        int minY = player.getWorld().getBottomY();
        int maxY = player.getWorld().getTopY();

        return new CuboidRegion(
            new BlockPos3i(chunkPos.getStartX(), minY, chunkPos.getStartZ()),
            new BlockPos3i(chunkPos.getEndX(), maxY, chunkPos.getEndZ())
        );
    }

    private Region resolveLook(ServerPlayerEntity player) throws CommandSyntaxException {
        int distance = getIntArg("dist", 50);
        distance = getIntArg("d", distance);

        World world = player.getWorld();
        Vec3d start = player.getEyePos();
        Vec3d direction = player.getRotationVector();
        Vec3d end = start.add(direction.multiply(distance));

        BlockHitResult hitResult = world.raycast(new RaycastContext(
            start, end,
            RaycastContext.ShapeType.OUTLINE,
            RaycastContext.FluidHandling.NONE,
            player
        ));

        if (hitResult.getType() == HitResult.Type.MISS) {
            throw NO_BLOCK_IN_RANGE.create();
        }

        BlockPos hit = hitResult.getBlockPos();
        int expand = getIntArg("r", 0);

        return new CuboidRegion(
            new BlockPos3i(hit.getX() - expand, hit.getY() - expand, hit.getZ() - expand),
            new BlockPos3i(hit.getX() + expand, hit.getY() + expand, hit.getZ() + expand)
        );
    }

    private int getIntArg(String key, int defaultValue) throws CommandSyntaxException {
        String value = args.get(key);
        if (value == null || value.isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw INVALID_ARGUMENT.create(key + "=" + value + " (expected integer)");
        }
    }

    private ServerPlayerEntity resolveTargetPlayer(ServerCommandSource source) throws CommandSyntaxException {
        if (targetPlayer != null) {
            var server = source.getServer();
            if (server != null) {
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(targetPlayer);
                if (player != null) {
                    return player;
                }
            }
            throw INVALID_ARGUMENT.create("Player not found: " + targetPlayer);
        }

        try {
            return source.getPlayerOrThrow();
        } catch (CommandSyntaxException e) {
            throw SELECTOR_REQUIRES_PLAYER.create(identifier);
        }
    }
}
