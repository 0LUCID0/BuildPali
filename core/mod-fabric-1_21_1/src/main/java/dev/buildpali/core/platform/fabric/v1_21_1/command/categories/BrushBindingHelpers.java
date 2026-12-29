package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.brush.BrushTransform;
import dev.buildpali.core.logic.brush.CatenaryBrush;
import dev.buildpali.core.logic.brush.DeformBrush;
import dev.buildpali.core.logic.brush.HeightmapBrush;
import dev.buildpali.core.logic.brush.ImageBrush;
import dev.buildpali.core.logic.brush.RecursiveBrush;
import dev.buildpali.core.logic.brush.ShatterBrush;
import dev.buildpali.core.logic.brush.SplineBrush;
import dev.buildpali.core.logic.brush.StencilBrush;
import dev.buildpali.core.logic.brush.SurfaceBrush;
import dev.buildpali.core.logic.brush.SurfaceSplineBrush;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.edit.ImagePalette;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.paint.BlockPicture;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.CircleBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ItemUseBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.event.BrushEventHandler;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushExtras;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushRecipes;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.ToolHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps;
import java.util.Objects;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Direction;
import java.io.IOException;

/**
 * Executors behind the advanced /bp tool brush subcommands: bind special brushes to the held item and save or load named brushes.
 */
final class BrushBindingHelpers {

    private BrushBindingHelpers() {}

