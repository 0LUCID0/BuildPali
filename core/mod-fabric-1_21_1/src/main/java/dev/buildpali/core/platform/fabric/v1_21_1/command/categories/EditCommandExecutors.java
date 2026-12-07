package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.*;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.UtilCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Locale;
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


    static int executeSet(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        String mask = options.value("mask", null);
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        if (mask == null && box == null) {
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
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "set " + pattern, mask, box);
    }

    static int executeReplace(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String from = PatternArgumentType.getPattern(ctx, "from");
        String to = PatternArgumentType.getPattern(ctx, "to");
        return executeWithOptions(ctx, "replace " + from + " " + to, options);
    }

    static int executeReplaceNonAir(CommandContext<ServerCommandSource> ctx) {
        String to = PatternArgumentType.getPattern(ctx, "from");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "replace !air " + to);
    }

    static int executeCommand(CommandContext<ServerCommandSource> ctx, String command) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, command);
    }

    static int executeWithOptions(CommandContext<ServerCommandSource> ctx, String command, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, command, options.value("mask", null), box);
    }

    static int executeWalls(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeWithOptions(ctx, "walls " + pattern, options);
    }

    static int executeFaces(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeWithOptions(ctx, "faces " + pattern, options);
    }

    static int executeCenter(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeWithOptions(ctx, "center " + pattern, options);
    }

    static int executeLine(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeWithOptions(ctx, "line " + pattern, options);
    }

    static int executeHollow(CommandContext<ServerCommandSource> ctx, int thickness, CommandOptions options) {
        return executeWithOptions(ctx, "hollow " + thickness, options);
    }

    static int executeSmooth(CommandContext<ServerCommandSource> ctx, int iterations, CommandOptions options) {
        return executeWithOptions(ctx, "smooth " + iterations, options);
    }

    static int executeNaturalize(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return executeWithOptions(ctx, "naturalize", options);
    }

    static int executeOverlay(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeWithOptions(ctx, "overlay " + pattern, options);
    }

    static int executeFlora(CommandContext<ServerCommandSource> ctx, int density, CommandOptions options) {
        return executeWithOptions(ctx, "flora " + density, options);
    }

    static int executeForest(CommandContext<ServerCommandSource> ctx, String type, double density) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        return FeatureScatter.report(ctx.getSource(),
            FeatureScatter.forest(player, type, density), type);
    }

    static int executeGreen(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return executeWithOptions(ctx, "green", options);
    }

    static int executeSnow(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return executeWithOptions(ctx, "snow", options);
    }

    static int executeThaw(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return executeWithOptions(ctx, "thaw", options);
    }

    static int executeMove(CommandContext<ServerCommandSource> ctx, int count, String direction, CommandOptions options) {
        String cmd = "move " + count + " " + direction;
        if (options.flag("moveselection")) cmd += " -s";
        if (options.flag("skipair")) cmd += " -a";
        return executeWithOptions(ctx, cmd, options);
    }

    static int executeStack(CommandContext<ServerCommandSource> ctx, int count, String direction, CommandOptions options) {
        String cmd = "stack " + count + " " + direction;
        if (options.flag("moveselection")) cmd += " -s";
        return executeWithOptions(ctx, cmd, options);
    }

    static int executeClone(CommandContext<ServerCommandSource> ctx, int count, String direction, CommandOptions options) {
        String cmd = "clone " + count + " " + direction;
        if (options.flag("moveselection")) cmd += " -s";
        return executeWithOptions(ctx, cmd, options);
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

    static int executeInPlaceRotate(CommandContext<ServerCommandSource> ctx, int angle, String axis) {
        ServerCommandSource source = ctx.getSource();
        String normAxis = axis == null ? "y" : axis.trim().toLowerCase(Locale.ROOT);
        if (!"x".equals(normAxis) && !"y".equals(normAxis) && !"z".equals(normAxis)) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                "word", "axis=" + axis, "allowed", "x, y, z"));
            return 0;
        }
        try {
            var player = source.getPlayerOrThrow();
            return reportInPlace(source, ClipboardEngine.rotateSelectionInPlace(player, angle, normAxis));
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    static int executeInPlaceFlip(CommandContext<ServerCommandSource> ctx, String direction) {
        ServerCommandSource source = ctx.getSource();
        try {
            var player = source.getPlayerOrThrow();
            String resolved = BasicClipboardActionHandler.resolveFlipDirection(
                direction, player.getHorizontalFacing().getName(), player.getPitch());
            return reportInPlace(source, ClipboardEngine.flipSelectionInPlace(player, resolved));
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    private static int reportInPlace(ServerCommandSource source, int count) {
        if (count < 0) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
            return 0;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result", "count", String.valueOf(count)), false);
        return 1;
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

    static int executeSwap(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String block1 = PatternArgumentType.getPattern(ctx, "block1");
        String block2 = PatternArgumentType.getPattern(ctx, "block2");
        return executeWithOptions(ctx, "swap " + block1 + " " + block2, options);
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
