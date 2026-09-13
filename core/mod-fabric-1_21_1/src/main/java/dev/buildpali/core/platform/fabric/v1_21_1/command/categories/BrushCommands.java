package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushCommandExecutor;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import java.util.function.BiFunction;

public final class BrushCommands {

    private BrushCommands() {}

    private static int bindCircle(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, int radius, boolean filled) {
        try {
            var pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(PatternArgumentType.getPattern(ctx, "pattern"),
                dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver::resolveBlock);
            return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.platform.fabric.v1_21_1.command.executor.CircleBrush(radius, pattern, filled));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid pattern: " + e.getMessage()));
            return 0;
        }
    }

    /** /bp brush save: the held item's brush to buildpali/brushes/&lt;name&gt;.bpbrush. */
    private static int saveBrush(CommandContext<ServerCommandSource> ctx, String name) {
        var player = ctx.getSource().getPlayer();
        var manager = BrushCommandExecutor.getBrushManager();
        if (player == null || manager == null) return 0;
        if (!dev.buildpali.core.platform.fabric.v1_21_1.service.BrushRecipes.validName(name)) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.brush.saved.bad_name", "name", name));
            return 0;
        }
        String item = net.minecraft.registry.Registries.ITEM.getId(player.getMainHandStack().getItem()).toString();
        var brush = manager.getPlayerBrush(player.getUuidAsString(), item);
        if (brush == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", item));
            return 0;
        }
        var lines = dev.buildpali.core.platform.fabric.v1_21_1.service.BrushRecipes.recipe(player, item, brush);
        if (lines == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.brush.saved.no_recipe", "item", item));
            return 0;
        }
        try {
            dev.buildpali.core.platform.fabric.v1_21_1.service.BrushRecipes.save(name, brush.getDisplayName(), lines);
        } catch (java.io.IOException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.saved.saved",
            "name", name, "brush", brush.getDisplayName(), "lines", String.valueOf(lines.size())), false);
        return 1;
    }

    /** /bp brush load: a saved brush bound to the item in hand, by running its brush lines. */
    private static int loadBrush(CommandContext<ServerCommandSource> ctx, String name) {
        if (ctx.getSource().getPlayer() == null) return 0;
        int ran;
        try {
            ran = dev.buildpali.core.platform.fabric.v1_21_1.service.BrushRecipes.load(ctx.getSource(), name);
        } catch (java.io.IOException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
        if (ran < 0) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.brush.saved.unknown", "name", name));
            return 0;
        }
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.saved.loaded",
            "name", name, "lines", String.valueOf(ran)), false);
        return ran > 0 ? 1 : 0;
    }

    /** /bp brush saved: the saved brushes, each with a load to click. */
    private static int listSavedBrushes(CommandContext<ServerCommandSource> ctx) {
        var saved = dev.buildpali.core.platform.fabric.v1_21_1.service.BrushRecipes.saved();
        if (saved.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.saved.none"), false);
            return 0;
        }
        net.minecraft.text.MutableText out = BuildPaliCoreFabricMod.msg("msg.brush.saved.title", "count", String.valueOf(saved.size()));
        saved.forEach((name, desc) -> {
            String cmd = "/bp brush load " + name;
            out.append(net.minecraft.text.Text.literal("\n "))
                .append(net.minecraft.text.Text.literal("[" + name + "]").formatted(net.minecraft.util.Formatting.AQUA)
                    .styled(st -> st.withClickEvent(new net.minecraft.text.ClickEvent(net.minecraft.text.ClickEvent.Action.RUN_COMMAND, cmd))
                        .withHoverEvent(new net.minecraft.text.HoverEvent(net.minecraft.text.HoverEvent.Action.SHOW_TEXT,
                            net.minecraft.text.Text.literal(cmd)))))
                .append(net.minecraft.text.Text.literal(" " + desc).formatted(net.minecraft.util.Formatting.GRAY));
        });
        ctx.getSource().sendFeedback(() -> out, false);
        return saved.size();
    }

    /** /bp brush smask (source) or /bp brush transform on the held item's brush; "none" takes it off. */
    private static int setBrushExtra(CommandContext<ServerCommandSource> ctx, boolean source, String value) {
        var player = ctx.getSource().getPlayer();
        var manager = BrushCommandExecutor.getBrushManager();
        if (player == null || manager == null) return 0;
        String item = net.minecraft.registry.Registries.ITEM.getId(player.getMainHandStack().getItem()).toString();
        var brush = manager.getPlayerBrush(player.getUuidAsString(), item);
        if (brush == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", item));
            return 0;
        }
        String v = value.trim();
        boolean off = v.equalsIgnoreCase("none");
        try {
            if (source) {
                if (!off) dev.buildpali.core.logic.edit.mask.MaskParser.parse(v);   // refused now, not at the dab
                dev.buildpali.core.platform.fabric.v1_21_1.service.BrushExtras.setSourceMask(brush, off ? null : v);
            } else {
                dev.buildpali.core.platform.fabric.v1_21_1.service.BrushExtras.setTransform(brush,
                    off ? null : dev.buildpali.core.logic.brush.BrushTransform.parse(v));
            }
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
        String key = (source ? "msg.brush.smask" : "msg.brush.transform") + (off ? ".cleared" : ".set");
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(key, "value", v, "item", item), false);
        return 1;
    }

    /** Runs the brush line, then moves what it bound to the held item's left click; the right-click brush stays. */
    private static int bindSecondary(CommandContext<ServerCommandSource> ctx, CommandDispatcher<ServerCommandSource> dispatcher,
                                     String line) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = ctx.getSource().getPlayer();
        var manager = BrushCommandExecutor.getBrushManager();
        if (player == null || manager == null) return 0;
        var held = player.getMainHandStack();
        if (held.isEmpty()) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.tool.no_item"));
            return 0;
        }
        String id = player.getUuidAsString();
        String item = net.minecraft.registry.Registries.ITEM.getId(held.getItem()).toString();
        var right = manager.getPlayerBrush(id, item);
        dispatcher.execute("bp brush " + line, ctx.getSource());
        var made = manager.getPlayerBrush(id, item);
        if (made == null || made == right) return 0;   // the brush line failed and said why
        manager.bindBrush(id, item + dev.buildpali.core.platform.fabric.v1_21_1.event.BrushEventHandler.SECONDARY, made);
        if (right != null) manager.bindBrush(id, item, right);
        else manager.unbindBrush(id, item);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.secondary", "brush", made.getDisplayName(), "item", item), false);
        return 1;
    }

    private static int bindItem(CommandContext<ServerCommandSource> ctx, int radius, int density, String faceName) {
        var id = net.minecraft.command.argument.IdentifierArgumentType.getIdentifier(ctx, "item");
        var item = net.minecraft.registry.Registries.ITEM.getOrEmpty(id).orElse(null);
        net.minecraft.util.math.Direction face = net.minecraft.util.math.Direction.byName(faceName);
        if (item == null || item == net.minecraft.item.Items.AIR || face == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                item == null || item == net.minecraft.item.Items.AIR ? "No item called " + id : "A face is up, down, north, south, east or west: " + faceName));
            return 0;
        }
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
            new dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ItemUseBrush(radius, item, density, face));
    }

    private static int bindShatter(CommandContext<ServerCommandSource> ctx, String patternSpec, int radius, int pieces) {
        try {
            var pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(patternSpec,
                dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver::resolveBlock);
            return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.logic.brush.ShatterBrush(radius, pattern, pieces));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid pattern: " + e.getMessage()));
            return 0;
        }
    }

    private static int bindImage(CommandContext<ServerCommandSource> ctx, int radius) {
        String file = StringArgumentType.getString(ctx, "file");
        try {
            return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.logic.brush.ImageBrush(radius, file,
                    dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps.loadArgb(file)));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    private static int bindSurfaceSpline(CommandContext<ServerCommandSource> ctx, int radius, double tension) {
        try {
            var pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(PatternArgumentType.getPattern(ctx, "pattern"),
                dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver::resolveBlock);
            return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.logic.brush.SurfaceSplineBrush(pattern, radius, tension));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid pattern: " + e.getMessage()));
            return 0;
        }
    }

    private static int bindSpline(CommandContext<ServerCommandSource> ctx, int size) {
        try {
            var pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(PatternArgumentType.getPattern(ctx, "pattern"),
                dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver::resolveBlock);
            return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.logic.brush.SplineBrush(pattern, size));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid pattern: " + e.getMessage()));
            return 0;
        }
    }

    private static int bindCatenary(CommandContext<ServerCommandSource> ctx, double slack, int size, String flags) {
        if (!flags.isEmpty() && !flags.matches("-[hs]+")) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Flags are -h (hollow) and -s (chain): " + flags));
            return 0;
        }
        try {
            var pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(PatternArgumentType.getPattern(ctx, "pattern"),
                dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver::resolveBlock);
            return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.logic.brush.CatenaryBrush(pattern, slack, size, flags.contains("h"), flags.contains("s")));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid pattern: " + e.getMessage()));
            return 0;
        }
    }

    private static int bindStencil(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, int radius, boolean onlyWhite) {
        String image = StringArgumentType.getString(ctx, "image");
        try {
            double[][] grey = dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps.load(image);
            var pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(PatternArgumentType.getPattern(ctx, "pattern"),
                dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver::resolveBlock);
            return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.logic.brush.StencilBrush(radius, pattern, image, grey, onlyWhite));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Stencil brush: " + e.getMessage()));
            return 0;
        }
    }

    private static int bindSurface(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, int radius) {
        try {
            return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.logic.brush.SurfaceBrush(radius, dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
                    PatternArgumentType.getPattern(ctx, "pattern"),
                    dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver::resolveBlock)));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid pattern: " + e.getMessage()));
            return 0;
        }
    }

    private static int bindRecursive(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, int radius) {
        String spec = PatternArgumentType.getPattern(ctx, "pattern");
        dev.buildpali.api.edit.pattern.Pattern pattern;
        try {
            pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(spec,
                dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver::resolveBlock);
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid pattern: " + e.getMessage()));
            return 0;
        }
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
            new dev.buildpali.core.logic.brush.RecursiveBrush(radius, pattern));
    }

    private static int bindHeightmap(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, int radius, int intensity, String flags) {
        String image = StringArgumentType.getString(ctx, "image");
        double[][] grey;
        try {
            grey = dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps.load(image);
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Heightmap brush: " + e.getMessage()));
            return 0;
        }
        var mode = flags.contains("-e") ? dev.buildpali.core.logic.brush.HeightmapBrush.Mode.ERASE
            : flags.contains("-f") ? dev.buildpali.core.logic.brush.HeightmapBrush.Mode.FLATTEN
            : dev.buildpali.core.logic.brush.HeightmapBrush.Mode.RAISE;
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
            new dev.buildpali.core.logic.brush.HeightmapBrush(radius, image, grey, intensity, mode, flags.contains("-r")));
    }

    private static int bindDeform(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, int radius, String expression) {
        dev.buildpali.core.logic.brush.DeformBrush brush;
        try {
            brush = new dev.buildpali.core.logic.brush.DeformBrush(radius, expression);
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", "Invalid deform: " + e.getMessage()));
            return 0;
        }
        return dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx, brush);
    }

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
                .executes(BrushCommandExecutor::executeBrushSmooth)
            )
        );

        // /bp brush clipboard
        brush.then(CommandManager.literal("clipboard")
            .executes(BrushCommandExecutor::executeBrushClipboard)
        );

        // /bp brush none - unbind brush
        brush.then(CommandManager.literal("none")
            .executes(BrushCommandExecutor::executeBrushUnbind)
        );

        // /bp brush primary <brush ...> and /bp brush secondary <brush ...> — FastAsyncWorldEdit's /primary and
        //     /secondary: one item, a brush on right click and another on left click (left click then paints
        //     instead of breaking). primary is the usual binding; secondary moves what the brush line binds to
        //     left click and keeps the right-click brush.
        brush.then(CommandManager.literal("primary")
            .then(CommandManager.argument("brush", StringArgumentType.greedyString())
                .executes(ctx -> dispatcher.execute("bp brush " + StringArgumentType.getString(ctx, "brush"), ctx.getSource()))));
        brush.then(CommandManager.literal("secondary")
            .then(CommandManager.argument("brush", StringArgumentType.greedyString())
                .executes(ctx -> bindSecondary(ctx, dispatcher, StringArgumentType.getString(ctx, "brush")))));

        // /bp brush smask <mask|none> — FastAsyncWorldEdit's /smask: what the held brush sees (blocks the mask
        //     doesn't match read as air); its own mask stays what it may change
        brush.then(CommandManager.literal("smask")
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(ctx -> setBrushExtra(ctx, true, StringArgumentType.getString(ctx, "mask")))));
        // /bp brush transform <steps|none> — FastAsyncWorldEdit's /transform: where the held brush's writes go
        //     (offset x y z; spread d; scale s; rotate deg — ";" between steps)
        brush.then(CommandManager.literal("transform")
            .then(CommandManager.argument("transform", StringArgumentType.greedyString())
                .suggests((ctx, b) -> net.minecraft.command.CommandSource.suggestMatching(
                    java.util.List.of("none", "offset 0 1 0", "spread 2", "scale 2", "rotate 90"), b))
                .executes(ctx -> setBrushExtra(ctx, false, StringArgumentType.getString(ctx, "transform")))));

        // /bp brush scroll <none|size|range|target|targetoffset> — FastAsyncWorldEdit's /scroll: with the held
        //     item, the mouse wheel changes the brush size (or the tool range, target, offset) instead of the slot
        brush.then(CommandManager.literal("scroll")
            .then(CommandManager.argument("action", StringArgumentType.word())
                .suggests((ctx, b) -> net.minecraft.command.CommandSource.suggestMatching(
                    java.util.List.of("none", "size", "range", "target", "targetoffset"), b))
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayer();
                    if (player == null) return 0;
                    var held = player.getMainHandStack();
                    if (held.isEmpty()) {
                        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.tool.no_item"));
                        return 0;
                    }
                    String name = StringArgumentType.getString(ctx, "action");
                    var action = dev.buildpali.core.platform.fabric.v1_21_1.service.ScrollActions.parse(name);
                    if (action == null) {
                        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                            "Scroll does none, size, range, target or targetoffset: " + name));
                        return 0;
                    }
                    String item = net.minecraft.registry.Registries.ITEM.getId(held.getItem()).toString();
                    dev.buildpali.core.platform.fabric.v1_21_1.service.ScrollActions.set(player, item, action);
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.scroll.set",
                        "action", action.name().toLowerCase(java.util.Locale.ROOT), "item", item), false);
                    return 1;
                })));

        // /bp brush apply - 바라보는 블록에 활성 브러시 적용 (WorldEdit 방식)
        brush.then(CommandManager.literal("apply")
            .executes(BrushCommandExecutor::executeBrushApply)
        );

        // /bp brush info - show current brush
        brush.then(CommandManager.literal("info")
            .executes(BrushCommandExecutor::executeBrushInfo)
        );

        // /bp brush list - list all bindings
        brush.then(CommandManager.literal("list")
            .executes(BrushCommandExecutor::executeBrushList)
        );

        // /bp brush save <name> | load <name> | saved — FastAsyncWorldEdit's //savebrush, //loadbrush and /listbrush:
        //     the held item's brush as the line that bound it plus its size, mask, smask, transform and scroll,
        //     in buildpali/brushes; loading binds it to the item in hand
        brush.then(CommandManager.literal("save")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> saveBrush(ctx, StringArgumentType.getString(ctx, "name")))));
        brush.then(CommandManager.literal("load")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests((ctx, b) -> {
                    dev.buildpali.core.platform.fabric.v1_21_1.service.BrushRecipes.saved().keySet().forEach(b::suggest);
                    return b.buildFuture();
                })
                .executes(ctx -> loadBrush(ctx, StringArgumentType.getString(ctx, "name")))));
        brush.then(CommandManager.literal("saved")
            .executes(BrushCommands::listSavedBrushes));

        // /bp brush mask <mask>
        brush.then(CommandManager.literal("mask")
            .executes(ctx -> BrushCommandExecutor.executeBrushMask(ctx, null))
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(ctx -> BrushCommandExecutor.executeBrushMask(ctx, StringArgumentType.getString(ctx, "mask")))
            )
        );

        // /bp brush size <size>
        brush.then(CommandManager.literal("size")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "size"))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 100))
                .executes(BrushCommandExecutor::executeBrushSize)
            )
        );

        // ========== ADDITIONAL BRUSHES ==========

        // /bp brush gravity [radius]
        addRadiusCommand(brush, "gravity", 1, 20, 5, BrushCommandExecutor::executeBrushGravity);

        // /bp brush circle <pattern> [radius] [-f] — FastAsyncWorldEdit's circle brush: a ring (-f a disc) square to your look
        brush.then(CommandManager.literal("circle")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> bindCircle(ctx, 5, false))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> bindCircle(ctx, IntegerArgumentType.getInteger(ctx, "radius"), false))
                    .then(CommandManager.literal("-f")
                        .executes(ctx -> bindCircle(ctx, IntegerArgumentType.getInteger(ctx, "radius"), true))))));

        // /bp brush item <item> [radius] [density] [face] — WorldEdit's item brushes (//brush apply|paint ... item):
        //     the item used on the blocks under the brush as a right click on that face (bone meal, a hoe, a
        //     shovel...), density% of them; one undo takes it back
        brush.then(CommandManager.literal("item")
            .then(CommandManager.argument("item", net.minecraft.command.argument.IdentifierArgumentType.identifier())
                .suggests((ctx, b) -> net.minecraft.command.CommandSource.suggestIdentifiers(net.minecraft.registry.Registries.ITEM.getIds(), b))
                .executes(ctx -> bindItem(ctx, 2, 100, "up"))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 16))
                    .executes(ctx -> bindItem(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 100, "up"))
                    .then(CommandManager.argument("density", IntegerArgumentType.integer(1, 100))
                        .executes(ctx -> bindItem(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "density"), "up"))
                        .then(CommandManager.argument("face", StringArgumentType.word())
                            .suggests((ctx, b) -> net.minecraft.command.CommandSource.suggestMatching(
                                java.util.List.of("up", "down", "north", "south", "east", "west"), b))
                            .executes(ctx -> bindItem(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                                IntegerArgumentType.getInteger(ctx, "density"), StringArgumentType.getString(ctx, "face"))))))));

        // /bp brush shatter [pattern] [radius] [pieces] — FastAsyncWorldEdit's shatter brush: the ground in the
        //     sphere breaks into pieces, the pattern (air) along the cracks
        brush.then(CommandManager.literal("shatter")
            .executes(ctx -> bindShatter(ctx, "air", 10, 10))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> bindShatter(ctx, PatternArgumentType.getPattern(ctx, "pattern"), 10, 10))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> bindShatter(ctx, PatternArgumentType.getPattern(ctx, "pattern"),
                        IntegerArgumentType.getInteger(ctx, "radius"), 10))
                    .then(CommandManager.argument("pieces", IntegerArgumentType.integer(2, 64))
                        .executes(ctx -> bindShatter(ctx, PatternArgumentType.getPattern(ctx, "pattern"),
                            IntegerArgumentType.getInteger(ctx, "radius"), IntegerArgumentType.getInteger(ctx, "pieces")))))));

        // /bp brush image <file> [radius] — FastAsyncWorldEdit's image brush: the picture (from buildpali/heightmaps)
        //     painted onto the ground under the brush in concrete, wool and terracotta
        brush.then(CommandManager.literal("image")
            .then(CommandManager.argument("file", StringArgumentType.word())
                .suggests((ctx, b) -> {
                    dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps.list().forEach(b::suggest);
                    return b.buildFuture();
                })
                .executes(ctx -> bindImage(ctx, 5))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> bindImage(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))));

        // /bp brush sweep [copies] — FastAsyncWorldEdit's sweep brush: click points, then the last one again,
        //     and your clipboard is laid along a curve through them, each copy facing along it
        brush.then(CommandManager.literal("sweep")
            .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SweepBrush(-1)))
            .then(CommandManager.argument("copies", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                    new dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SweepBrush(IntegerArgumentType.getInteger(ctx, "copies"))))));

        // /bp brush surfacespline <pattern> [radius] [tension] — FastAsyncWorldEdit's surfacespline brush: each
        //     click adds a point on the ground, clicking the last one again paints a spline through them on the
        //     surface, radius blocks either side
        brush.then(CommandManager.literal("surfacespline")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> bindSurfaceSpline(ctx, 0, 0.5))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 16))
                    .executes(ctx -> bindSurfaceSpline(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 0.5))
                    .then(CommandManager.argument("tension", DoubleArgumentType.doubleArg(0, 1))
                        .executes(ctx -> bindSurfaceSpline(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                            DoubleArgumentType.getDouble(ctx, "tension")))))));

        // /bp brush spline <pattern> [size] — FastAsyncWorldEdit's spline brush: each click takes the shape under it
        //     (blocks like the clicked one, followed up to size steps), clicking the same spot again joins the shapes
        //     with curves through their matching points
        brush.then(CommandManager.literal("spline")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> bindSpline(ctx, 25))
                .then(CommandManager.argument("size", IntegerArgumentType.integer(0, 64))
                    .executes(ctx -> bindSpline(ctx, IntegerArgumentType.getInteger(ctx, "size"))))));

        // /bp brush catenary <pattern> [slack] [size] [-h|-s|-hs] — FastAsyncWorldEdit's catenary brush: click one
        //     end, then the other, and a rope slack × their distance long hangs between them; size makes it a
        //     tube (-h hollow), -s starts the next rope where this one ended
        brush.then(CommandManager.literal("catenary")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> bindCatenary(ctx, 1.2, 0, ""))
                .then(CommandManager.argument("slack", DoubleArgumentType.doubleArg(1, 10))
                    .executes(ctx -> bindCatenary(ctx, DoubleArgumentType.getDouble(ctx, "slack"), 0, ""))
                    .then(CommandManager.argument("size", IntegerArgumentType.integer(0, 16))
                        .executes(ctx -> bindCatenary(ctx, DoubleArgumentType.getDouble(ctx, "slack"),
                            IntegerArgumentType.getInteger(ctx, "size"), ""))
                        .then(CommandManager.argument("flags", StringArgumentType.word())
                            .suggests((ctx, b) -> b.suggest("-h").suggest("-s").suggest("-hs").buildFuture())
                            .executes(ctx -> bindCatenary(ctx, DoubleArgumentType.getDouble(ctx, "slack"),
                                IntegerArgumentType.getInteger(ctx, "size"), StringArgumentType.getString(ctx, "flags"))))))));

        // /bp brush stencil <pattern> <image> [radius] [-w] — FastAsyncWorldEdit's stencil brush: a grey image in
        // buildpali/heightmaps decides where the pattern paints the ground (its brightness; -w: only the white)
        brush.then(CommandManager.literal("stencil")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("image", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps.list().forEach(builder::suggest);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> bindStencil(ctx, 5, false))
                    .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                        .executes(ctx -> bindStencil(ctx, IntegerArgumentType.getInteger(ctx, "radius"), false))
                        .then(CommandManager.literal("-w")
                            .executes(ctx -> bindStencil(ctx, IntegerArgumentType.getInteger(ctx, "radius"), true)))))));

        // /bp brush pull [radius] — FastAsyncWorldEdit's pull brush: what is under the brush comes a block toward you
        brush.then(CommandManager.literal("pull")
            .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.platform.fabric.v1_21_1.command.executor.PullBrush(4)))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 16))
                .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                    new dev.buildpali.core.platform.fabric.v1_21_1.command.executor.PullBrush(IntegerArgumentType.getInteger(ctx, "radius"))))));

        // /bp brush populateschematic <radius> <points> <spacing> — FastAsyncWorldEdit's: your clipboard pasted
        // (air left out) on random ground points under the brush
        brush.then(CommandManager.literal("populateschematic")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 64))
                .then(CommandManager.argument("points", IntegerArgumentType.integer(1, 32))
                    .then(CommandManager.argument("spacing", IntegerArgumentType.integer(0, 64))
                        .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                            new dev.buildpali.core.platform.fabric.v1_21_1.command.executor.PopulateBrush(IntegerArgumentType.getInteger(ctx, "radius"),
                                IntegerArgumentType.getInteger(ctx, "points"), IntegerArgumentType.getInteger(ctx, "spacing"))))))));

        // /bp brush surface <pattern> [radius] — FastAsyncWorldEdit's surface brush: only the exposed blocks
        brush.then(CommandManager.literal("surface")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> bindSurface(ctx, 5))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> bindSurface(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))));

        // /bp brush command <radius> <commands;...> and /bp brush scattercommand <radius> <points> <spacing> <commands;...>
        // — FastAsyncWorldEdit's: commands run as you at the clicked block / at random ground points ({x} {y} {z} {size})
        brush.then(CommandManager.literal("command")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .then(CommandManager.argument("commands", StringArgumentType.greedyString())
                    .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                        new dev.buildpali.core.platform.fabric.v1_21_1.command.executor.CommandBrush(IntegerArgumentType.getInteger(ctx, "radius"),
                            StringArgumentType.getString(ctx, "commands"), 0, 0))))));
        brush.then(CommandManager.literal("scattercommand")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .then(CommandManager.argument("points", IntegerArgumentType.integer(1, 64))
                    .then(CommandManager.argument("spacing", IntegerArgumentType.integer(0, 32))
                        .then(CommandManager.argument("commands", StringArgumentType.greedyString())
                            .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                                new dev.buildpali.core.platform.fabric.v1_21_1.command.executor.CommandBrush(IntegerArgumentType.getInteger(ctx, "radius"),
                                    StringArgumentType.getString(ctx, "commands"), IntegerArgumentType.getInteger(ctx, "points"),
                                    IntegerArgumentType.getInteger(ctx, "spacing")))))))));

        // /bp brush structure <id> — FastAsyncWorldEdit's structure brush
        brush.then(CommandManager.literal("structure")
            .then(CommandManager.argument("id", net.minecraft.command.argument.IdentifierArgumentType.identifier())
                .suggests((ctx, builder) -> {
                    try {
                        return net.minecraft.command.CommandSource.suggestIdentifiers(ctx.getSource().getRegistryManager()
                            .get(net.minecraft.registry.RegistryKeys.STRUCTURE).getIds(), builder);
                    } catch (Exception ignored) {
                        return builder.buildFuture();
                    }
                })
                .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                    new dev.buildpali.core.platform.fabric.v1_21_1.command.executor.StructureBrush(5,
                        net.minecraft.command.argument.IdentifierArgumentType.getIdentifier(ctx, "id").toString())))));

        // /bp brush recursive <pattern> [radius] — FastAsyncWorldEdit's recursive brush: the connected blocks of one kind
        brush.then(CommandManager.literal("recursive")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> bindRecursive(ctx, 8))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 64))
                    .executes(ctx -> bindRecursive(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))));

        // /bp brush heightmap <image> [radius] [intensity] [flags] — WorldEdit's heightmap brush;
        // flags: -e erase (lower), -f flatten (up to the clicked height), -r a random quarter turn per dab
        brush.then(CommandManager.literal("heightmap")
            .then(CommandManager.argument("image", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps.list().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .executes(ctx -> bindHeightmap(ctx, 5, 5, ""))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> bindHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 5, ""))
                    .then(CommandManager.argument("intensity", IntegerArgumentType.integer(1, 64))
                        .executes(ctx -> bindHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "intensity"), ""))
                        .then(CommandManager.argument("flags", StringArgumentType.greedyString())
                            .executes(ctx -> bindHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                                IntegerArgumentType.getInteger(ctx, "intensity"), StringArgumentType.getString(ctx, "flags"))))))));

        // /bp brush deform [radius] [expression] — WorldEdit's deform brush ("y-=0.2" by default)
        brush.then(CommandManager.literal("deform")
            .executes(ctx -> bindDeform(ctx, 5, dev.buildpali.core.logic.brush.DeformBrush.DEFAULT))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .executes(ctx -> bindDeform(ctx, IntegerArgumentType.getInteger(ctx, "radius"), dev.buildpali.core.logic.brush.DeformBrush.DEFAULT))
                .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                    .executes(ctx -> bindDeform(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                        StringArgumentType.getString(ctx, "expression"))))));

        // /bp brush dilate [radius], /bp brush morph <radius> <erodeFaces> <erodePasses> <dilateFaces> <dilatePasses>
        // — WorldEdit's dilate and morph brushes (its erode is BuildPali's melt: morph 2 1 5 1)
        brush.then(CommandManager.literal("dilate")
            .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                dev.buildpali.core.logic.brush.MorphBrush.dilate(5)))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                    dev.buildpali.core.logic.brush.MorphBrush.dilate(IntegerArgumentType.getInteger(ctx, "radius"))))));
        brush.then(CommandManager.literal("morph")
            .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.logic.brush.MorphBrush(5, 4, 1, 5, 1)))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .then(CommandManager.argument("erodeFaces", IntegerArgumentType.integer(1, 6))
                    .then(CommandManager.argument("erodePasses", IntegerArgumentType.integer(0, 10))
                        .then(CommandManager.argument("dilateFaces", IntegerArgumentType.integer(1, 6))
                            .then(CommandManager.argument("dilatePasses", IntegerArgumentType.integer(0, 10))
                                .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                                    new dev.buildpali.core.logic.brush.MorphBrush(IntegerArgumentType.getInteger(ctx, "radius"),
                                        IntegerArgumentType.getInteger(ctx, "erodeFaces"), IntegerArgumentType.getInteger(ctx, "erodePasses"),
                                        IntegerArgumentType.getInteger(ctx, "dilateFaces"), IntegerArgumentType.getInteger(ctx, "dilatePasses"))))))))));

        // /bp brush snowsmooth [radius] [iterations] — WorldEdit's snowsmooth brush
        brush.then(CommandManager.literal("snowsmooth")
            .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                new dev.buildpali.core.logic.brush.SnowSmoothBrush(5, 1, 1)))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                    new dev.buildpali.core.logic.brush.SnowSmoothBrush(IntegerArgumentType.getInteger(ctx, "radius"), 1, 1)))
                .then(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10))
                    .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.bindSimple(ctx,
                        new dev.buildpali.core.logic.brush.SnowSmoothBrush(IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "iterations"), 1))))));

        // /bp brush feature <id> [radius] [density%] — WorldEdit's feature brush; a tree id is its forest brush
        brush.then(CommandManager.literal("feature")
            .executes(ctx -> { ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.feature.usage"), false); return 0; })
            .then(CommandManager.argument("id", net.minecraft.command.argument.IdentifierArgumentType.identifier())
                .suggests((ctx, builder) -> {
                    try {
                        return net.minecraft.command.CommandSource.suggestIdentifiers(ctx.getSource().getRegistryManager()
                            .get(net.minecraft.registry.RegistryKeys.CONFIGURED_FEATURE).getIds(), builder);
                    } catch (Exception ignored) {
                        return builder.buildFuture();
                    }
                })
                .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.executeBrushFeature(ctx, 5, 5))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.executeBrushFeature(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"), 5))
                    .then(CommandManager.argument("density", IntegerArgumentType.integer(1, 100))
                        .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler.executeBrushFeature(ctx,
                            IntegerArgumentType.getInteger(ctx, "radius"), IntegerArgumentType.getInteger(ctx, "density")))))));

        // /bp brush extinguish [radius]
        addRadiusCommand(brush, "extinguish", 1, 50, 5, BrushCommandExecutor::executeBrushExtinguish);
        // Alias: /bp brush ex
        addRadiusCommand(brush, "ex", 1, 50, 5, BrushCommandExecutor::executeBrushExtinguish);

        // /bp brush raise <radius>
        brush.then(CommandManager.literal("raise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "raise"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(BrushCommandExecutor::executeBrushRaise)
            )
        );

        // /bp brush lower <radius>
        brush.then(CommandManager.literal("lower")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "lower"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(BrushCommandExecutor::executeBrushLower)
            )
        );

        // /bp brush flatten <radius> [depth] — levels terrain to the clicked Y
        brush.then(CommandManager.literal("flatten")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "flatten"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx, 4))
                .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx,
                        IntegerArgumentType.getInteger(ctx, "depth"))))
            )
        );
        // /bp brush cliff <radius> [depth] — FastAsyncWorldEdit's cliff brush ("flatcylinder"): the flatten
        //     brush's cylinder, which levels to the clicked height and leaves a cliff at its edge
        brush.then(CommandManager.literal("cliff")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx, 8))
                .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx,
                        IntegerArgumentType.getInteger(ctx, "depth"))))));

        // /bp brush snow <radius>
        addRadiusCommand(brush, "snow", 1, 20, 5, BrushCommandExecutor::executeBrushSnow);

        // /bp brush line <block>
        brush.then(CommandManager.literal("line")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "line"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .executes(BrushCommandExecutor::executeBrushLine)
            )
        );

        // /bp brush set <block> [radius]
        brush.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "set"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .executes(ctx -> BrushCommandExecutor.executeBrushSet(ctx, 1))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> BrushCommandExecutor.executeBrushSet(ctx, IntegerArgumentType.getInteger(ctx, "radius")))
                )
            )
        );

        // /bp brush paint <block> [radius] — surface-only re-skin
        brush.then(CommandManager.literal("paint")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "paint"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .executes(ctx -> BrushCommandExecutor.executeBrushPaint(ctx, 3))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushPaint(ctx, IntegerArgumentType.getInteger(ctx, "radius")))
                )
            )
        );

        // /bp brush butcher [radius]
        addRadiusCommand(brush, "butcher", 1, 100, 5, BrushCommandExecutor::executeBrushButcher);

        // /bp brush erosion [radius]
        addRadiusCommand(brush, "erosion", 1, 10, 3, BrushCommandExecutor::executeBrushErosion);

        // /bp brush fill [radius] [depth]
        brush.then(CommandManager.literal("fill")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "fill"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> BrushCommandExecutor.executeBrushFill(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 1))
                    .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> BrushCommandExecutor.executeBrushFill(ctx,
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
                        .executes(BrushCommandExecutor::executeBrushGradient)
                    )
                )
            )
        );

        // /bp brush splatter <block> <radius> [intensity]
        brush.then(CommandManager.literal("splatter")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "splatter"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushSplatter(ctx, 0.5))
                    .then(CommandManager.argument("intensity", DoubleArgumentType.doubleArg(0.1, 1.0))
                        .executes(ctx -> BrushCommandExecutor.executeBrushSplatter(ctx, DoubleArgumentType.getDouble(ctx, "intensity")))
                    )
                )
            )
        );

        // ========== BRUSH HISTORY ==========

        // /bp brush history
        brush.then(CommandManager.literal("history")
            .executes(BrushCommandExecutor::executeBrushHistoryInfo)
            // /bp brush history undo
            .then(CommandManager.literal("undo")
                .executes(BrushCommandExecutor::executeBrushHistoryUndo))
            // /bp brush history redo
            .then(CommandManager.literal("redo")
                .executes(BrushCommandExecutor::executeBrushHistoryRedo))
            // /bp brush history clear
            .then(CommandManager.literal("clear")
                .executes(BrushCommandExecutor::executeBrushHistoryClear))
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
                .executes(ctx -> BrushCommandExecutor.executeBrushNoise(ctx,
                        StringArgumentType.getString(ctx, "type"), 5, 1.0))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 30))
                    .executes(ctx -> BrushCommandExecutor.executeBrushNoise(ctx,
                            StringArgumentType.getString(ctx, "type"),
                            IntegerArgumentType.getInteger(ctx, "radius"), 1.0))
                    .then(CommandManager.argument("scale", DoubleArgumentType.doubleArg(0.01, 50.0))
                        .executes(ctx -> BrushCommandExecutor.executeBrushNoise(ctx,
                                StringArgumentType.getString(ctx, "type"),
                                IntegerArgumentType.getInteger(ctx, "radius"),
                                DoubleArgumentType.getDouble(ctx, "scale")))))));

        // /bp brush layer <topBlock> [midBlock] [baseBlock] <radius>
        brush.then(CommandManager.literal("layer")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "layer"))
            .then(CommandManager.argument("topBlock", PatternArgumentType.pattern())
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "layer"))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushLayer(ctx,
                            PatternArgumentType.getPattern(ctx, "topBlock"), null, null,
                            IntegerArgumentType.getInteger(ctx, "radius")))
                    .then(CommandManager.argument("midBlock", PatternArgumentType.pattern())
                        .then(CommandManager.argument("baseBlock", PatternArgumentType.pattern())
                            .executes(ctx -> BrushCommandExecutor.executeBrushLayer(ctx,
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
                        .executes(ctx -> BrushCommandExecutor.executeBrushTexture(ctx,
                                PatternArgumentType.getPattern(ctx, "flatBlock"),
                                PatternArgumentType.getPattern(ctx, "steepBlock"),
                                IntegerArgumentType.getInteger(ctx, "radius"), 0.5))
                        .then(CommandManager.argument("slope", DoubleArgumentType.doubleArg(0.0, 1.0))
                            .executes(ctx -> BrushCommandExecutor.executeBrushTexture(ctx,
                                    PatternArgumentType.getPattern(ctx, "flatBlock"),
                                    PatternArgumentType.getPattern(ctx, "steepBlock"),
                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                    DoubleArgumentType.getDouble(ctx, "slope"))))))));

        // /bp brush scatter <block> <radius> [density]
        brush.then(CommandManager.literal("scatter")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "brush", "scatter"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 30))
                    .executes(ctx -> BrushCommandExecutor.executeBrushScatter(ctx,
                            PatternArgumentType.getPattern(ctx, "block"),
                            IntegerArgumentType.getInteger(ctx, "radius"), 0.3))
                    .then(CommandManager.argument("density", DoubleArgumentType.doubleArg(0.01, 1.0))
                        .executes(ctx -> BrushCommandExecutor.executeBrushScatter(ctx,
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
                .executes(ctx -> BrushCommandExecutor.executeBrushSphere(ctx, false))
                .then(CommandManager.literal("h").executes(ctx -> BrushCommandExecutor.executeBrushSphere(ctx, true)))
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
                    .executes(ctx -> BrushCommandExecutor.executeBrushCylinder(ctx, false))
                    .then(CommandManager.literal("h").executes(ctx -> BrushCommandExecutor.executeBrushCylinder(ctx, true)))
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
}
