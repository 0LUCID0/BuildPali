package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.brush.*;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.ToolHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.PaintBrush;

/**
 * Executes brush commands and coordinates player tool bindings.
 */
public final class BrushCommandExecutor {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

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

    /** Binds {@code nextBrush} to {@code itemId} and pushes an undoable entry to {@link ToolHistoryService}. */
    public static boolean bindAndRecord(String playerId, String itemId, BrushTool nextBrush) {
        BrushManager manager = getBrushManager();
        if (manager == null || nextBrush == null) return false;
        BrushTool before = manager.getPlayerBrush(playerId, itemId);
        if (!manager.bindBrush(playerId, itemId, nextBrush)) return false;
        ToolHistoryService.record(playerId, "brush " + nextBrush.getBrushId(),
            () -> restoreBrush(manager, playerId, itemId, before),
            () -> restoreBrush(manager, playerId, itemId, nextBrush));
        return true;
    }

    /** Restores a primary or secondary brush binding snapshot, or unbinds when {@code brush} is null. */
    public static void restoreBrush(BrushManager manager, String playerId, String itemId, BrushTool brush) {
        if (manager == null) return;
        if (brush == null) manager.unbindBrush(playerId, itemId);
        else manager.bindBrush(playerId, itemId, brush);
    }

    // ═══════════════ CORE SHAPE BRUSHES ═══════════════

