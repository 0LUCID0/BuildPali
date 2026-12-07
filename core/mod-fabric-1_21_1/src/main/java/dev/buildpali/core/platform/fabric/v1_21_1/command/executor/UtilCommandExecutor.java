package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.logic.util.ExpressionEvaluator;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilAnalysisHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilBiomeHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilEntityCleanupHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilPlayerConfigHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditOperations;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UtilEditEngine;

/**
 * Runs the /bp utility commands (masks, count, drain, fixes, near-player removal, biomes, butcher, calc) for a player.
 */
public final class UtilCommandExecutor {
    private UtilCommandExecutor() {}

    public static boolean isFastMode(String playerId) {
        return UtilPlayerConfigHandler.isFastMode(playerId);
    }

    public static int getPlayerLimit(String playerId) {
        return UtilPlayerConfigHandler.getPlayerLimit(playerId);
    }

    public static int[] getCenterCoords(CommandContext<ServerCommandSource> ctx) {
        try {
            int x = IntegerArgumentType.getInteger(ctx, "x");
            int y = IntegerArgumentType.getInteger(ctx, "y");
            int z = IntegerArgumentType.getInteger(ctx, "z");
            return new int[]{x, y, z};
        } catch (Exception e) {
            return null;
        }
    }

    public static int executeWithCenterCoords(CommandContext<ServerCommandSource> ctx, String baseCommand) {
        int[] coords = getCenterCoords(ctx);
        if (coords == null) return BuildPaliCoreFabricMod.executeShapeCommand(ctx, baseCommand);
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx,
            baseCommand + " " + coords[0] + " " + coords[1] + " " + coords[2]);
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

    private static int runUtil(CommandContext<ServerCommandSource> ctx, String msgKey, UtilOp op) {
        return runUtil(ctx, msgKey, op, new String[0]);
    }

    /** @param extra more placeholder name/value pairs for {@code msgKey} than its count */
    private static int runUtil(CommandContext<ServerCommandSource> ctx, String msgKey, UtilOp op, String... extra) {
        ServerCommandSource source = ctx.getSource();
        try {
            int n = op.run(source.getPlayerOrThrow());
            Object[] args = new Object[2 + extra.length];
            args[0] = "count";
            args[1] = String.valueOf(n);
            System.arraycopy(extra, 0, args, 2, extra.length);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(msgKey, args), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeDrain(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return runUtil(ctx, "msg.drain.success",
            p -> UtilEditEngine.drain(p, radius));
    }

    public static int executeFixWater(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        // the text names the fluid: without it chat read "Fixed 0 {fluid}"
        return runUtil(ctx, "msg.fixfluid.success",
            p -> UtilEditEngine.fixWater(p, radius),
            "fluid", BuildPaliCoreFabricMod.getLocalizedString("msg.fixfluid.water"));
    }

    public static int executeFixLava(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return runUtil(ctx, "msg.fixfluid.success",
            p -> UtilEditEngine.fixLava(p, radius),
            "fluid", BuildPaliCoreFabricMod.getLocalizedString("msg.fixfluid.lava"));
    }

    public static int executeRemoveAbove(CommandContext<ServerCommandSource> ctx, int size, int height) {
        return runUtil(ctx, "msg.count.result",
            p -> UtilEditEngine.removeAbove(p, size, height));
    }

    public static int executeRemoveBelow(CommandContext<ServerCommandSource> ctx, int size, int depth) {
        return runUtil(ctx, "msg.count.result",
            p -> UtilEditEngine.removeBelow(p, size, depth));
    }

    public static int executeRemoveNear(CommandContext<ServerCommandSource> ctx) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        int size = IntegerArgumentType.getInteger(ctx, "size");
        return runUtil(ctx, "msg.count.result",
            p -> UtilEditEngine.removeNear(p, block, size));
    }

    public static int executeReplaceNear(CommandContext<ServerCommandSource> ctx) {
        int size = IntegerArgumentType.getInteger(ctx, "size");
        String from = PatternArgumentType.getPattern(ctx, "from");
        String to = PatternArgumentType.getPattern(ctx, "to");
        return runUtil(ctx, "msg.count.result",
            p -> UtilEditEngine.replaceNear(p, from, to, size));
    }

    public static int executeReplaceNearAt(CommandContext<ServerCommandSource> ctx, int x, int y, int z) {
        int size = IntegerArgumentType.getInteger(ctx, "size");
        String from = PatternArgumentType.getPattern(ctx, "from");
        String to = PatternArgumentType.getPattern(ctx, "to");
        dev.buildpali.api.world.BlockPos3i center = dev.buildpali.api.world.BlockPos3i.of(x, y, z);
        return runUtil(ctx, "msg.count.result",
            p -> UtilEditEngine.replaceNear(p, from, to, size, center));
    }

    public static int executeFill(CommandContext<ServerCommandSource> ctx, int radius, int depth) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "fill " + pattern + " " + radius + " " + depth);
    }

    public static int executeFillRecursive(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return runUtil(ctx, "msg.count.result",
            p -> UtilEditEngine.fillRecursive(p, pattern, radius));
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

    public static int executeSetBiome(CommandContext<ServerCommandSource> ctx) {
        return UtilBiomeHandler.executeSetBiome(ctx);
    }

    public static int executeBiomeList(CommandContext<ServerCommandSource> ctx, int page) {
        return UtilBiomeHandler.executeBiomeList(ctx, page);
    }

    public static int executeBiomeInfo(CommandContext<ServerCommandSource> ctx) {
        return UtilBiomeHandler.executeBiomeInfo(ctx);
    }

    public static int executeButcher(CommandContext<ServerCommandSource> ctx, int radius, String flags) {
        return UtilEntityCleanupHandler.executeButcher(ctx, radius, flags);
    }

    public static int executeRemove(CommandContext<ServerCommandSource> ctx) {
        return UtilEntityCleanupHandler.executeRemove(ctx);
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

    public static int executeFastToggle(CommandContext<ServerCommandSource> ctx) {
        return UtilPlayerConfigHandler.executeFastToggle(ctx);
    }

    public static int executeFastSet(CommandContext<ServerCommandSource> ctx, boolean on) {
        return UtilPlayerConfigHandler.executeFastSet(ctx, on);
    }

    public static int executeLimitInfo(CommandContext<ServerCommandSource> ctx) {
        return UtilPlayerConfigHandler.executeLimitInfo(ctx);
    }

    public static int executeLimit(CommandContext<ServerCommandSource> ctx, int limit) {
        return UtilPlayerConfigHandler.executeLimit(ctx, limit);
    }

    public static int executeFixLighting(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.no_selection"));
            return 0;
        }

        var min = sel.getMin();
        var max = sel.getMax();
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
        final int updated = EditOperations.fixLighting(world, min, max);

        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.relight.done", "count", String.valueOf(updated)), false);
        return 1;
    }
}