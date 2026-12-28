package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.ToolHistoryService;
import java.util.Objects;
import net.minecraft.server.command.ServerCommandSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles a bound brush after binding: its size and mask (with tool history tracking) and direct application.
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

            String beforeMask = brush.getMask();
            brush.setMask(mask);
            if (!Objects.equals(beforeMask, mask)) {
                String label = mask == null || mask.isEmpty() ? "mask off" : "mask " + mask;
                ToolHistoryService.record(binding.playerId(), label,
                    () -> brush.setMask(beforeMask), () -> brush.setMask(mask));
            }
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

    public static int executeBrushSize(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        int size = NumberArguments.brushRadius(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;

            BrushTool brush = binding.manager().getPlayerBrush(binding.playerId(), binding.itemId());

            if (brush == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", binding.itemId()));
                return 0;
            }

            int beforeSize = brush.getSize();
            brush.setSize(size);
            if (beforeSize != size) {
                ToolHistoryService.record(binding.playerId(), "size " + size,
                    () -> brush.setSize(beforeSize), () -> brush.setSize(size));
            }
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.size.set", "size", String.valueOf(size)), false);

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.error("Error in executeBrushSize", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }
}
