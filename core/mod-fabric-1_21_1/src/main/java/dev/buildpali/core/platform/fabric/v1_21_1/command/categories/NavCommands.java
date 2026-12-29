package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PointArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.NavCommandExecutor;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Navigation commands - player movement utilities.
 * Structure: /bp navigate <subcommand> ...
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
        LiteralArgumentBuilder<ServerCommandSource> nav = CommandManager.literal("navigate")
            .requires(source -> PermissionService.hasPermission(source, PermissionService.NAVIGATE_NODE, 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "navigate"));

        // /bp navigate jumpto [<point>] (default: the block you look at)
        nav.then(CommandManager.literal("jumpto")
            .executes(NavCommands::executeJumpto)
            .then(CommandManager.argument("point", PointArgumentType.point())
                .executes(NavCommands::executeJumptoWithCoords)));


        // /bp navigate through [<point>]
        nav.then(CommandManager.literal("through")
            .executes(NavCommands::executeThru)
            .then(CommandManager.argument("point", PointArgumentType.point())
                .executes(NavCommands::executeThruWithCoords)));

        // /bp navigate ascend [levels] - go up floors
        nav.then(CommandManager.literal("ascend")
            .executes(ctx -> executeAscend(ctx, 1))
            .then(CommandManager.argument("levels", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeAscend(ctx, IntegerArgumentType.getInteger(ctx, "levels")))));

        // /bp navigate descend [levels] - go down floors
        nav.then(CommandManager.literal("descend")
            .executes(ctx -> executeDescend(ctx, 1))
            .then(CommandManager.argument("levels", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeDescend(ctx, IntegerArgumentType.getInteger(ctx, "levels")))));

        // /bp navigate up <distance> - go up distance blocks
        nav.then(CommandManager.literal("up")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "navigate", "up"))
            .then(CommandManager.argument("distance", NumberArguments.height())
                .executes(ctx -> executeUp(ctx, NumberArguments.height(ctx, "distance")))));

        // /bp navigate ceil [clearance] - go to ceiling
        nav.then(CommandManager.literal("ceil")
            .executes(ctx -> executeCeil(ctx, 1))
            .then(CommandManager.argument("clearance", IntegerArgumentType.integer(0, 10))
                .executes(ctx -> executeCeil(ctx, IntegerArgumentType.getInteger(ctx, "clearance")))));

        // /bp navigate unstuck - get unstuck
        nav.then(CommandManager.literal("unstuck")
            .executes(NavCommands::executeUnstuck));

        // Register the nav category
        parent.then(nav);
    }

    // ========== Execute Methods ==========

    private static int executeJumpto(CommandContext<ServerCommandSource> ctx) {
        return NavCommandExecutor.executeJumpto(ctx, null);
    }

    private static int executeJumptoWithCoords(CommandContext<ServerCommandSource> ctx) {
        net.minecraft.util.math.BlockPos p = PointArgumentType.get(ctx, "point");
        return p == null ? 0 : NavCommandExecutor.executeJumpto(ctx, new int[]{p.getX(), p.getY(), p.getZ()});
    }

    private static int executeThru(CommandContext<ServerCommandSource> ctx) {
        return NavCommandExecutor.executeThru(ctx, null);
    }

    private static int executeThruWithCoords(CommandContext<ServerCommandSource> ctx) {
        net.minecraft.util.math.BlockPos p = PointArgumentType.get(ctx, "point");
        return p == null ? 0 : NavCommandExecutor.executeThru(ctx, new int[]{p.getX(), p.getY(), p.getZ()});
    }

    private static int executeAscend(CommandContext<ServerCommandSource> ctx, int levels) {
        return NavCommandExecutor.executeAscend(ctx, levels);
    }

    private static int executeDescend(CommandContext<ServerCommandSource> ctx, int levels) {
        return NavCommandExecutor.executeDescend(ctx, levels);
    }

    private static int executeUp(CommandContext<ServerCommandSource> ctx, int distance) {
        return NavCommandExecutor.executeUp(ctx, distance);
    }

    private static int executeCeil(CommandContext<ServerCommandSource> ctx, int clearance) {
        return NavCommandExecutor.executeCeil(ctx, clearance);
    }

    private static int executeUnstuck(CommandContext<ServerCommandSource> ctx) {
        return NavCommandExecutor.executeUnstuck(ctx);
    }
}
