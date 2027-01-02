package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import net.minecraft.block.Block;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.util.ExpressionEvaluator;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilAnalysisHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilBiomeHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilEntityCleanupHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilPlayerConfigHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UtilEditEngine;

/**
 * Runs the /bp utility commands (masks, count, drain, fixes, near-player removal, biomes, mob removal, calc) for a player.
 */
public final class UtilCommandExecutor {
    private UtilCommandExecutor() {}

    public static boolean isFastMode(String playerId) {
        return UtilPlayerConfigHandler.isFastMode(playerId);
    }

    public static int getPlayerLimit(String playerId) {
        return UtilPlayerConfigHandler.getPlayerLimit(playerId);
    }


    // mask / gmask used to print "set" / "cleared" and store nothing, so no edit ever
    // saw them. They now live on the player's SelectionService, which the edit
    // executor reads (mask: brushes and selection commands; gmask: every selection edit).

    /** {@code mask set <mask>}; {@code none} clears it, as {@code source none} and {@code gtexture none} do. */
    public static int executeGmaskSet(CommandContext<ServerCommandSource> ctx) {
        String mask = StringArgumentType.getString(ctx, "mask").trim();
        if (mask.equalsIgnoreCase("none")) return storeMask(ctx, null, "msg.gmask.cleared");
        return storeMask(ctx, mask, "msg.gmask.set");
    }

    private static int storeMask(CommandContext<ServerCommandSource> ctx, String mask, String msgKey) {
        String playerId = CommandUtils.getPlayerId(ctx.getSource());
        if (playerId == null) return 0;
        if (mask != null) {
            try {
                MaskParser.parse(mask);   // reject typos up front
            } catch (Exception e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
                return 0;
            }
        }
        var sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return 0;
        sel.setGlobalMaskExpression(mask);
        ctx.getSource().sendFeedback(() -> mask == null
            ? BuildPaliCoreFabricMod.msg(msgKey)
            : BuildPaliCoreFabricMod.msg(msgKey, "expression", mask), false);   // the keys say {expression}
        return 1;
    }

    public static int executeCount(CommandContext<ServerCommandSource> ctx) {
        return UtilAnalysisHandler.executeCount(ctx);
    }

    public static int executeDistr(CommandContext<ServerCommandSource> ctx, boolean clipboard) {
        return UtilAnalysisHandler.executeDistr(ctx, clipboard);
    }


    /**
     * Shared reporting for the util edits. These previously routed to
     * {@code executeShapeCommand("<name>")} with no matching selection command,
     * so each answered "Unknown command or invalid syntax".
     */
    private interface UtilOp { int run(ServerPlayerEntity player); }
    private interface UtilAtOp { int run(ServerPlayerEntity player, BlockPos3i center); }

    private static int runUtil(CommandContext<ServerCommandSource> ctx, String msgKey, UtilOp op) {
        return runUtil(ctx, msgKey, op, new String[0]);
    }

