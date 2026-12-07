package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.*;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.UtilCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Execution handlers and coordinate helpers for {@link EditCommands}.
 */
final class EditCommandExecutors {

    private EditCommandExecutors() {}

    static final String[] DIRECTIONS = {"up", "down", "north", "south", "east", "west", "me"};

    private static final Pattern BIOME_PATTERN =
        Pattern.compile("\\$([a-z0-9_.:/-]+)|#biome\\[([a-z0-9_.:/-]+)]", Pattern.CASE_INSENSITIVE);

    /**
     * Creates a chain of 6 coordinate arguments (x1 y1 z1 x2 y2 z2) for selection override, with optional {@code mask=}.
     */
    static RequiredArgumentBuilder<ServerCommandSource, Integer> coordsArgument(
            Function<CommandContext<ServerCommandSource>, String> baseCommand) {
        return CommandManager.argument("x1", IntegerArgumentType.integer())
            .then(CommandManager.argument("y1", IntegerArgumentType.integer())
                .then(CommandManager.argument("z1", IntegerArgumentType.integer())
                    .then(CommandManager.argument("x2", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y2", IntegerArgumentType.integer())
                            .then(OptionsArgument.attach(CommandManager.argument("z2", IntegerArgumentType.integer()),
                                OptionsArgument.MASK,
                                (ctx, o) -> executeWithCoords(ctx, baseCommand.apply(ctx), o.value("mask", null))))))));
    }

