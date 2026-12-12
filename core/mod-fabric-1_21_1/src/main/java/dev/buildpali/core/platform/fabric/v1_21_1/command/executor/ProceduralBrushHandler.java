package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.brush.*;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaGeneration;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.RegistryKeys;

/**
 * Handles creation and binding of advanced/procedural terrain brushes (erosion, gravity, gradient, noise, layer, texture, scatter, etc.).
 */
public final class ProceduralBrushHandler {

    private ProceduralBrushHandler() {}

    /** Binds {@code brush} to the held item and says so. */
    public static int bindSimple(CommandContext<ServerCommandSource> ctx, BrushTool brush) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            if (BrushCommandExecutor.getBrushManager().bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.bound_simple", "brush", brush.getDisplayName(),
                    "radius", String.valueOf(brush.getSize()), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    /** /bp tool brush feature <id> [radius] [density] — WorldEdit's feature brush (a tree id: its forest brush). */
    public static int executeBrushFeature(CommandContext<ServerCommandSource> ctx, int radius, int density) {
        ServerCommandSource source = ctx.getSource();
        try {
            var id = IdentifierArgumentType.getIdentifier(ctx, "id");
            var feature = source.getRegistryManager().get(RegistryKeys.CONFIGURED_FEATURE).get(id);
            if (feature == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.gen.feature.unknown", "id", id.toString()));
                return 0;
            }
            if (VanillaGeneration.writesChunksDirectly(feature)) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.gen.feature.ore", "id", id.toString()));
                return 0;
            }
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            if (manager.bindBrush(binding.playerId(), binding.itemId(), new FeatureBrush(radius, id.toString(), density))) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.feature_bound", "id", id.toString(),
                    "radius", String.valueOf(radius), "density", String.valueOf(density), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushGravity(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            GravityBrush brush = new GravityBrush(radius);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.gravity_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushExtinguish(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            ExtinguishBrush brush = new ExtinguishBrush(radius);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.extinguish_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushRaise(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            RaiseBrush brush = new RaiseBrush(radius, 1);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.raise_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushLower(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            RaiseBrush brush = new RaiseBrush(radius, -1);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.lower_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    /** /bp tool brush flatten &lt;radius&gt; [depth] — levels terrain to the clicked Y. */
    public static int executeBrushFlatten(CommandContext<ServerCommandSource> ctx, int depth) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            FlattenBrush brush = new FlattenBrush(radius, depth);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.flatten_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushSnow(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            SnowBrush brush = new SnowBrush(radius);
            brush.setMaterial(new FabricBlockImpl("minecraft:snow"));
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.snow_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushLine(CommandContext<ServerCommandSource> ctx) {
        String blockName = PatternArgumentType.getPattern(ctx, "pattern");
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            LineBrush brush = new LineBrush(new FabricBlockImpl(blockName));
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.line_bound",
                    "block", blockName, "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushButcher(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            ButcherBrush brush = new ButcherBrush(radius);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.butcher_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushErosion(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            ErosionBrush brush = new ErosionBrush(radius);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.erosion_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushFill(CommandContext<ServerCommandSource> ctx, int radius, int depth) {
        String blockName = PatternArgumentType.getPattern(ctx, "pattern");
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            FillBrush brush = new FillBrush(radius, new FabricBlockImpl(blockName), depth);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.fill_bound",
                    "block", blockName, "radius", String.valueOf(radius),
                    "depth", String.valueOf(depth), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushGradient(CommandContext<ServerCommandSource> ctx) {
        String innerBlock = PatternArgumentType.getPattern(ctx, "innerBlock");
        String outerBlock = PatternArgumentType.getPattern(ctx, "outerBlock");
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            GradientBrush brush = new GradientBrush(radius, new FabricBlockImpl(innerBlock), new FabricBlockImpl(outerBlock));
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.gradient_bound",
                    "innerBlock", innerBlock, "outerBlock", outerBlock,
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushSplatter(CommandContext<ServerCommandSource> ctx, double intensity) {
        String block = PatternArgumentType.getPattern(ctx, "pattern");
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            SplatterBrush brush = new SplatterBrush(radius, new FabricBlockImpl(block), intensity);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.splatter_bound",
                    "block", block, "radius", String.valueOf(radius),
                    "intensity", String.format("%.1f", intensity), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushNoise(CommandContext<ServerCommandSource> ctx, String type, int radius, double scale) {
        ServerCommandSource source = ctx.getSource();
        if (dev.buildpali.core.logic.edit.NoiseKind.of(type) == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                "word", type, "allowed", String.join(", ", dev.buildpali.core.logic.edit.NoiseKind.words())));
            return 0;
        }
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            NoiseBrush brush = new NoiseBrush(radius, type, scale);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.info", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.brush.noise.bound", "type", type, "radius", radius, "scale", String.format("%.2f", scale), "item", binding.itemId())), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushLayer(CommandContext<ServerCommandSource> ctx, String topId, String midId, String baseId, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            Block top = new FabricBlockImpl(topId);
            Block mid = midId != null ? new FabricBlockImpl(midId) : null;
            Block base = baseId != null ? new FabricBlockImpl(baseId) : null;
            LayerBrush brush = new LayerBrush(radius, top, mid, base);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.info", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.brush.layer.bound", "radius", radius, "top", topId, "item", binding.itemId())), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushTexture(CommandContext<ServerCommandSource> ctx, String flatId, String steepId, int radius, double slope) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            TextureBrush brush = new TextureBrush(radius, new FabricBlockImpl(flatId), new FabricBlockImpl(steepId), slope);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.info", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.brush.texture.bound", "radius", radius, "flat", flatId, "steep", steepId, "slope", String.format("%.1f", slope), "item", binding.itemId())), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }

    public static int executeBrushScatter(CommandContext<ServerCommandSource> ctx, String blockId, int radius, double density) {
        ServerCommandSource source = ctx.getSource();
        try {
            BrushCommandExecutor.PlayerBindingContext binding = BrushCommandExecutor.resolveBindingContext(source);
            if (binding == null) return 0;
            BrushCommandExecutor.recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = BrushCommandExecutor.getBrushManager();
            ScatterBrush brush = new ScatterBrush(radius, new FabricBlockImpl(blockId), density);
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.info", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.brush.scatter.bound", "radius", radius, "block", blockId, "density", String.format("%.0f%%", density*100), "item", binding.itemId())), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e)); return 0; }
    }
}