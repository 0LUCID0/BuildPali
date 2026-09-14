package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.brush.*;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BrushHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.logging.Level;
import java.util.logging.Logger;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.PaintBrush;

/**
 * Executes brush commands and coordinates player tool bindings.
 */
public final class BrushCommandExecutor {
    private static final Logger LOGGER = Logger.getLogger(BrushCommandExecutor.class.getName());

    private BrushCommandExecutor() {}

    public record PlayerBindingContext(String playerId, String itemId, BrushManager manager) {}

    public static PlayerBindingContext resolveBindingContext(ServerCommandSource source) throws Exception {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        String playerId = player.getUuidAsString();
        String itemId = getHeldItemId(player);

        if (itemId.equals("minecraft:air")) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.tool.no_item"));
            return null;
        }

        return new PlayerBindingContext(playerId, itemId, getBrushManager());
    }

    public static String getPlayerId(ServerCommandSource source) throws Exception {
        return source.getPlayerOrThrow().getUuidAsString();
    }

    public static BrushManager getBrushManager() {
        return BuildPaliCoreFabricMod.getBrushManager();
    }

    public static String getHeldItemId(ServerPlayerEntity player) {
        ItemStack held = player.getMainHandStack();
        if (held.isEmpty()) {
            return "minecraft:air";
        }
        return Registries.ITEM.getId(held.getItem()).toString();
    }

    public static void recordBrushChange(String playerId, String itemId) {
        BrushManager manager = getBrushManager();
        BrushTool currentBrush = manager.getPlayerBrush(playerId, itemId);
        BrushHistoryService.recordBrushChange(playerId, itemId, currentBrush);
    }

    // ═══════════════ CORE SHAPE BRUSHES ═══════════════

    public static int executeBrushSphere(CommandContext<ServerCommandSource> ctx, boolean hollow) {
        String blockName = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            recordBrushChange(binding.playerId(), binding.itemId());

            BrushManager manager = getBrushManager();
            Block material = new FabricBlockImpl(blockName);
            SphereBrush brush = new SphereBrush((int) radius, material, hollow);

            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.sphere_bound",
                    "block", blockName, "radius", String.valueOf((int) radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeBrushSphere", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushCylinder(CommandContext<ServerCommandSource> ctx, boolean hollow) {
        String blockName = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        int height = IntegerArgumentType.getInteger(ctx, "height");
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            recordBrushChange(binding.playerId(), binding.itemId());

            BrushManager manager = getBrushManager();
            Block material = new FabricBlockImpl(blockName);
            CylinderBrush brush = new CylinderBrush((int) radius, height, material, hollow);

            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.cyl_bound",
                    "block", blockName, "radius", String.valueOf((int) radius),
                    "height", String.valueOf(height), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeBrushCylinder", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushSmooth(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            recordBrushChange(binding.playerId(), binding.itemId());

            BrushManager manager = getBrushManager();
            SmoothBrush brush = new SmoothBrush(radius);

            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.smooth_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeBrushSmooth", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushClipboard(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            var clipboard = BuildPaliCoreFabricMod.getPlayerClipboard(binding.playerId());
            if (clipboard == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.no_clipboard"));
                return 0;
            }

            recordBrushChange(binding.playerId(), binding.itemId());

            BrushManager manager = getBrushManager();
            ClipboardBrush brush = new ClipboardBrush(BuildPaliCoreFabricMod.getClipboardManager(), binding.playerId());

            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.clipboard_bound", "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeBrushClipboard", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushSet(CommandContext<ServerCommandSource> ctx, int radius) {
        String blockName = PatternArgumentType.getPattern(ctx, "block");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            recordBrushChange(binding.playerId(), binding.itemId());

            BrushManager manager = binding.manager();
            Block material = new FabricBlockImpl(blockName);
            SphereBrush brush = new SphereBrush(radius, material, false);

            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.set_bound",
                    "block", blockName, "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    /** /bp brush paint &lt;block&gt; [radius] — re-skins only the exposed surface. */
    public static int executeBrushPaint(CommandContext<ServerCommandSource> ctx, int radius) {
        String blockName = PatternArgumentType.getPattern(ctx, "block");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            recordBrushChange(binding.playerId(), binding.itemId());

            BrushManager manager = binding.manager();
            Block material = new FabricBlockImpl(blockName);
            PaintBrush brush =
                new PaintBrush(radius, material);

            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.paint_bound",
                    "block", blockName, "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    // ═══════════════ LIFECYCLE DELEGATES ═══════════════

    public static int executeBrushUnbind(CommandContext<ServerCommandSource> ctx) {
        return BrushLifecycleHandler.executeBrushUnbind(ctx);
    }

    public static int executeBrushInfo(CommandContext<ServerCommandSource> ctx) {
        return BrushLifecycleHandler.executeBrushInfo(ctx);
    }

    public static int executeBrushList(CommandContext<ServerCommandSource> ctx) {
        return BrushLifecycleHandler.executeBrushList(ctx);
    }

    public static int executeBrushMask(CommandContext<ServerCommandSource> ctx, String mask) {
        return BrushLifecycleHandler.executeBrushMask(ctx, mask);
    }

    public static int executeBrushSize(CommandContext<ServerCommandSource> ctx) {
        return BrushLifecycleHandler.executeBrushSize(ctx);
    }

    public static int executeBrushHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        return BrushLifecycleHandler.executeBrushHistoryInfo(ctx);
    }

    public static int executeBrushHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        return BrushLifecycleHandler.executeBrushHistoryUndo(ctx);
    }

    public static int executeBrushHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        return BrushLifecycleHandler.executeBrushHistoryRedo(ctx);
    }

    public static int executeBrushHistoryClear(CommandContext<ServerCommandSource> ctx) {
        return BrushLifecycleHandler.executeBrushHistoryClear(ctx);
    }

    // ═══════════════ INTERACTIVE APPLY ═══════════════

    /**
     * Synthetic binding slot for brushes configured from the editor GUI.
     * The GUI binds/applies via the {@code editor_action} C2S packet
     * ({@code ServerEditorActionHandler}), never through chat commands.
     */
    public static final String GUI_BRUSH_ITEM = "buildpali:gui_brush";

    private static BrushTool resolveActiveBrush(ServerPlayerEntity player) {
        BrushManager mgr = getBrushManager();
        String playerId = player.getUuidAsString();
        BrushTool brush = mgr.getPlayerBrush(playerId, GUI_BRUSH_ITEM);
        if (brush == null) brush = mgr.getPlayerBrush(playerId, getHeldItemId(player));
        return brush;
    }

    /** {@code /bp brush apply} — trigger the active brush at the looked-at block (WorldEdit-style). */
    public static int executeBrushApply(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            BrushTool brush = resolveActiveBrush(player);
            if (brush == null) {
                return BrushLifecycleHandler.executeBrushApply(ctx);
            }
            BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
            if (target == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.no_target"));
                return 0;
            }
            int placed = BrushApplyExecutor.applyAt(player, brush, target);
            return placed >= 0 ? Command.SINGLE_SUCCESS : 0;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeBrushApply", e);
            return 0;
        }
    }

    // ═══════════════ PROCEDURAL BRUSH DELEGATES ═══════════════

    public static int executeBrushGravity(CommandContext<ServerCommandSource> ctx, int radius) {
        return ProceduralBrushHandler.executeBrushGravity(ctx, radius);
    }

    public static int executeBrushExtinguish(CommandContext<ServerCommandSource> ctx, int radius) {
        return ProceduralBrushHandler.executeBrushExtinguish(ctx, radius);
    }

    public static int executeBrushRaise(CommandContext<ServerCommandSource> ctx) {
        return ProceduralBrushHandler.executeBrushRaise(ctx);
    }

    public static int executeBrushLower(CommandContext<ServerCommandSource> ctx) {
        return ProceduralBrushHandler.executeBrushLower(ctx);
    }

    public static int executeBrushFlatten(CommandContext<ServerCommandSource> ctx, int depth) {
        return ProceduralBrushHandler.executeBrushFlatten(ctx, depth);
    }

    public static int executeBrushSnow(CommandContext<ServerCommandSource> ctx, int radius) {
        return ProceduralBrushHandler.executeBrushSnow(ctx, radius);
    }

    public static int executeBrushLine(CommandContext<ServerCommandSource> ctx) {
        return ProceduralBrushHandler.executeBrushLine(ctx);
    }

    public static int executeBrushButcher(CommandContext<ServerCommandSource> ctx, int radius) {
        return ProceduralBrushHandler.executeBrushButcher(ctx, radius);
    }

    public static int executeBrushErosion(CommandContext<ServerCommandSource> ctx, int radius) {
        return ProceduralBrushHandler.executeBrushErosion(ctx, radius);
    }

    public static int executeBrushFill(CommandContext<ServerCommandSource> ctx, int radius, int depth) {
        return ProceduralBrushHandler.executeBrushFill(ctx, radius, depth);
    }

    public static int executeBrushGradient(CommandContext<ServerCommandSource> ctx) {
        return ProceduralBrushHandler.executeBrushGradient(ctx);
    }

    public static int executeBrushSplatter(CommandContext<ServerCommandSource> ctx, double intensity) {
        return ProceduralBrushHandler.executeBrushSplatter(ctx, intensity);
    }

    public static int executeBrushNoise(CommandContext<ServerCommandSource> ctx, String type, int radius, double scale) {
        return ProceduralBrushHandler.executeBrushNoise(ctx, type, radius, scale);
    }

    public static int executeBrushLayer(CommandContext<ServerCommandSource> ctx, String topId, String midId, String baseId, int radius) {
        return ProceduralBrushHandler.executeBrushLayer(ctx, topId, midId, baseId, radius);
    }

    public static int executeBrushTexture(CommandContext<ServerCommandSource> ctx, String flatId, String steepId, int radius, double slope) {
        return ProceduralBrushHandler.executeBrushTexture(ctx, flatId, steepId, radius, slope);
    }

    public static int executeBrushScatter(CommandContext<ServerCommandSource> ctx, String blockId, int radius, double density) {
        return ProceduralBrushHandler.executeBrushScatter(ctx, blockId, radius, density);
    }
}