    /**
     * Executes a command with coordinate override and optional per-command mask.
     */
    static int executeWithCoords(CommandContext<ServerCommandSource> ctx, String baseCommand, String mask) {
        int x1 = IntegerArgumentType.getInteger(ctx, "x1");
        int y1 = IntegerArgumentType.getInteger(ctx, "y1");
        int z1 = IntegerArgumentType.getInteger(ctx, "z1");
        int x2 = IntegerArgumentType.getInteger(ctx, "x2");
        int y2 = IntegerArgumentType.getInteger(ctx, "y2");
        int z2 = IntegerArgumentType.getInteger(ctx, "z2");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx,
            baseCommand + " " + x1 + " " + y1 + " " + z1 + " " + x2 + " " + y2 + " " + z2, mask);
    }

    static int executeSet(CommandContext<ServerCommandSource> ctx, String mask) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        if (mask == null) {
            Matcher biome = BIOME_PATTERN.matcher(pattern.trim());
            var player = ctx.getSource().getPlayer();
            boolean isArg = player != null && pattern.trim().startsWith("$")
                && !ArgsService.getInstance()
                    .resolveArgs(player.getUuidAsString(), pattern.trim()).equals(pattern.trim());
            if (biome.matches() && !isArg) {
                String id = biome.group(1) != null ? biome.group(1) : biome.group(2);
                if (PlatformBlockInfo.get().biomeExists(PlatformBlockInfo.namespaced(id))) {
                    if (id.startsWith("minecraft:")) id = id.substring("minecraft:".length());
                    ctx.getSource().getServer().getCommandManager().executeWithPrefix(ctx.getSource(), "/bp gen generatebiome " + id);
                    return 1;
                }
            }
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "set " + pattern, mask);
    }

    static int executeReplace(CommandContext<ServerCommandSource> ctx, String mask) {
        String from = PatternArgumentType.getPattern(ctx, "from");
        String to = PatternArgumentType.getPattern(ctx, "to");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "replace " + from + " " + to, mask);
    }

    static int executeReplaceNonAir(CommandContext<ServerCommandSource> ctx) {
        String to = PatternArgumentType.getPattern(ctx, "from");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "replace !air " + to);
    }

    static int executeCommand(CommandContext<ServerCommandSource> ctx, String command) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, command);
    }

    static int executeCommand(CommandContext<ServerCommandSource> ctx, String command, String mask) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, command, mask);
    }

    static int executeWalls(CommandContext<ServerCommandSource> ctx, String mask) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "walls " + pattern, mask);
    }

    static int executeFaces(CommandContext<ServerCommandSource> ctx, String mask) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "faces " + pattern, mask);
    }

    static int executeOutline(CommandContext<ServerCommandSource> ctx, String mask) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "outline " + pattern, mask);
    }

    static int executeCenter(CommandContext<ServerCommandSource> ctx, String mask) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "center " + pattern, mask);
    }

    static int executeLine(CommandContext<ServerCommandSource> ctx, String mask) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "line " + pattern, mask);
    }

    static int executeHollow(CommandContext<ServerCommandSource> ctx, int thickness, String mask) {
        return executeCommand(ctx, "hollow " + thickness, mask);
    }

    static int executeSmooth(CommandContext<ServerCommandSource> ctx, int iterations, String mask) {
        return executeCommand(ctx, "smooth " + iterations, mask);
    }

    static int executeNaturalize(CommandContext<ServerCommandSource> ctx, String mask) {
        return executeCommand(ctx, "naturalize", mask);
    }

    static int executeOverlay(CommandContext<ServerCommandSource> ctx, String mask) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeCommand(ctx, "overlay " + pattern, mask);
    }

    static int executeFlora(CommandContext<ServerCommandSource> ctx, int density, String mask) {
        return executeCommand(ctx, "flora " + density, mask);
    }

    static int executeForest(CommandContext<ServerCommandSource> ctx, String type, double density) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        return FeatureScatter.report(ctx.getSource(),
            FeatureScatter.forest(player, type, density), type);
    }

    static int executeGreen(CommandContext<ServerCommandSource> ctx, String mask) {
        return executeCommand(ctx, "green", mask);
    }

    static int executeSnow(CommandContext<ServerCommandSource> ctx, String mask) {
        return executeCommand(ctx, "snow", mask);
    }

    static int executeThaw(CommandContext<ServerCommandSource> ctx, String mask) {
        return executeCommand(ctx, "thaw", mask);
    }

    static int executeMove(CommandContext<ServerCommandSource> ctx, int count, String direction, boolean moveSelection,
                           boolean skipAir, String mask) {
        String cmd = "move " + count + " " + direction;
        if (moveSelection) cmd += " -s";
        if (skipAir) cmd += " -a";
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd, mask);
    }

    static int executeStack(CommandContext<ServerCommandSource> ctx, int count, String direction, boolean moveSelection,
                            String mask) {
        String cmd = "stack " + count + " " + direction;
        if (moveSelection) cmd += " -s";
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd, mask);
    }

    static int executeClone(CommandContext<ServerCommandSource> ctx, int count, String direction, boolean moveSelection,
                            String mask) {
        String cmd = "clone " + count + " " + direction;
        if (moveSelection) cmd += " -s";
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd, mask);
    }

    static int executeExtrude(CommandContext<ServerCommandSource> ctx, int amount, String direction) {
        ServerCommandSource source = ctx.getSource();
        try {
            var player = source.getPlayerOrThrow();
            int n = ClipboardEngine.extrude(player, direction, amount);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                return 0;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    static int executeInPlace(CommandContext<ServerCommandSource> ctx, int degrees, String axis) {
        ServerCommandSource source = ctx.getSource();
        try {
            var player = source.getPlayerOrThrow();
            int n = axis == null
                ? ClipboardEngine.rotateSelectionInPlace(player, degrees)
                : ClipboardEngine.flipSelectionInPlace(player, axis);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                return 0;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    static int executeSnowSmooth(CommandContext<ServerCommandSource> ctx, int iterations, int maxStack) {
        ServerCommandSource source = ctx.getSource();
        var player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        int r = SnowSmoothing.run(player, iterations, maxStack);
        if (r == SnowSmoothing.ERR_NO_SELECTION) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
            return 0;
        }
        if (r == SnowSmoothing.ERR_TOO_LARGE) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
            return 0;
        }
        return 1;
    }

    static int executeUpdate(CommandContext<ServerCommandSource> ctx, boolean physics) {
        ServerCommandSource source = ctx.getSource();
        var player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        int r = BlockUpdates.update(player, physics);
        if (r == BlockUpdates.ERR_NO_SELECTION) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
            return 0;
        }
        if (r == BlockUpdates.ERR_TOO_LARGE) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
            return 0;
        }
        return 1;
    }

    static int executeRegen(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            var player = source.getPlayerOrThrow();
            int n = RegenEngine.regenerate(player);
            if (n == RegenEngine.ERR_NO_SELECTION) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                return 0;
            }
            if (n == RegenEngine.ERR_TOO_LARGE) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
                return 0;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    static int executeLight(CommandContext<ServerCommandSource> ctx) {
        return UtilCommandExecutor.executeFixLighting(ctx);
    }

    static int executeSwap(CommandContext<ServerCommandSource> ctx, String mask) {
        String block1 = PatternArgumentType.getPattern(ctx, "block1");
        String block2 = PatternArgumentType.getPattern(ctx, "block2");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "swap " + block1 + " " + block2, mask);
    }

    static int executeRemap(CommandContext<ServerCommandSource> ctx) {
        String mapping = StringArgumentType.getString(ctx, "mapping").trim();
        String fromMaterial;
        String toMaterial;
        if (mapping.contains(">")) {
            String[] parts = mapping.split(">", 2);
            fromMaterial = parts[0].trim();
            toMaterial = parts[1].trim();
        } else {
            String[] parts = mapping.split("\\s+", 2);
            if (parts.length < 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
                return HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "remap");
            }
            fromMaterial = parts[0].trim();
            toMaterial = parts[1].trim();
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "remap " + fromMaterial + " " + toMaterial);
    }

    static int executeDeform(CommandContext<ServerCommandSource> ctx) {
        String expression = StringArgumentType.getString(ctx, "expression");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "deform " + expression);
    }
}
