package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.ButcherBrush;
import dev.buildpali.core.logic.brush.ClipboardBrush;
import dev.buildpali.core.logic.brush.CylinderBrush;
import dev.buildpali.core.logic.brush.ErosionBrush;
import dev.buildpali.core.logic.brush.ExtinguishBrush;
import dev.buildpali.core.logic.brush.FillBrush;
import dev.buildpali.core.logic.brush.GradientBrush;
import dev.buildpali.core.logic.brush.GravityBrush;
import dev.buildpali.core.logic.brush.LayerBrush;
import dev.buildpali.core.logic.brush.LineBrush;
import dev.buildpali.core.logic.brush.NoiseBrush;
import dev.buildpali.core.logic.brush.RaiseBrush;
import dev.buildpali.core.logic.brush.ScatterBrush;
import dev.buildpali.core.logic.brush.SmoothBrush;
import dev.buildpali.core.logic.brush.SnowBrush;
import dev.buildpali.core.logic.brush.SphereBrush;
import dev.buildpali.core.logic.brush.SplatterBrush;
import dev.buildpali.core.logic.brush.TextureBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BrushHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.function.BiFunction;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Brush commands - WorldEdit style brush system
 */
public final class BrushCommands {
    private static final Logger LOGGER = Logger.getLogger(BrushCommands.class.getName());