    /** @param extra more placeholder name/value pairs for {@code msgKey} than its count */
    private static int runUtil(CommandContext<ServerCommandSource> ctx, String msgKey, UtilOp op, String... extra) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            java.util.function.IntConsumer report = n -> {
                Object[] args = new Object[2 + extra.length];
                args[0] = "count";
                args[1] = String.valueOf(n);
                System.arraycopy(extra, 0, args, 2, extra.length);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(msgKey, args), false);
            };
            int n = SessionEditRunner.reporting(report, () -> op.run(player));
            if (n == SessionEditRunner.QUEUED) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.edit.queued"), false);
            } else {
                report.accept(n);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    private static int runUtilAt(CommandContext<ServerCommandSource> ctx, CommandOptions options,
                                 String msgKey, UtilAtOp op, String... extra) {
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        BlockPos3i center = at == null ? null : BlockPos3i.of(at[0], at[1], at[2]);
        return runUtil(ctx, msgKey, p -> op.run(p, center), extra);
    }

    public static int executeDrain(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws CommandSyntaxException {
        int radius = NumberArguments.workloadRadius(ctx, "radius");
        String mask = options.value("mask", null);
        return runUtilAt(ctx, options, "msg.drain.success",
            (p, center) -> UtilEditEngine.drain(p, radius, center, mask));
    }

    public static int executeFixWater(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws CommandSyntaxException {
        int radius = NumberArguments.workloadRadius(ctx, "radius");
        String mask = options.value("mask", null);
        // the text names the fluid: without it chat read "Fixed 0 {fluid}"
        return runUtilAt(ctx, options, "msg.fixfluid.success",
            (p, center) -> UtilEditEngine.fixWater(p, radius, center, mask),
            "fluid", BuildPaliCoreFabricMod.getLocalizedString("msg.fixfluid.water"));
    }

    public static int executeFixLava(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws CommandSyntaxException {
        int radius = NumberArguments.workloadRadius(ctx, "radius");
        String mask = options.value("mask", null);
        return runUtilAt(ctx, options, "msg.fixfluid.success",
            (p, center) -> UtilEditEngine.fixLava(p, radius, center, mask),
            "fluid", BuildPaliCoreFabricMod.getLocalizedString("msg.fixfluid.lava"));
    }

    public static int executeFixLiquid(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws CommandSyntaxException {
        int radius = NumberArguments.workloadRadius(ctx, "radius");
        String mask = options.value("mask", null);
        return runUtilAt(ctx, options, "msg.fixfluid.success",
            (p, center) -> UtilEditEngine.fixLiquid(p, radius, center, mask),
            "fluid", BuildPaliCoreFabricMod.getLocalizedString("msg.fixfluid.liquid"));
    }

    public static int executeRemoveAbove(CommandContext<ServerCommandSource> ctx, int size, int height, CommandOptions options) {
        String mask = options.value("mask", null);
        return runUtilAt(ctx, options, "msg.count.result",
            (p, center) -> UtilEditEngine.removeAbove(p, size, height, center, mask));
    }

    public static int executeRemoveBelow(CommandContext<ServerCommandSource> ctx, int size, int depth, CommandOptions options) {
        String mask = options.value("mask", null);
        return runUtilAt(ctx, options, "msg.count.result",
            (p, center) -> UtilEditEngine.removeBelow(p, size, depth, center, mask));
    }

    public static int executeRemoveNear(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws CommandSyntaxException {
        String targetMask = MaskArgumentType.getMask(ctx, "mask");
        int size = NumberArguments.workloadRadius(ctx, "radius");
        String mask = options.value("mask", null);
        return runUtilAt(ctx, options, "msg.count.result",
            (p, center) -> UtilEditEngine.removeNear(p, targetMask, size, center, mask));
    }

    public static int executeReplaceNear(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws CommandSyntaxException {
        int size = NumberArguments.workloadRadius(ctx, "radius");
        String from = MaskArgumentType.getMask(ctx, "from");
        String to = PatternArgumentType.getPattern(ctx, "to");
        String mask = options.value("mask", null);
        return runUtilAt(ctx, options, "msg.count.result",
            (p, center) -> UtilEditEngine.replaceNear(p, from, to, size, center, mask));
    }

    public static int executeFill(CommandContext<ServerCommandSource> ctx, int radius, int depth) {
        return executeFill(ctx, radius, depth, CommandOptions.none());
    }

    public static int executeFill(CommandContext<ServerCommandSource> ctx, int radius, int depth, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        String mask = options.value("mask", null);
        if (options.flag("recursive")) {
            // fills every connected air block below the start down to the bottom, so depth does not apply
            return runUtilAt(ctx, options, "msg.count.result",
                (p, center) -> UtilEditEngine.fillRecursive(p, pattern, radius, center, mask));
        }
        return runUtilAt(ctx, options, "msg.count.result",
            (p, center) -> UtilEditEngine.fill(p, pattern, radius, depth, center, mask));
    }

    public static int executeSpeedInfo(CommandContext<ServerCommandSource> ctx) {
        return UtilPlayerConfigHandler.executeSpeedInfo(ctx);
    }

    public static int executeSpeedSet(CommandContext<ServerCommandSource> ctx) {
        return UtilPlayerConfigHandler.executeSpeedSet(ctx);
    }

    public static int executeSpeedReset(CommandContext<ServerCommandSource> ctx) {
        return UtilPlayerConfigHandler.executeSpeedReset(ctx);
    }

    public static int executeBiomeList(CommandContext<ServerCommandSource> ctx, int page) {
        return UtilBiomeHandler.executeBiomeList(ctx, page);
    }

    public static int executeBiomeInfo(CommandContext<ServerCommandSource> ctx) {
        return UtilBiomeHandler.executeBiomeInfo(ctx);
    }

    public static int executeRemoveMobs(CommandContext<ServerCommandSource> ctx, int radius, String flags) {
        return UtilEntityCleanupHandler.executeRemoveMobs(ctx, radius, flags);
    }

    public static int executeRemoveMobs(CommandContext<ServerCommandSource> ctx, int radius, CommandOptions options) {
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        BlockPos3i center = at == null ? null : BlockPos3i.of(at[0], at[1], at[2]);
        return UtilEntityCleanupHandler.executeRemoveMobs(ctx, radius, options.flag("armorstands") ? "-r" : "", center);
    }

    public static int executeRemove(CommandContext<ServerCommandSource> ctx) {
        return UtilEntityCleanupHandler.executeRemove(ctx);
    }

    public static int executeRemove(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws CommandSyntaxException {
        int radius = NumberArguments.searchRadius(ctx, "radius");
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        BlockPos3i center = at == null ? null : BlockPos3i.of(at[0], at[1], at[2]);
        return UtilEntityCleanupHandler.executeRemove(ctx, radius, center);
    }

    public static int executeRemoveDefault(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        BlockPos3i center = at == null ? null : BlockPos3i.of(at[0], at[1], at[2]);
        return UtilEntityCleanupHandler.executeRemove(ctx, EditLimits.of(ctx.getSource()).maxSearchRadius(), center);
    }

    public static int executeCalc(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        String expression = StringArgumentType.getString(ctx, "expression");

        try {
            double result = ExpressionEvaluator.evaluate(expression);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.calc.result",
                "expression", expression, "result", String.format("%.4f", result)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.calc.error", "expression", expression, "error", e));
            return 0;
        }
    }

    public static int executeFixLighting(CommandContext<ServerCommandSource> ctx, BlockPos3i[] boxOverride) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }

        BlockPos3i min, max;
        if (boxOverride != null && boxOverride.length == 2) {
            min = BlockPos3i.of(
                Math.min(boxOverride[0].getX(), boxOverride[1].getX()),
                Math.min(boxOverride[0].getY(), boxOverride[1].getY()),
                Math.min(boxOverride[0].getZ(), boxOverride[1].getZ()));
            max = BlockPos3i.of(
                Math.max(boxOverride[0].getX(), boxOverride[1].getX()),
                Math.max(boxOverride[0].getY(), boxOverride[1].getY()),
                Math.max(boxOverride[0].getZ(), boxOverride[1].getZ()));
        } else {
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (sel == null || !sel.isComplete()) {
                source.sendError(BuildPaliCoreFabricMod.msg("error.no_selection"));
                return 0;
            }
            min = sel.getMin();
            max = sel.getMax();
        }
        long volume = (long) (max.getX() - min.getX() + 1)
            * (max.getY() - min.getY() + 1)
            * (max.getZ() - min.getZ() + 1);
        int maxVolume = BuildPaliCoreFabricMod.getConfig() != null
            ? BuildPaliCoreFabricMod.getConfig().getMaxSelectionVolume()
            : 200_000;
        if (volume > maxVolume) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        final int updated = fixLighting(world, min, max);

        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.relight.done", "count", String.valueOf(updated)), false);
        return 1;
    }

    /** Writes each cell again as it is, so the client gets it and its light is checked; how many cells. */
    private static int fixLighting(ServerWorld world, BlockPos3i min, BlockPos3i max) {
        int updated = 0;
        var lightProvider = world.getChunkManager().getLightingProvider();
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    p.set(x, y, z);
                    BlockState state = world.getBlockState(p);
                    world.setBlockState(p, state,
                        Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                    lightProvider.checkBlock(p);
                    updated++;
                }
            }
        }
        return updated;
    }
}
