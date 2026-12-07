package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionPackets;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardHistory;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardPool;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.util.math.BlockPos;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToIntFunction;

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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /**
     * Sends the current clipboard to the client's paste preview (an empty map clears
     * it). Only copy used to, so after a rotate, flip, clear or history step the
     * preview kept showing the old clipboard.
     */
    public static void syncGhost(ServerPlayerEntity player) {
        try {
            var cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
            if (cb != null && cb.getBlockCount() > 0) {
                ShapeBiomeGhostHelper
                    .sendClipboardGhostMapFromClipboard(player, cb);
            } else {
                VisualizerNetworkHandler
                    .sendGhostBlockMap(player, Map.of(), true);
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

    public static int executePaste(CommandContext<ServerCommandSource> ctx, boolean ignoreAir, boolean atOrigin, boolean selectPasted) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String uuid = player.getUuidAsString();
            Clipboard cb = ClipboardPool.forPaste(uuid);
            if (cb == null || cb.getBlockCount() == 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            BlockPos3i origin = atOrigin ? cb.getOrigin() : null;
            BlockPos3i target = origin != null
                ? origin
                : BlockPos3i.of(
                    (int) Math.floor(player.getX()),
                    (int) Math.floor(player.getY()),
                    (int) Math.floor(player.getZ()));
            int n = ClipboardEngine.paste(player, cb, target, ignoreAir);
            if (n == ClipboardEngine.ERR_NO_SELECTION) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            if (n == ClipboardEngine.ERR_TOO_LARGE) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
                return 0;
            }
            if (selectPasted) {
                ClipboardBounds bounds = cb.getBounds();
                BlockPos3i min = bounds.getMin();
                BlockPos3i max = bounds.getMax();
                if (min != null && max != null) {
                    BlockPos3i p1 = BlockPos3i.of(target.getX() + min.getX(), target.getY() + min.getY(), target.getZ() + min.getZ());
                    BlockPos3i p2 = BlockPos3i.of(target.getX() + max.getX(), target.getY() + max.getY(), target.getZ() + max.getZ());
                    SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(uuid);
                    if (sel != null) {
                        sel.setPos1(p1);
                        sel.setPos2(p2);
                    }
                    VisualizerNetworkHandler.sendSelectionToPlayer(
                        uuid,
                        new BlockPos(p1.getX(), p1.getY(), p1.getZ()),
                        new BlockPos(p2.getX(), p2.getY(), p2.getZ()),
                        SelectionPackets.RegionType.CUBOID);
                }
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.paste.success", "count", String.valueOf(count)), false);
            EntityClipboardHandler.pasteEntities(ctx);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }


    public static int executeRotate(CommandContext<ServerCommandSource> ctx, String axis) {
        int angle = IntegerArgumentType.getInteger(ctx, "angle");
        ServerCommandSource source = ctx.getSource();
        String normAxis = axis == null ? "y" : axis.trim().toLowerCase(Locale.ROOT);
        if (!"x".equals(normAxis) && !"y".equals(normAxis) && !"z".equals(normAxis)) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                "word", "axis=" + axis, "allowed", "x, y, z"));
            return 0;
        }
        try {
            int n = ClipboardEngine.rotate(source.getPlayerOrThrow(), angle, normAxis);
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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /**
     * Resolves {@code "me"} / empty flip direction to the player's viewing direction ("up"/"down" when looking
     * steeply up or down, otherwise their horizontal facing direction).
     */
    public static String resolveFlipDirection(String direction, String horizontalFacingName, float pitch) {
        if (direction == null || direction.isBlank() || "me".equalsIgnoreCase(direction.trim())) {
            if (pitch <= -45.0f) return "up";
            if (pitch >= 45.0f) return "down";
            return horizontalFacingName != null && !horizontalFacingName.isBlank() ? horizontalFacingName : "east";
        }
        return direction;
    }

    public static int executeScale(CommandContext<ServerCommandSource> ctx) {
        double factor = DoubleArgumentType.getDouble(ctx, "factor");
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
                "factor", String.format(Locale.ROOT, "%.2f", factor), "count", String.valueOf(n)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeFlip(CommandContext<ServerCommandSource> ctx, String direction) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String resolved = resolveFlipDirection(direction, player.getHorizontalFacing().getName(), player.getPitch());
            int n = ClipboardEngine.flip(player, resolved);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            syncGhost(player);
            final String axis = resolved;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.flip.success", "axis", axis), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    // ---- clipboard history (these routed to a selection command that never existed)

    public static int executeHistoryList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String id = player.getUuidAsString();
            var slots = ClipboardHistory.list(id);
            if (slots.isEmpty()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.cliphistory.empty"), false);
                return 1;
            }
            int cur = ClipboardHistory.cursor(id);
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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        return historyMove(ctx, id -> ClipboardHistory.undo(id));
    }

    public static int executeHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        return historyMove(ctx, id -> ClipboardHistory.redo(id));
    }

    public static int executeHistorySlot(CommandContext<ServerCommandSource> ctx) {
        int slot = IntegerArgumentType.getInteger(ctx, "index");
        return historyMove(ctx, id -> ClipboardHistory.select(id, slot));
    }

    public static int executeHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ClipboardHistory.clear(
                source.getPlayerOrThrow().getUuidAsString());
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.cliphistory.cleared"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /** Moves the history cursor and makes the resulting clipboard current. */
    private static int historyMove(CommandContext<ServerCommandSource> ctx,
                                   Function<String, Clipboard> move) {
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
                ClipboardHistory.cursor(id));
            final String blocks = String.valueOf(cb.getBlockCount());
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.cliphistory.selected", "slot", slot, "count", blocks), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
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
                               ToIntFunction<ServerPlayerEntity> op) {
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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }
}