    private BrushCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        assert dispatcher != null;
        LiteralArgumentBuilder<ServerCommandSource> brush = CommandManager.literal("brush")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.brush", 2))
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "brush"));

        // /bp brush sphere <block> <radius> [h]
        addSphereCommand(brush, "sphere", true);
        // Alias: /bp brush s
        addSphereCommand(brush, "s", false);

        // /bp brush cyl <block> <radius> <height> [h]
        addCylinderCommand(brush, "cyl", true);
        // Alias: /bp brush cylinder
        addCylinderCommand(brush, "cylinder", false);

        // /bp brush smooth <radius>
        brush.then(CommandManager.literal("smooth")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "smooth"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(BrushCommands::executeBrushSmooth)
            )
        );

        // /bp brush clipboard
        brush.then(CommandManager.literal("clipboard")
            .executes(BrushCommands::executeBrushClipboard)
        );

        // /bp brush none - unbind brush
        brush.then(CommandManager.literal("none")
            .executes(BrushCommands::executeBrushUnbind)
        );

        // /bp brush apply - 현재 바라보는 블록에 브러시 적용
        brush.then(CommandManager.literal("apply")
            .executes(BrushCommands::executeBrushApply)
        );

        // /bp brush info - show current brush
        brush.then(CommandManager.literal("info")
            .executes(BrushCommands::executeBrushInfo)
        );

        // /bp brush list - list all bindings
        brush.then(CommandManager.literal("list")
            .executes(BrushCommands::executeBrushList)
        );

        // /bp brush mask <mask>
        brush.then(CommandManager.literal("mask")
            .executes(ctx -> executeBrushMask(ctx, null))
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(ctx -> executeBrushMask(ctx, StringArgumentType.getString(ctx, "mask")))
            )
        );

        // /bp brush size <size>
        brush.then(CommandManager.literal("size")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "size"))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 100))
                .executes(BrushCommands::executeBrushSize)
            )
        );

        // ========== ADDITIONAL BRUSHES ==========

        // /bp brush gravity [radius]
        addRadiusCommand(brush, "gravity", 1, 20, 5, BrushCommands::executeBrushGravity);

        // /bp brush extinguish [radius]
        addRadiusCommand(brush, "extinguish", 1, 50, 5, BrushCommands::executeBrushExtinguish);
        // Alias: /bp brush ex
        addRadiusCommand(brush, "ex", 1, 50, 5, BrushCommands::executeBrushExtinguish);

        // /bp brush raise <radius>
        brush.then(CommandManager.literal("raise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "raise"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(BrushCommands::executeBrushRaise)
            )
        );

        // /bp brush lower <radius>
        brush.then(CommandManager.literal("lower")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "lower"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(BrushCommands::executeBrushLower)
            )
        );

        // /bp brush snow <radius>
        addRadiusCommand(brush, "snow", 1, 20, 5, BrushCommands::executeBrushSnow);

        // /bp brush line <block>
        brush.then(CommandManager.literal("line")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "line"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .executes(BrushCommands::executeBrushLine)
            )
        );

        // /bp brush set <block> [radius]
        brush.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "set"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .executes(ctx -> executeBrushSet(ctx, 1))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> executeBrushSet(ctx, IntegerArgumentType.getInteger(ctx, "radius")))
                )
            )
        );

        // /bp brush butcher [radius]
        addRadiusCommand(brush, "butcher", 1, 100, 5, BrushCommands::executeBrushButcher);

        // /bp brush erosion [radius]
        addRadiusCommand(brush, "erosion", 1, 10, 3, BrushCommands::executeBrushErosion);

        // /bp brush fill [radius] [depth]
        brush.then(CommandManager.literal("fill")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "fill"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> executeBrushFill(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 1))
                    .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> executeBrushFill(ctx,
                            IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "depth")))
                    )
                )
            )
        );

        // /bp brush gradient <innerBlock> <outerBlock> <radius>
        brush.then(CommandManager.literal("gradient")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "gradient"))
            .then(CommandManager.argument("innerBlock", PatternArgumentType.pattern())
                .then(CommandManager.argument("outerBlock", PatternArgumentType.pattern())
                    .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                        .executes(BrushCommands::executeBrushGradient)
                    )
                )
            )
        );

        // /bp brush splatter <block> <radius> [intensity]
        brush.then(CommandManager.literal("splatter")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "splatter"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> executeBrushSplatter(ctx, 0.5))
                    .then(CommandManager.argument("intensity", DoubleArgumentType.doubleArg(0.1, 1.0))
                        .executes(ctx -> executeBrushSplatter(ctx, DoubleArgumentType.getDouble(ctx, "intensity")))
                    )
                )
            )
        );

        // ========== BRUSH HISTORY ==========

        // /bp brush history
        brush.then(CommandManager.literal("history")
            .executes(BrushCommands::executeBrushHistoryInfo)
            // /bp brush history undo
            .then(CommandManager.literal("undo")
                .executes(BrushCommands::executeBrushHistoryUndo))
            // /bp brush history redo
            .then(CommandManager.literal("redo")
                .executes(BrushCommands::executeBrushHistoryRedo))
            // /bp brush history clear
            .then(CommandManager.literal("clear")
                .executes(BrushCommands::executeBrushHistoryClear))
        );

        // ========== NEW BRUSHES ==========

        // /bp brush noise <type> <radius> [scale]
        brush.then(CommandManager.literal("noise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "noise"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"perlin","ridged","billow","cellular","voronoi"}) builder.suggest(t);
                    return builder.buildFuture();
                })
                .executes(ctx -> executeBrushNoise(ctx,
                        StringArgumentType.getString(ctx, "type"), 5, 1.0))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 30))
                    .executes(ctx -> executeBrushNoise(ctx,
                            StringArgumentType.getString(ctx, "type"),
                            IntegerArgumentType.getInteger(ctx, "radius"), 1.0))
                    .then(CommandManager.argument("scale", DoubleArgumentType.doubleArg(0.01, 50.0))
                        .executes(ctx -> executeBrushNoise(ctx,
                                StringArgumentType.getString(ctx, "type"),
                                IntegerArgumentType.getInteger(ctx, "radius"),
                                DoubleArgumentType.getDouble(ctx, "scale")))))));

        // /bp brush layer <topBlock> [midBlock] [baseBlock] <radius>
        brush.then(CommandManager.literal("layer")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "layer"))
            .then(CommandManager.argument("topBlock", PatternArgumentType.pattern())
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "layer"))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> executeBrushLayer(ctx,
                            PatternArgumentType.getPattern(ctx, "topBlock"), null, null,
                            IntegerArgumentType.getInteger(ctx, "radius")))
                    .then(CommandManager.argument("midBlock", PatternArgumentType.pattern())
                        .then(CommandManager.argument("baseBlock", PatternArgumentType.pattern())
                            .executes(ctx -> executeBrushLayer(ctx,
                                    PatternArgumentType.getPattern(ctx, "topBlock"),
                                    PatternArgumentType.getPattern(ctx, "midBlock"),
                                    PatternArgumentType.getPattern(ctx, "baseBlock"),
                                    IntegerArgumentType.getInteger(ctx, "radius"))))))));

        // /bp brush texture <flatBlock> <steepBlock> <radius> [slope]
        brush.then(CommandManager.literal("texture")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "texture"))
            .then(CommandManager.argument("flatBlock", PatternArgumentType.pattern())
                .then(CommandManager.argument("steepBlock", PatternArgumentType.pattern())
                    .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                        .executes(ctx -> executeBrushTexture(ctx,
                                PatternArgumentType.getPattern(ctx, "flatBlock"),
                                PatternArgumentType.getPattern(ctx, "steepBlock"),
                                IntegerArgumentType.getInteger(ctx, "radius"), 0.5))
                        .then(CommandManager.argument("slope", DoubleArgumentType.doubleArg(0.0, 1.0))
                            .executes(ctx -> executeBrushTexture(ctx,
                                    PatternArgumentType.getPattern(ctx, "flatBlock"),
                                    PatternArgumentType.getPattern(ctx, "steepBlock"),
                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                    DoubleArgumentType.getDouble(ctx, "slope"))))))));

        // /bp brush scatter <block> <radius> [density]
        brush.then(CommandManager.literal("scatter")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "scatter"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 30))
                    .executes(ctx -> executeBrushScatter(ctx,
                            PatternArgumentType.getPattern(ctx, "block"),
                            IntegerArgumentType.getInteger(ctx, "radius"), 0.3))
                    .then(CommandManager.argument("density", DoubleArgumentType.doubleArg(0.01, 1.0))
                        .executes(ctx -> executeBrushScatter(ctx,
                                PatternArgumentType.getPattern(ctx, "block"),
                                IntegerArgumentType.getInteger(ctx, "radius"),
                                DoubleArgumentType.getDouble(ctx, "density")))))));

        parent.then(brush);
    }

    private static void addSphereCommand(LiteralArgumentBuilder<ServerCommandSource> brush, String literalName, boolean includeHelp) {
        LiteralArgumentBuilder<ServerCommandSource> literal = CommandManager.literal(literalName);
        if (includeHelp) {
            literal = literal.executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "sphere"));
        }

        literal.then(CommandManager.argument("block", PatternArgumentType.pattern())
            .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(1, 100))
                .executes(ctx -> executeBrushSphere(ctx, false))
                .then(CommandManager.literal("h").executes(ctx -> executeBrushSphere(ctx, true)))
            )
        );
        brush.then(literal);
    }

    private static void addCylinderCommand(LiteralArgumentBuilder<ServerCommandSource> brush, String literalName, boolean includeHelp) {
        LiteralArgumentBuilder<ServerCommandSource> literal = CommandManager.literal(literalName);
        if (includeHelp) {
            literal = literal.executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "cyl"));
        }

        literal.then(CommandManager.argument("block", PatternArgumentType.pattern())
            .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(1, 100))
                .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 256))
                    .executes(ctx -> executeBrushCylinder(ctx, false))
                    .then(CommandManager.literal("h").executes(ctx -> executeBrushCylinder(ctx, true)))
                )
            )
        );
        brush.then(literal);
    }

    private static void addRadiusCommand(LiteralArgumentBuilder<ServerCommandSource> brush, String literalName,
                                         int min, int max, int defaultRadius,
                                         BiFunction<CommandContext<ServerCommandSource>, Integer, Integer> executor) {
        brush.then(CommandManager.literal(literalName)
            .executes(ctx -> executor.apply(ctx, defaultRadius))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(min, max))
                .executes(ctx -> executor.apply(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))
        );
    }

    private record PlayerBindingContext(String playerId, String itemId, BrushManager manager) {}

    private static PlayerBindingContext resolveBindingContext(ServerCommandSource source) throws Exception {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        String playerId = player.getUuidAsString();
        String itemId = getHeldItemId(player);

        if (itemId.equals("minecraft:air")) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.tool.no_item"));
            return null;
        }

        return new PlayerBindingContext(playerId, itemId, getBrushManager());
    }

    private static String getPlayerId(ServerCommandSource source) throws Exception {
        return source.getPlayerOrThrow().getUuidAsString();
    }


    private static BrushManager getBrushManager() {
        return BuildPaliCoreFabricMod.getBrushManager();
    }

    private static String getHeldItemId(ServerPlayerEntity player) {
        ItemStack held = player.getMainHandStack();
        if (held.isEmpty()) {
            return "minecraft:air";
        }
        return net.minecraft.registry.Registries.ITEM.getId(held.getItem()).toString();
    }

    // ========== Brush Bind Commands ==========

    private static int executeBrushSphere(CommandContext<ServerCommandSource> ctx, boolean hollow) {
        String blockName = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            // Record current state to history before change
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

    private static int executeBrushCylinder(CommandContext<ServerCommandSource> ctx, boolean hollow) {
        String blockName = PatternArgumentType.getPattern(ctx, "block");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        int height = IntegerArgumentType.getInteger(ctx, "height");
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            // Record current state to history before change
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

    private static int executeBrushSmooth(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            // Record current state to history before change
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

    private static int executeBrushClipboard(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();

        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            var clipboard = BuildPaliCoreFabricMod.getPlayerClipboard(binding.playerId());
            if (clipboard == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.no_clipboard"));
                return 0;
            }

            // Record current state to history before change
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

    // ========== Brush Management Commands ==========

    private static int executeBrushUnbind(CommandContext<ServerCommandSource> ctx) {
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

    private static int executeBrushInfo(CommandContext<ServerCommandSource> ctx) {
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

    private static int executeBrushList(CommandContext<ServerCommandSource> ctx) {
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

    private static int executeBrushMask(CommandContext<ServerCommandSource> ctx, String mask) {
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

    private static int executeBrushSize(CommandContext<ServerCommandSource> ctx) {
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

    // ========== Additional Brush Commands ==========

    private static int executeBrushGravity(CommandContext<ServerCommandSource> ctx, int radius) {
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

    private static int executeBrushExtinguish(CommandContext<ServerCommandSource> ctx, int radius) {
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

    private static int executeBrushRaise(CommandContext<ServerCommandSource> ctx) {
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

    private static int executeBrushLower(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            RaiseBrush brush = new RaiseBrush(radius, -1); // negative = lower
            if (manager.bindBrush(binding.playerId(), binding.itemId(), brush)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.lower_bound",
                    "radius", String.valueOf(radius), "item", binding.itemId()), false);
                return Command.SINGLE_SUCCESS;
            }
            source.sendError(BuildPaliCoreFabricMod.msg("msg.brush.max_bindings")); return 0;
        } catch (Exception e) { source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage())); return 0; }
    }

    private static int executeBrushSnow(CommandContext<ServerCommandSource> ctx, int radius) {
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

    private static int executeBrushLine(CommandContext<ServerCommandSource> ctx) {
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

    private static int executeBrushSet(CommandContext<ServerCommandSource> ctx, int radius) {
        String blockName = PatternArgumentType.getPattern(ctx, "block");
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;

            // Record current state to history before change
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

    private static int executeBrushButcher(CommandContext<ServerCommandSource> ctx, int radius) {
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

    private static int executeBrushErosion(CommandContext<ServerCommandSource> ctx, int radius) {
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

    private static int executeBrushFill(CommandContext<ServerCommandSource> ctx, int radius, int depth) {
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

    // ========== Brush History Commands ==========

    private static int executeBrushHistoryInfo(CommandContext<ServerCommandSource> ctx) {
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

    private static int executeBrushHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            String playerId = getPlayerId(source);

            BrushHistoryService.BrushState prevState = BrushHistoryService.undo(playerId);
            if (prevState == null) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.undo.none"), false);
                return 0;
            }

            // Restore the brush binding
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

    private static int executeBrushHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            String playerId = getPlayerId(source);

            BrushHistoryService.BrushState nextState = BrushHistoryService.redo(playerId);
            if (nextState == null) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.history.redo.none"), false);
                return 0;
            }

            // Restore the brush binding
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

    private static int executeBrushHistoryClear(CommandContext<ServerCommandSource> ctx) {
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

    // ========== Helper: Record brush change to history ==========

    private static void recordBrushChange(String playerId, String itemId) {
        BrushManager manager = getBrushManager();
        BrushTool currentBrush = manager.getPlayerBrush(playerId, itemId);
        BrushHistoryService.recordBrushChange(playerId, itemId, currentBrush);
    }

    // ========== Brush Apply ==========

    /**
     * /bp brush apply - 플레이어가 바라보는 블록 위치에 현재 브러시를 즉시 적용.
     */
    private static int executeBrushApply(CommandContext<ServerCommandSource> ctx) {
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

    // ========== Gradient Brush ==========

    private static int executeBrushGradient(CommandContext<ServerCommandSource> ctx) {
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

    // ========== Splatter Brush ==========

    private static int executeBrushSplatter(CommandContext<ServerCommandSource> ctx, double intensity) {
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

    // ── New brush executors ──────────────────────────────────────────────

    private static int executeBrushNoise(CommandContext<ServerCommandSource> ctx,
                                          String type, int radius, double scale) {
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

    private static int executeBrushLayer(CommandContext<ServerCommandSource> ctx,
                                          String topId, String midId, String baseId, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            PlayerBindingContext binding = resolveBindingContext(source);
            if (binding == null) return 0;
            recordBrushChange(binding.playerId(), binding.itemId());
            BrushManager manager = getBrushManager();
            Block top  = new FabricBlockImpl(topId);
            Block mid  = midId  != null ? new FabricBlockImpl(midId)  : null;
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

    private static int executeBrushTexture(CommandContext<ServerCommandSource> ctx,
                                            String flatId, String steepId, int radius, double slope) {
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

    private static int executeBrushScatter(CommandContext<ServerCommandSource> ctx,
                                            String blockId, int radius, double density) {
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


