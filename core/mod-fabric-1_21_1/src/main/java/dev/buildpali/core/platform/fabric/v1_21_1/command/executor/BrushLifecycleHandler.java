package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushHistoryService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles a bound brush after binding: its size and mask, its undo/redo history, and applying it directly.
 */
public final class BrushLifecycleHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

    private BrushLifecycleHandler() {}

    public static int executeBrushMask(CommandContext<ServerCommandSource> ctx, String mask) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;

            BrushTool brush = binding.manager().getPlayerBrush(binding.playerId(), binding.itemId());

            if (brush == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", binding.itemId()));
                return 0;
            }

            brush.setMask(mask);
            if (mask == null || mask.isEmpty()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.mask.cleared"), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.mask.set", "mask", mask), false);
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error in executeBrushMask", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeBrushSize(CommandContext<ServerCommandSource> ctx) {
        int size = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;

            BrushTool brush = binding.manager().getPlayerBrush(binding.playerId(), binding.itemId());

            if (brush == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", binding.itemId()));
                return 0;
            }

            brush.setSize(size);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.size.set", "size", String.valueOf(size)), false);

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error in executeBrushSize", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeBrushHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            String playerId = BrushCommandExecutor.getPlayerId(source);
            int undoCount = BrushHistoryService.getUndoCount(playerId);
            int redoCount = BrushHistoryService.getRedoCount(playerId);

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.info",
                "undo", String.valueOf(undoCount), "redo", String.valueOf(redoCount)), false);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeBrushHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            String playerId = BrushCommandExecutor.getPlayerId(source);
            BrushHistoryService.BrushState prevState = BrushHistoryService.undo(playerId);
            if (prevState == null) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.undo.none"), false);
                return 0;
            }

            BrushManager manager = BrushCommandExecutor.getBrushManager();
            if (prevState.hasBrush()) {
                manager.bindBrush(playerId, prevState.getItemId(), prevState.getBrush());
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.undo.restored",
                    "item", prevState.getItemId(), "brush", prevState.getBrush().getBrushId()), false);
            } else {
                manager.unbindBrush(playerId, prevState.getItemId());
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.undo.unbound",
                    "item", prevState.getItemId()), false);
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeBrushHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            String playerId = BrushCommandExecutor.getPlayerId(source);
            BrushHistoryService.BrushState nextState = BrushHistoryService.redo(playerId);
            if (nextState == null) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.redo.none"), false);
                return 0;
            }

            BrushManager manager = BrushCommandExecutor.getBrushManager();
            if (nextState.hasBrush()) {
                manager.bindBrush(playerId, nextState.getItemId(), nextState.getBrush());
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.redo.restored",
                    "item", nextState.getItemId(), "brush", nextState.getBrush().getBrushId()), false);
            } else {
                manager.unbindBrush(playerId, nextState.getItemId());
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.redo.unbound",
                    "item", nextState.getItemId()), false);
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeBrushHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            String playerId = BrushCommandExecutor.getPlayerId(source);
            BrushHistoryService.clearHistory(playerId);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.cleared"), false);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeBrushApply(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;

            BrushTool brush = binding.manager().getPlayerBrush(binding.playerId(), binding.itemId());
            if (brush == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", binding.itemId()));
                return 0;
            }

            ServerPlayerEntity player = source.getPlayerOrThrow();
            BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
            if (target == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.no_target"));
                return 0;
            }

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.apply",
                "x", String.valueOf(target.getX()),
                "y", String.valueOf(target.getY()),
                "z", String.valueOf(target.getZ())), false);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error in executeBrushApply", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }
}