    static int bindCircle(CommandContext<ServerCommandSource> ctx, int radius, boolean filled) {
        try {
            var pattern = PatternParser.parsePerCell(PatternArgumentType.getPattern(ctx, "pattern"),
                ShapeBlockResolver::resolveBlock);
            return ProceduralBrushHandler.bindSimple(ctx,
                new CircleBrush(radius, pattern, filled));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)));
            return 0;
        }
    }

    /** /bp custom brush save: the held item's brush to buildpali/brushes/&lt;name&gt;.bpbrush. */
    static int saveBrush(CommandContext<ServerCommandSource> ctx, String name) {
        var player = ctx.getSource().getPlayer();
        var manager = BrushCommandExecutor.getBrushManager();
        if (player == null || manager == null) return 0;
        if (!BrushRecipes.validName(name)) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.brush.saved.bad_name", "name", name));
            return 0;
        }
        String item = Registries.ITEM.getId(player.getMainHandStack().getItem()).toString();
        var brush = manager.getPlayerBrush(player.getUuidAsString(), item);
        if (brush == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", item));
            return 0;
        }
        var lines = BrushRecipes.recipe(player, item, brush);
        if (lines == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.brush.saved.no_recipe", "item", item));
            return 0;
        }
        try {
            BrushRecipes.save(name, brush.getDisplayName(), lines);
        } catch (IOException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.saved.saved",
            "name", name, "brush", brush.getDisplayName(), "lines", String.valueOf(lines.size())), false);
        return 1;
    }

    /** /bp custom brush load: a saved brush bound to the item in hand, by running its brush lines. */
    static int loadBrush(CommandContext<ServerCommandSource> ctx, String name) {
        if (ctx.getSource().getPlayer() == null) return 0;
        int ran;
        try {
            ran = BrushRecipes.load(ctx.getSource(), name);
        } catch (IOException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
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

    /** /bp custom brush list: the saved brushes, each with a load to click. */
    static int listSavedBrushes(CommandContext<ServerCommandSource> ctx) {
        var saved = BrushRecipes.saved();
        if (saved.isEmpty()) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.saved.none"), false);
            return 0;
        }
        MutableText out = BuildPaliCoreFabricMod.msg("msg.brush.saved.title", "count", String.valueOf(saved.size()));
        saved.forEach((name, desc) -> {
            String cmd = "/bp custom brush load " + name;
            out.append(Text.literal("\n "))
                .append(Text.literal("[" + name + "]").formatted(Formatting.AQUA)
                    .styled(st -> st.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                            Text.literal(cmd)))))
                .append(Text.literal(" " + desc).formatted(Formatting.GRAY));
        });
        ctx.getSource().sendFeedback(() -> out, false);
        return saved.size();
    }

    /** /bp tool source or /bp tool transform on the held item's brush; "none" takes it off. */
    static int setBrushExtra(CommandContext<ServerCommandSource> ctx, boolean source, String value) {
        var player = ctx.getSource().getPlayer();
        var manager = BrushCommandExecutor.getBrushManager();
        if (player == null || manager == null) return 0;
        String pid = player.getUuidAsString();
        String item = Registries.ITEM.getId(player.getMainHandStack().getItem()).toString();
        var brush = manager.getPlayerBrush(pid, item);
        if (brush == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.brush.not_bound", "item", item));
            return 0;
        }
        String v = value.trim();
        boolean off = v.equalsIgnoreCase("none");
        try {
            if (source) {
                if (!off) MaskParser.parse(v);   // refused now, not at the dab
                String before = BrushExtras.ownSourceMask(brush);
                String next = off ? null : v;
                BrushExtras.setSourceMask(brush, next);
                String after = BrushExtras.ownSourceMask(brush);
                if (!Objects.equals(before, after)) {
                    ToolHistoryService.record(pid, off ? "source off" : "source " + v,
                        () -> BrushExtras.setSourceMask(brush, before),
                        () -> BrushExtras.setSourceMask(brush, after));
                }
            } else {
                BrushTransform before = BrushExtras.ownTransform(brush);
                BrushTransform next = off ? null : BrushTransform.parse(v);
                BrushExtras.setTransform(brush, next);
                BrushTransform after = BrushExtras.ownTransform(brush);
                if (!Objects.equals(before, after)) {
                    ToolHistoryService.record(pid, off ? "transform off" : "transform " + v,
                        () -> BrushExtras.setTransform(brush, before),
                        () -> BrushExtras.setTransform(brush, after));
                }
            }
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
        String key = source
            ? (off ? "msg.brush.smask.cleared" : "msg.brush.smask.set")
            : (off ? "msg.brush.transform.cleared" : "msg.brush.transform.set");
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(key, "value", v, "item", item), false);
        return 1;
    }

    /** Runs the brush line, then moves what it bound to the held item's left click; the right-click brush stays. */
    static int bindSecondary(CommandContext<ServerCommandSource> ctx, CommandDispatcher<ServerCommandSource> dispatcher,
                             String line) throws CommandSyntaxException {
        var player = ctx.getSource().getPlayer();
        var manager = BrushCommandExecutor.getBrushManager();
        if (player == null || manager == null) return 0;
        var held = player.getMainHandStack();
        if (held.isEmpty()) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.tool.no_item"));
            return 0;
        }
        String id = player.getUuidAsString();
        String item = Registries.ITEM.getId(held.getItem()).toString();
        String secKey = item + BrushEventHandler.SECONDARY;
        var right = manager.getPlayerBrush(id, item);
        BrushTool prevSec = manager.getPlayerBrush(id, secKey);
        BrushTool made;
        ToolHistoryService.beginSuppress(id);
        try {
            dispatcher.execute("bp tool brush " + line, ctx.getSource());
            made = manager.getPlayerBrush(id, item);
            if (made == null || made == right) return 0;   // the brush line failed and said why
            manager.bindBrush(id, secKey, made);
            if (right != null) manager.bindBrush(id, item, right);
            else manager.unbindBrush(id, item);
        } finally {
            ToolHistoryService.endSuppress(id);
        }
        ToolHistoryService.record(id, "secondary " + made.getBrushId(),
            () -> BrushCommandExecutor.restoreBrush(manager, id, secKey, prevSec),
            () -> BrushCommandExecutor.restoreBrush(manager, id, secKey, made));
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.secondary", "brush", made.getDisplayName(), "item", item), false);
        return 1;
    }

    static int bindItem(CommandContext<ServerCommandSource> ctx, int radius, int density, String faceName) {
        var id = IdentifierArgumentType.getIdentifier(ctx, "item");
        var item = Registries.ITEM.getOrEmpty(id).orElse(null);
        Direction face = Direction.byName(faceName);
        if (item == null || item == Items.AIR || face == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", item == null || item == Items.AIR ? BuildPaliCoreFabricMod.getLocalizedString("msg.brush.no_item", "id", id) : BuildPaliCoreFabricMod.getLocalizedString("msg.brush.bad_face", "face", faceName)));
            return 0;
        }
        return ProceduralBrushHandler.bindSimple(ctx,
            new ItemUseBrush(radius, item, density, face));
    }

    static int bindShatter(CommandContext<ServerCommandSource> ctx, String patternSpec, int radius, int pieces) {
        try {
            var pattern = PatternParser.parsePerCell(patternSpec,
                ShapeBlockResolver::resolveBlock);
            return ProceduralBrushHandler.bindSimple(ctx,
                new ShatterBrush(radius, pattern, pieces));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)));
            return 0;
        }
    }

    static int bindImage(CommandContext<ServerCommandSource> ctx, int radius, CommandOptions options) {
        String dither = OptionsArgument.choice(ctx, options, "dither", "none", BlockPicture.Mixing.words());
        if (dither == null) return 0;
        String file = StringArgumentType.getString(ctx, "file");
        try {
            var named = ImagePalette.named(options.value("palette", null));
            if (ImagePalette.colorsFor(null, named).isEmpty()) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.gen.image.no_blocks"));
                return 0;
            }
            return ProceduralBrushHandler.bindSimple(ctx,
                new ImageBrush(radius, file,
                    Heightmaps.loadArgb(file), BlockPicture.Mixing.of(dither), named));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    static int bindSurfaceSpline(CommandContext<ServerCommandSource> ctx, int radius, double tension) {
        try {
            var pattern = PatternParser.parsePerCell(PatternArgumentType.getPattern(ctx, "pattern"),
                ShapeBlockResolver::resolveBlock);
            return ProceduralBrushHandler.bindSimple(ctx,
                new SurfaceSplineBrush(pattern, radius, tension));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)));
            return 0;
        }
    }

    static int bindSpline(CommandContext<ServerCommandSource> ctx, int size) {
        try {
            var pattern = PatternParser.parsePerCell(PatternArgumentType.getPattern(ctx, "pattern"),
                ShapeBlockResolver::resolveBlock);
            return ProceduralBrushHandler.bindSimple(ctx,
                new SplineBrush(pattern, size));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)));
            return 0;
        }
    }

    static int bindCatenary(CommandContext<ServerCommandSource> ctx, double slack, int size, String flags) {
        if (!flags.isEmpty() && !flags.matches("-[hs]+")) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.brush.bad_flags", "flags", flags)));
            return 0;
        }
        try {
            var pattern = PatternParser.parsePerCell(PatternArgumentType.getPattern(ctx, "pattern"),
                ShapeBlockResolver::resolveBlock);
            return ProceduralBrushHandler.bindSimple(ctx,
                new CatenaryBrush(pattern, slack, size, flags.contains("h"), flags.contains("s")));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)));
            return 0;
        }
    }

    static int bindStencil(CommandContext<ServerCommandSource> ctx, int radius, boolean onlyWhite) {
        String image = StringArgumentType.getString(ctx, "image");
        try {
            double[][] grey = Heightmaps.load(image);
            var pattern = PatternParser.parsePerCell(PatternArgumentType.getPattern(ctx, "pattern"),
                ShapeBlockResolver::resolveBlock);
            return ProceduralBrushHandler.bindSimple(ctx,
                new StencilBrush(radius, pattern, image, grey, onlyWhite));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.brush.stencil.failed", "detail", e)));
            return 0;
        }
    }

    static int bindSurface(CommandContext<ServerCommandSource> ctx, int radius) {
        try {
            return ProceduralBrushHandler.bindSimple(ctx,
                new SurfaceBrush(radius, PatternParser.parsePerCell(
                    PatternArgumentType.getPattern(ctx, "pattern"),
                    ShapeBlockResolver::resolveBlock)));
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)));
            return 0;
        }
    }

    static int bindRecursive(CommandContext<ServerCommandSource> ctx, int radius) {
        String spec = PatternArgumentType.getPattern(ctx, "pattern");
        Pattern pattern;
        try {
            pattern = PatternParser.parsePerCell(spec,
                ShapeBlockResolver::resolveBlock);
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)));
            return 0;
        }
        return ProceduralBrushHandler.bindSimple(ctx,
            new RecursiveBrush(radius, pattern));
    }

    static int bindHeightmap(CommandContext<ServerCommandSource> ctx, int radius, int intensity, String flags) {
        String image = StringArgumentType.getString(ctx, "image");
        double[][] grey;
        try {
            grey = Heightmaps.load(image);
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.brush.heightmap.failed", "detail", e)));
            return 0;
        }
        var mode = flags.contains("-e") ? HeightmapBrush.Mode.ERASE
            : flags.contains("-f") ? HeightmapBrush.Mode.FLATTEN
            : HeightmapBrush.Mode.RAISE;
        return ProceduralBrushHandler.bindSimple(ctx,
            new HeightmapBrush(radius, image, grey, intensity, mode, flags.contains("-r")));
    }

    static int bindDeform(CommandContext<ServerCommandSource> ctx, int radius, String expression) {
        DeformBrush brush;
        try {
            brush = new DeformBrush(radius, expression);
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_deform", "detail", e)));
            return 0;
        }
        return ProceduralBrushHandler.bindSimple(ctx, brush);
    }
}
