package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.Map;

/**
 * Position from selector syntax.
 * Supports @selector:playername format for console/command block usage.
 */
class SelectorParsedPosition implements PositionArgumentType.ParsedPosition {
    private final String identifier;
    private final String targetPlayer; // null = use command source, non-null = find specific player
    private final Map<String, String> args;

    SelectorParsedPosition(String identifier, String targetPlayer, Map<String, String> args) {
        this.identifier = identifier;
        this.targetPlayer = targetPlayer;
        this.args = args;
    }

    @Override
    public BlockPos3i resolve(ServerCommandSource source) throws CommandSyntaxException {
        ServerPlayerEntity player = resolveTargetPlayer(source);

        switch (identifier) {
            case "me":
            case "here":
            case "h":
            case "feet":
            case "f":
                return resolvePlayerFeet(player);

            case "eye":
            case "head":
            case "e":
                return resolvePlayerEye(player);

            case "look":
            case "l":
                return resolveLook(player);

            case "pos1":
            case "p1":
            case "1":
                return resolvePos1(player);

            case "pos2":
            case "p2":
            case "2":
                return resolvePos2(player);

            case "center":
            case "c":
            case "mid":
                return resolveCenter(player);

            default:
                throw PositionArgumentType.UNKNOWN_SELECTOR.create(identifier);
        }
    }

    private BlockPos3i resolvePlayerFeet(ServerPlayerEntity player) {
        BlockPos pos = player.getBlockPos();
        return new BlockPos3i(pos.getX(), pos.getY(), pos.getZ());
    }

    private BlockPos3i resolvePlayerEye(ServerPlayerEntity player) {
        Vec3d eyePos = player.getEyePos();
        return new BlockPos3i((int) eyePos.x, (int) eyePos.y, (int) eyePos.z);
    }

    private BlockPos3i resolveLook(ServerPlayerEntity player) throws CommandSyntaxException {
        int distance = getIntArg("dist", 50);
        distance = getIntArg("d", distance); // Alias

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
            throw PositionArgumentType.NO_BLOCK_IN_RANGE.create();
        }

        BlockPos hit = hitResult.getBlockPos();
        
        // Check for offset arguments
        int offsetX = getIntArg("x", 0);
        int offsetY = getIntArg("y", 0);
        int offsetZ = getIntArg("z", 0);
        
        return new BlockPos3i(hit.getX() + offsetX, hit.getY() + offsetY, hit.getZ() + offsetZ);
    }

    private BlockPos3i resolvePos1(ServerPlayerEntity player) throws CommandSyntaxException {
        String playerId = player.getUuidAsString();
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);

        if (selection == null || selection.getPos1() == null) {
            throw PositionArgumentType.NO_SELECTION.create();
        }

        return selection.getPos1();
    }

    private BlockPos3i resolvePos2(ServerPlayerEntity player) throws CommandSyntaxException {
        String playerId = player.getUuidAsString();
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);

        if (selection == null || selection.getPos2() == null) {
            throw PositionArgumentType.NO_SELECTION.create();
        }

        return selection.getPos2();
    }

    private BlockPos3i resolveCenter(ServerPlayerEntity player) throws CommandSyntaxException {
        String playerId = player.getUuidAsString();
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);

        if (selection == null) {
            throw PositionArgumentType.NO_SELECTION.create();
        }

        if (!selection.isComplete()) {
            throw PositionArgumentType.INCOMPLETE_SELECTION.create();
        }

        BlockPos3i pos1 = selection.getPos1();
        BlockPos3i pos2 = selection.getPos2();

        int centerX = (pos1.getX() + pos2.getX()) / 2;
        int centerY = (pos1.getY() + pos2.getY()) / 2;
        int centerZ = (pos1.getZ() + pos2.getZ()) / 2;

        return new BlockPos3i(centerX, centerY, centerZ);
    }

    private int getIntArg(String key, int defaultValue) throws CommandSyntaxException {
        String value = args.get(key);
        if (value == null || value.isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw PositionArgumentType.INVALID_ARGUMENT.create(key + "=" + value + " (expected integer)");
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
            throw PositionArgumentType.INVALID_ARGUMENT.create("Player not found: " + targetPlayer);
        }

        try {
            return source.getPlayerOrThrow();
        } catch (CommandSyntaxException e) {
            throw PositionArgumentType.SELECTOR_REQUIRES_PLAYER.create(identifier);
        }
    }
}
