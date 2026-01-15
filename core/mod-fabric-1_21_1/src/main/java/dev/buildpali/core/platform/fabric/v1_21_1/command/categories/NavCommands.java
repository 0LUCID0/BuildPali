package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Navigation commands - player movement utilities.
 * Structure: /bp nav <subcommand> ...
 *
 * Subcommands:
 * - jumpto: Teleport to target block
 * - thru: Pass through walls
 * - ascend: Go up one floor
 * - descend: Go down one floor
 * - up: Go up a specified distance
 * - ceil: Go to ceiling
 * - unstuck: Get unstuck from blocks
 */
public final class NavCommands {
    private NavCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> nav = CommandManager.literal("nav")
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "nav"));

        // /bp nav jumpto [x y z]
        nav.then(CommandManager.literal("jumpto")
            .executes(NavCommands::executeJumpto)
            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(NavCommands::executeJumptoWithCoords)))));

        // Alias: /bp nav j
        nav.then(CommandManager.literal("j")
            .executes(NavCommands::executeJumpto)
            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(NavCommands::executeJumptoWithCoords)))));

        // /bp nav thru [x y z]
        nav.then(CommandManager.literal("thru")
            .executes(NavCommands::executeThru)
            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(NavCommands::executeThruWithCoords)))));

        // /bp nav ascend [levels] - go up floors
        nav.then(CommandManager.literal("ascend")
            .executes(ctx -> executeAscend(ctx, 1))
            .then(CommandManager.argument("levels", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeAscend(ctx, IntegerArgumentType.getInteger(ctx, "levels")))));

        // /bp nav descend [levels] - go down floors
        nav.then(CommandManager.literal("descend")
            .executes(ctx -> executeDescend(ctx, 1))
            .then(CommandManager.argument("levels", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeDescend(ctx, IntegerArgumentType.getInteger(ctx, "levels")))));

        // /bp nav up <distance> - go up distance blocks
        nav.then(CommandManager.literal("up")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "nav", "up"))
            .then(CommandManager.argument("distance", IntegerArgumentType.integer(1, 256))
                .executes(ctx -> executeUp(ctx, IntegerArgumentType.getInteger(ctx, "distance")))));

        // /bp nav ceil [clearance] - go to ceiling
        nav.then(CommandManager.literal("ceil")
            .executes(ctx -> executeCeil(ctx, 1))
            .then(CommandManager.argument("clearance", IntegerArgumentType.integer(0, 10))
                .executes(ctx -> executeCeil(ctx, IntegerArgumentType.getInteger(ctx, "clearance")))));

        // /bp nav unstuck - get unstuck
        nav.then(CommandManager.literal("unstuck")
            .executes(NavCommands::executeUnstuck));

        // Register the nav category
        parent.then(nav);
    }

    // ========== Execute Methods ==========

    private static int executeJumpto(CommandContext<ServerCommandSource> ctx) {
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeJumpto(ctx, null);
    }

    private static int executeJumptoWithCoords(CommandContext<ServerCommandSource> ctx) {
        int x = IntegerArgumentType.getInteger(ctx, "x");
        int y = IntegerArgumentType.getInteger(ctx, "y");
        int z = IntegerArgumentType.getInteger(ctx, "z");
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeJumpto(ctx, new int[]{x,y,z});
    }

    private static int executeThru(CommandContext<ServerCommandSource> ctx) {
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeThru(ctx, null);
    }

    private static int executeThruWithCoords(CommandContext<ServerCommandSource> ctx) {
        int x = IntegerArgumentType.getInteger(ctx, "x");
        int y = IntegerArgumentType.getInteger(ctx, "y");
        int z = IntegerArgumentType.getInteger(ctx, "z");
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeThru(ctx, new int[]{x,y,z});
    }

    private static int executeAscend(CommandContext<ServerCommandSource> ctx, int levels) {
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeAscend(ctx, levels);
    }

    private static int executeDescend(CommandContext<ServerCommandSource> ctx, int levels) {
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeDescend(ctx, levels);
    }

    private static int executeUp(CommandContext<ServerCommandSource> ctx, int distance) {
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeUp(ctx, distance);
    }

    private static int executeCeil(CommandContext<ServerCommandSource> ctx, int clearance) {
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeCeil(ctx, clearance);
    }

    private static int executeUnstuck(CommandContext<ServerCommandSource> ctx) {
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor.executeUnstuck(ctx);
    }
}