    public static int executeBrushSphere(CommandContext<ServerCommandSource> ctx, boolean hollow) throws CommandSyntaxException {
        String blockName = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = NumberArguments.brushRadiusDouble(ctx, "radius");
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            Block material = new FabricBlockImpl(blockName);
            SphereBrush brush = new SphereBrush((int) radius, material, hollow);

            if (bindAndRecord(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.sphere_bound",
                    "block", blockName, "radius", String.valueOf((int) radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            LOGGER.error("Error in executeBrushSphere", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeBrushCylinder(CommandContext<ServerCommandSource> ctx, boolean hollow) throws CommandSyntaxException {
        String blockName = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = NumberArguments.brushRadiusDouble(ctx, "radius");
        int height = NumberArguments.height(ctx, "height");
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            Block material = new FabricBlockImpl(blockName);
            CylinderBrush brush = new CylinderBrush((int) radius, height, material, hollow);

            if (bindAndRecord(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.cyl_bound",
                    "block", blockName, "radius", String.valueOf((int) radius),
                    "height", String.valueOf(height), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            LOGGER.error("Error in executeBrushCylinder", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeBrushSmooth(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        int radius = NumberArguments.brushRadius(ctx, "radius");
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            SmoothBrush brush = new SmoothBrush(radius);

            if (bindAndRecord(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.smooth_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            LOGGER.error("Error in executeBrushSmooth", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeBrushClipboard(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            var clipboard = BuildPaliCoreFabricMod.getPlayerClipboard(binding.playerId());
            // with edits still ahead, a copy among them may fill it; a dab says so when it stays empty
            if (clipboard == null && PlayerWorkQueue.getOrCreate(binding.playerId()).isIdle()) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.no_clipboard"));
                return 0;
            }

            var stamp = BasicClipboardActionHandler.stamp(source, source.getPlayerOrThrow(), options);
            if (stamp == null) return 0;
            ClipboardBrush brush = new ClipboardBrush(BuildPaliCoreFabricMod.getClipboardManager(), binding.playerId());
            brush.setStamp(stamp);

            if (bindAndRecord(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.clipboard_bound", "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            LOGGER.error("Error in executeBrushClipboard", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeBrushSet(CommandContext<ServerCommandSource> ctx, int radius) {
        String blockName = PatternArgumentType.getPattern(ctx, "pattern");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            Block material = new FabricBlockImpl(blockName);
            SphereBrush brush = new SphereBrush(radius, material, false);

            if (bindAndRecord(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.set_bound",
                    "block", blockName, "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /** /bp tool brush paint &lt;block&gt; [radius] — re-skins only the exposed surface. */
    public static int executeBrushPaint(CommandContext<ServerCommandSource> ctx, int radius) {
        String blockName = PatternArgumentType.getPattern(ctx, "pattern");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            Block material = new FabricBlockImpl(blockName);
            PaintBrush brush =
                new PaintBrush(radius, material);

            if (bindAndRecord(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.paint_bound",
                    "block", blockName, "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            } else {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings"));
                return 0;
            }
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    // ═══════════════ LIFECYCLE DELEGATES ═══════════════

    public static int executeBrushMask(CommandContext<ServerCommandSource> ctx, String mask) {
        return BrushLifecycleHandler.executeBrushMask(ctx, mask);
    }

    public static int executeBrushSize(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        return BrushLifecycleHandler.executeBrushSize(ctx);
    }

    // ═══════════════ INTERACTIVE APPLY ═══════════════

    /**
     * Synthetic binding slot for brushes configured from the editor GUI.
     * The GUI binds/applies via the {@code editor_action} C2S packet
     * ({@code ServerEditorActionHandler}), never through chat commands.
     */
    public static final String GUI_BRUSH_ITEM = "buildpali:gui_brush";

    /** The brush on the held item, as a click with it uses; without one, the brush set up in the editor GUI. */
    private static BrushTool resolveActiveBrush(ServerPlayerEntity player) {
        BrushManager mgr = getBrushManager();
        String playerId = player.getUuidAsString();
        BrushTool brush = mgr.getPlayerBrush(playerId, getHeldItemId(player));
        return brush != null ? brush : mgr.getPlayerBrush(playerId, GUI_BRUSH_ITEM);
    }

    /** {@code /bp tool brush apply} — trigger the active brush at the looked-at block (WorldEdit-style). */
    public static int executeBrushApply(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            BrushTool brush = resolveActiveBrush(player);
            if (brush == null) {
                PlayerBindingContext binding = resolveBindingContext(source);
                if (binding != null) source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", binding.itemId()));
                return 0;
            }
            BlockPos3i target = BuildPaliCoreFabricMod.getHPosTarget(player);
            if (target == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.no_target"));
                return 0;
            }
            int placed = BrushApplyExecutor.applyAt(player, brush, target);
            return placed >= 0 ? Command.SINGLE_SUCCESS : 0;
        } catch (Exception e) {
            LOGGER.error("Error in executeBrushApply", e);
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

    public static int executeBrushRaise(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        return ProceduralBrushHandler.executeBrushRaise(ctx);
    }

    public static int executeBrushLower(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        return ProceduralBrushHandler.executeBrushLower(ctx);
    }

    public static int executeBrushFlatten(CommandContext<ServerCommandSource> ctx, int depth) throws CommandSyntaxException {
        return ProceduralBrushHandler.executeBrushFlatten(ctx, depth);
    }

    public static int executeBrushSnow(CommandContext<ServerCommandSource> ctx, int radius) {
        return ProceduralBrushHandler.executeBrushSnow(ctx, radius);
    }

    public static int executeBrushLine(CommandContext<ServerCommandSource> ctx) {
        return ProceduralBrushHandler.executeBrushLine(ctx);
    }

    public static int executeBrushRemoveMobs(CommandContext<ServerCommandSource> ctx, int radius) {
        return ProceduralBrushHandler.executeBrushRemoveMobs(ctx, radius);
    }

    public static int executeBrushErosion(CommandContext<ServerCommandSource> ctx, int radius) {
        return ProceduralBrushHandler.executeBrushErosion(ctx, radius);
    }

    public static int executeBrushFill(CommandContext<ServerCommandSource> ctx, int radius, int depth) {
        return ProceduralBrushHandler.executeBrushFill(ctx, radius, depth);
    }

    public static int executeBrushGradient(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        return ProceduralBrushHandler.executeBrushGradient(ctx);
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

    public static int executeBrushScatter(CommandContext<ServerCommandSource> ctx, CommandOptions options, double density) throws CommandSyntaxException {
        return ProceduralBrushHandler.executeBrushScatter(ctx, options, density);
    }
}