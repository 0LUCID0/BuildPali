package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardEngine;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Handles basic clipboard manipulation and delegations to ShapeCommands.
 */
public final class BasicClipboardActionHandler {
    private BasicClipboardActionHandler() {}

    public static int executeCopy(CommandContext<ServerCommandSource> ctx) {
        return runCopy(ctx, false);
    }

    /** Shared copy/cut entry point; reports the outcome to the player. */
    private static int runCopy(CommandContext<ServerCommandSource> ctx, boolean cut) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            int n = ClipboardEngine.copy(player, cut);
            if (n == ClipboardEngine.ERR_NO_SELECTION) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                return 0;
            }
            if (n == ClipboardEngine.ERR_TOO_LARGE) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
                return 0;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                cut ? "msg.cut.success" : "msg.copy.success", "count", String.valueOf(count)), false);
            syncGhost(player);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    /**
     * Sends the current clipboard to the client's paste preview (an empty map clears
     * it). Only copy used to, so after a rotate, flip, clear or history step the
     * preview kept showing the old clipboard.
     */
    private static void syncGhost(ServerPlayerEntity player) {
        try {
            var cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
            if (cb != null && cb.getBlockCount() > 0) {
                dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper
                    .sendClipboardGhostMapFromClipboard(player, cb);
            } else {
                dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler
                    .sendGhostBlockMap(player, java.util.Map.of(), true);
            }
        } catch (Exception ignored) { }
    }

    public static int executeCopyWithOptions(CommandContext<ServerCommandSource> ctx, boolean entities, boolean biomes) {
        int result = runCopy(ctx, false);
        if (entities) EntityClipboardHandler.captureEntities(ctx);
        return result;
    }

    public static int executeCut(CommandContext<ServerCommandSource> ctx) {
        return runCopy(ctx, true);
    }

    public static int executeCutWithOptions(CommandContext<ServerCommandSource> ctx, boolean entities, boolean biomes) {
        return runCopy(ctx, true);
    }

    public static int executePaste(CommandContext<ServerCommandSource> ctx, boolean ignoreAir, boolean atOrigin, boolean selectPasted) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            BlockPos3i target = BlockPos3i.of(
                (int) Math.floor(player.getX()),
                (int) Math.floor(player.getY()),
                (int) Math.floor(player.getZ()));
            int n = ClipboardEngine.paste(player, target, ignoreAir);
            if (n == ClipboardEngine.ERR_NO_SELECTION) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            if (n == ClipboardEngine.ERR_TOO_LARGE) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
                return 0;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.paste.success", "count", String.valueOf(count)), false);
            EntityClipboardHandler.pasteEntities(ctx);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executePasteNoUndo(CommandContext<ServerCommandSource> ctx) {
        // Same placement path; BuildPali records history for every edit, so the
        // "no undo" variant simply pastes rather than bypassing the session.
        return executePaste(ctx, false, false, false);
    }

    public static int executeRotate(CommandContext<ServerCommandSource> ctx, String axis) {
        int angle = IntegerArgumentType.getInteger(ctx, "angle");
        ServerCommandSource source = ctx.getSource();
        try {
            int n = ClipboardEngine.rotate(source.getPlayerOrThrow(), angle);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            syncGhost(source.getPlayerOrThrow());
            final int deg = angle;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.rotate.success", "angle", String.valueOf(deg)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executeScale(CommandContext<ServerCommandSource> ctx) {
        double factor = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "factor");
        ServerCommandSource source = ctx.getSource();
        try {
            int n = ClipboardEngine.scale(source.getPlayerOrThrow(), factor);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clip.scale.fail",
                    "max", String.valueOf(ClipboardEngine.MAX_SCALED_BLOCKS)));
                return 0;
            }
            syncGhost(source.getPlayerOrThrow());
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.scale.done",
                "factor", String.format(java.util.Locale.ROOT, "%.2f", factor), "count", String.valueOf(n)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executeFlip(CommandContext<ServerCommandSource> ctx, String direction) {
        ServerCommandSource source = ctx.getSource();
        try {
            int n = ClipboardEngine.flip(source.getPlayerOrThrow(), direction);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            syncGhost(source.getPlayerOrThrow());
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.flip.success", "axis", direction), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executeClear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), null);
            syncGhost(player);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clipboard.cleared"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            int n = ClipboardEngine.size(player);
            if (n == 0) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clipboard.empty"), false);
                return 1;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.clipboard.info", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    // ---- clipboard history (these routed to a selection command that never existed)

    public static int executeHistoryList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String id = player.getUuidAsString();
            var slots = dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardHistory.list(id);
            if (slots.isEmpty()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.cliphistory.empty"), false);
                return 1;
            }
            int cur = dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardHistory.cursor(id);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.cliphistory.header", "count", String.valueOf(slots.size())), false);
            for (int i = 0; i < slots.size(); i++) {
                final String slot = String.valueOf(i);
                final String blocks = String.valueOf(slots.get(i).getBlockCount());
                final String mark = i == cur ? "▸" : " ";
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                    "msg.cliphistory.entry", "mark", mark, "slot", slot, "count", blocks), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executeHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        return historyMove(ctx, id -> dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardHistory.undo(id));
    }

    public static int executeHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        return historyMove(ctx, id -> dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardHistory.redo(id));
    }

    public static int executeHistorySlot(CommandContext<ServerCommandSource> ctx) {
        int slot = IntegerArgumentType.getInteger(ctx, "index");
        return historyMove(ctx, id -> dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardHistory.select(id, slot));
    }

    public static int executeHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardHistory.clear(
                source.getPlayerOrThrow().getUuidAsString());
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.cliphistory.cleared"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    /** Moves the history cursor and makes the resulting clipboard current. */
    private static int historyMove(CommandContext<ServerCommandSource> ctx,
                                   java.util.function.Function<String, dev.buildpali.api.clipboard.Clipboard> move) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String id = player.getUuidAsString();
            var cb = move.apply(id);
            if (cb == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.cliphistory.none"));
                return 0;
            }
            BuildPaliCoreFabricMod.setPlayerClipboard(id, cb);
            syncGhost(player);
            final String slot = String.valueOf(
                dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardHistory.cursor(id));
            final String blocks = String.valueOf(cb.getBlockCount());
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.cliphistory.selected", "slot", slot, "count", blocks), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    // ---- clipboard apply (WorldEdit //hollow and //center semantics, on the clipboard)

    public static int executeApplyHollow(CommandContext<ServerCommandSource> ctx, int thickness) {
        return applyOp(ctx, p -> ClipboardEngine.applyHollow(p, thickness));
    }

    public static int executeApplyCenter(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return applyOp(ctx, p -> ClipboardEngine.applyCenter(p, pattern));
    }

    private static int applyOp(CommandContext<ServerCommandSource> ctx,
                               java.util.function.ToIntFunction<ServerPlayerEntity> op) {
        ServerCommandSource source = ctx.getSource();
        try {
            int n = op.applyAsInt(source.getPlayerOrThrow());
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            syncGhost(source.getPlayerOrThrow());
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.count.result", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }
}