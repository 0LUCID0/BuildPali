package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.*;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BrushHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;
import java.util.function.BiFunction;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class BrushCommandExecutor {
    private static final Logger LOGGER = Logger.getLogger(BrushCommandExecutor.class.getName());

    private BrushCommandExecutor() {}

    public static record PlayerBindingContext(String playerId, String itemId, BrushManager manager) {}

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

    public static int executeBrushUnbind(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            BrushManager manager = binding.manager();
            var removed = manager.unbindBrush(binding.playerId(), binding.itemId());

            if (removed != null) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.unbound", "item", binding.itemId()), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", binding.itemId()), false);
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeBrushUnbind", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            BrushTool brush = binding.manager().getPlayerBrush(binding.playerId(), binding.itemId());

            if (brush != null) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.info.header", "item", binding.itemId()), false);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.info.type", "type", brush.getBrushId()), false);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.info.size", "size", String.valueOf(brush.getSize())), false);
                if (brush.getMaterial() != null) {
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.info.material", "material", brush.getMaterial().getId()), false);
                }
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", binding.itemId()), false);
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeBrushInfo", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            String playerId = getPlayerId(source);

            Map<String, BrushManager.BrushBinding> bindings = getBrushManager().getPlayerBindings(playerId);

            if (bindings == null || bindings.isEmpty()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.list.empty"), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.list.header", "count", String.valueOf(bindings.size())), false);
                for (var entry : bindings.entrySet()) {
                    String item = entry.getKey();
                    BrushTool b = entry.getValue().getBrush();
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.list.entry",
                        "item", item, "type", b.getBrushId(), "size", String.valueOf(b.getSize())), false);
                }
            }

            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in executeBrushList", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushMask(CommandContext<ServerCommandSource> ctx, String mask) {
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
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
            LOGGER.log(Level.SEVERE, "Error in executeBrushMask", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushSize(CommandContext<ServerCommandSource> ctx) {
        int size = IntegerArgumentType.getInteger(ctx, "size");
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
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
            LOGGER.log(Level.SEVERE, "Error in executeBrushSize", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushGravity(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            GravityBrush brush = new GravityBrush(radius);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.gravity_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushExtinguish(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            ExtinguishBrush brush = new ExtinguishBrush(radius);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.extinguish_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushRaise(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            RaiseBrush brush = new RaiseBrush(radius, 1);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.raise_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushLower(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            RaiseBrush brush = new RaiseBrush(radius, -1);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.lower_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushSnow(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            SnowBrush brush = new SnowBrush(radius);
            brush.setMaterial(new FabricBlockImpl("minecraft:snow"));
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.snow_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushLine(CommandContext<ServerCommandSource> ctx) {
        String blockName = PatternArgumentType.getPattern(ctx, "block");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            LineBrush brush = new LineBrush(new FabricBlockImpl(blockName));
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.line_bound",
                    "block", blockName, "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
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

    public static int executeBrushButcher(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            ButcherBrush brush = new ButcherBrush(radius);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.butcher_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushErosion(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            ErosionBrush brush = new ErosionBrush(radius);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.erosion_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushFill(CommandContext<ServerCommandSource> ctx, int radius, int depth) {
        String blockName = PatternArgumentType.getPattern(ctx, "block");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            FillBrush brush = new FillBrush(radius, new FabricBlockImpl(blockName), depth);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.fill_bound",
                    "block", blockName, "radius", String.valueOf(radius),
                    "depth", String.valueOf(depth), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushHistoryInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            String playerId = getPlayerId(source);

            int undoCount = BrushHistoryService.getUndoCount(playerId);
            int redoCount = BrushHistoryService.getRedoCount(playerId);

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.info",
                "undo", String.valueOf(undoCount), "redo", String.valueOf(redoCount)), false);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            String playerId = getPlayerId(source);

            BrushHistoryService.BrushState prevState = BrushHistoryService.undo(playerId);
            if (prevState == null) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.undo.none"), false);
                return 0;
            }

            BrushManager manager = getBrushManager();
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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            String playerId = getPlayerId(source);

            BrushHistoryService.BrushState nextState = BrushHistoryService.redo(playerId);
            if (nextState == null) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.redo.none"), false);
                return 0;
            }

            BrushManager manager = getBrushManager();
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
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            String playerId = getPlayerId(source);

            BrushHistoryService.clearHistory(playerId);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.cleared"), false);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushApply(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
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
            LOGGER.log(Level.SEVERE, "Error in executeBrushApply", e);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int executeBrushGradient(CommandContext<ServerCommandSource> ctx) {
        String innerBlock = PatternArgumentType.getPattern(ctx, "innerBlock");
        String outerBlock = PatternArgumentType.getPattern(ctx, "outerBlock");
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            GradientBrush brush = new GradientBrush(radius, new FabricBlockImpl(innerBlock), new FabricBlockImpl(outerBlock));
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.gradient_bound",
                    "innerBlock", innerBlock, "outerBlock", outerBlock,
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushSplatter(CommandContext<ServerCommandSource> ctx, double intensity) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            SplatterBrush brush = new SplatterBrush(radius, new FabricBlockImpl(block), intensity);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.splatter_bound",
                    "block", block, "radius", String.valueOf(radius),
                    "intensity", String.format("%.1f", intensity), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushNoise(CommandContext<ServerCommandSource> ctx, String type, int radius, double scale) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            NoiseBrush brush = new NoiseBrush(radius, type, scale);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.info",
                    "message", "Noise brush [" + type + "] r=" + radius + " scale=" + String.format("%.2f", scale)
                        + " → " + binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushLayer(CommandContext<ServerCommandSource> ctx, String topId, String midId, String baseId, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            Block top = new FabricBlockImpl(topId);
            Block mid = midId != null ? new FabricBlockImpl(midId) : null;
            Block base = baseId != null ? new FabricBlockImpl(baseId) : null;
            LayerBrush brush = new LayerBrush(radius, top, mid, base);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.info",
                    "message", "Layer brush r=" + radius + " top=" + topId + " → " + binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushTexture(CommandContext<ServerCommandSource> ctx, String flatId, String steepId, int radius, double slope) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            TextureBrush brush = new TextureBrush(radius, new FabricBlockImpl(flatId), new FabricBlockImpl(steepId), slope);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.info",
                    "message", "Texture brush r=" + radius + " flat=" + flatId + " steep=" + steepId
                        + " slope=" + String.format("%.1f", slope) + " → " + binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    public static int executeBrushScatter(CommandContext<ServerCommandSource> ctx, String blockId, int radius, double density) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            ScatterBrush brush = new ScatterBrush(radius, new FabricBlockImpl(blockId), density);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.info",
                    "message", "Scatter brush r=" + radius + " block=" + blockId
                        + " density=" + String.format("%.0f%%", density*100) + " → " + binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }
}
