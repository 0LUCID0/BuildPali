package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.UtilCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import java.util.Objects;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTransform;
import dev.buildpali.core.logic.edit.ImagePalette;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilAnalysisHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilPregenHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelTransformHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.WorldRelight;
import dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushExtras;
import dev.buildpali.core.platform.fabric.v1_21_1.service.LightEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ServerPreflightManager;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.command.CommandSource;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import java.util.List;

/**
 * Registers the commands that act around the player (/bp near), on the world (/bp world) and on global masks
 * (/bp mask), plus the player settings and selection counts they share code with (/bp system, /bp selection).
 */
public final class UtilCommands {

    private UtilCommands() {}

    /** A category gated by its own node (CMD-PERM-01) that shows its help page when run bare. */
    private static LiteralArgumentBuilder<ServerCommandSource> category(String name) {
        return CommandManager.literal(name)
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali." + name, 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), name));
    }


    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        Objects.requireNonNull(dispatcher);
        LiteralArgumentBuilder<ServerCommandSource> near = category("near");
        LiteralArgumentBuilder<ServerCommandSource> worldCat = category("world");
        LiteralArgumentBuilder<ServerCommandSource> mask = category("mask");
        // children of /bp selection, /bp system and /bp system job (those nodes keep their own gate and help page)
        LiteralArgumentBuilder<ServerCommandSource> sel = CommandManager.literal("selection");
        LiteralArgumentBuilder<ServerCommandSource> sys = CommandManager.literal("system");
        LiteralArgumentBuilder<ServerCommandSource> job = CommandManager.literal("job");

        // ========== MASK COMMANDS ==========
        // /bp mask set <mask|none>: the mask every edit of yours goes through (WorldEdit's //gmask); none clears it
        mask.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "mask", "set"))
            .then(CommandManager.argument("mask", MaskArgumentType.mask())
                .executes(UtilCommandExecutor::executeGmaskSet)));

        // ========== ANALYSIS COMMANDS (selection required) ==========
        sel.then(CommandManager.literal("count")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "selection", "count"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(UtilCommandExecutor::executeCount)));

        sel.then(CommandManager.literal("distribution")
            .executes(ctx -> UtilCommandExecutor.executeDistr(ctx, false))
            // from=clipboard counts the clipboard; states=true (-d) gives one line per block state, e.g. each stair facing
            .then(OptionsArgument.slot(OptionsArgument.declare("from", CommandOptions.Kind.VALUE, "states", CommandOptions.Kind.BOOLEAN),
                (ctx, o) -> {
                    String from = OptionsArgument.choice(ctx, o, "from", "selection", "selection", "clipboard");
                    return from == null ? 0 : UtilAnalysisHandler.executeDistr(ctx, from.equals("clipboard"), o.flag("states"));
                })));

        dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.GenTerrainCommandHandler.registerNearBiome(near);
        NearBrushCommands.register(near);
        dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.NearSculptCommandHandler.register(near);

        // ========== WATER/LAVA COMMANDS (player position or at=x,y,z) ==========
        near.then(CommandManager.literal("drain")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "drain"))
            .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.workloadRadius()),
                OptionsArgument.AT_MASK, UtilCommandExecutor::executeDrain)));

        var fix = CommandManager.literal("fix")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "fix"));
        fix.then(CommandManager.literal("water")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "fix water"))
            .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.workloadRadius()),
                OptionsArgument.AT_MASK, UtilCommandExecutor::executeFixWater)));
        fix.then(CommandManager.literal("lava")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "fix lava"))
            .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.workloadRadius()),
                OptionsArgument.AT_MASK, UtilCommandExecutor::executeFixLava)));
        fix.then(CommandManager.literal("liquid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "fix liquid"))
            .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.workloadRadius()),
                OptionsArgument.AT_MASK, UtilCommandExecutor::executeFixLiquid)));
        near.then(fix);

        // ========== REMOVE COMMANDS (player position or at=x,y,z) ==========
        var remove = CommandManager.literal("remove")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "remove"));
        remove.then(CommandManager.literal("above")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "remove above"))
            .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.workloadRadius())
                .then(OptionsArgument.attach(CommandManager.argument("height", NumberArguments.height()),
                    OptionsArgument.AT_MASK, (ctx, o) -> UtilCommandExecutor.executeRemoveAbove(ctx,
                        NumberArguments.workloadRadius(ctx, "radius"),
                        NumberArguments.height(ctx, "height"), o))),
                OptionsArgument.AT_MASK, (ctx, o) -> UtilCommandExecutor.executeRemoveAbove(ctx,
                    NumberArguments.workloadRadius(ctx, "radius"), 256, o))));

        remove.then(CommandManager.literal("below")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "remove below"))
            .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.workloadRadius())
                .then(OptionsArgument.attach(CommandManager.argument("height", NumberArguments.height()), // matches "depth" argument in register
                    OptionsArgument.AT_MASK, (ctx, o) -> UtilCommandExecutor.executeRemoveBelow(ctx,
                        NumberArguments.workloadRadius(ctx, "radius"),
                        NumberArguments.height(ctx, "height"), o))),
                OptionsArgument.AT_MASK, (ctx, o) -> UtilCommandExecutor.executeRemoveBelow(ctx,
                    NumberArguments.workloadRadius(ctx, "radius"), 256, o))));

        remove.then(CommandManager.literal("block")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "remove block"))
            .then(CommandManager.argument("mask", MaskArgumentType.mask())
                .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.workloadRadius()),
                    OptionsArgument.AT_MASK, UtilCommandExecutor::executeRemoveNear))));

        near.then(CommandManager.literal("replace")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "replace"))
            .then(CommandManager.argument("from", MaskArgumentType.mask())
                .then(CommandManager.argument("to", PatternArgumentType.pattern())
                    .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.workloadRadius()),
                        OptionsArgument.AT_MASK, UtilCommandExecutor::executeReplaceNear)))));

        // ========== FILL COMMANDS (player position or at=x,y,z; recursive fills down to the bottom) ==========
        var fillOptions = OptionsArgument.declare(
            "at", CommandOptions.Kind.VALUE,
            "recursive", CommandOptions.Kind.BOOLEAN,
            "mask", CommandOptions.Kind.VALUE);
        near.then(CommandManager.literal("fill")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "fill"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(OptionsArgument.attach(
                    CommandManager.argument("radius", NumberArguments.workloadRadius())
                        .then(OptionsArgument.attach(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256)),
                            fillOptions, (ctx, o) -> UtilCommandExecutor.executeFill(ctx,
                                NumberArguments.workloadRadius(ctx, "radius"),
                                IntegerArgumentType.getInteger(ctx, "depth"), o))),
                    fillOptions, (ctx, o) -> UtilCommandExecutor.executeFill(ctx,
                        NumberArguments.workloadRadius(ctx, "radius"), 1, o)))));

        // ========== DRESSING AND SINGLE BLOCKS (the editor's point tools) ==========
        // /bp near dress <terrain|decorations|crops|clear> ... <radius>: terrain dressing sprayed in a ball
        var dress = CommandManager.literal("dress")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "dress"));
        var dressTerrain = OptionsArgument.declare("at", CommandOptions.Kind.VALUE, "density", CommandOptions.Kind.VALUE,
            "ground", CommandOptions.Kind.VALUE, "mask", CommandOptions.Kind.VALUE);
        var dressDecor = OptionsArgument.declare("at", CommandOptions.Kind.VALUE, "density", CommandOptions.Kind.VALUE,
            "tall", CommandOptions.Kind.BOOLEAN, "mask", CommandOptions.Kind.VALUE);
        var dressCrops = OptionsArgument.declare("at", CommandOptions.Kind.VALUE, "density", CommandOptions.Kind.VALUE,
            "grown", CommandOptions.Kind.BOOLEAN, "mask", CommandOptions.Kind.VALUE);
        var dressClear = OptionsArgument.declare("at", CommandOptions.Kind.VALUE, "density", CommandOptions.Kind.VALUE,
            "mask", CommandOptions.Kind.VALUE);
        dress.then(CommandManager.literal("terrain")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "dress terrain"))
            .then(OptionsArgument.attach(dressRadius(), dressTerrain,
                (ctx, o) -> UtilSubcommandExecutors.dress(ctx, "terrain", o.value("ground", ""), o))));
        dress.then(CommandManager.literal("decorations")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "dress decorations"))
            .then(OptionsArgument.attach(dressRadius(), dressDecor,
                (ctx, o) -> UtilSubcommandExecutors.dress(ctx, "decorations", o.flag("tall") ? "tall" : "", o))));
        dress.then(CommandManager.literal("crops")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "dress crops"))
            .then(CommandManager.argument("crop", StringArgumentType.word())
                .suggests((ctx, b) -> CommandSource.suggestMatching(
                    java.util.List.of("wheat", "carrots", "potatoes", "beetroots"), b))
                .then(OptionsArgument.attach(dressRadius(), dressCrops,
                    (ctx, o) -> UtilSubcommandExecutors.dress(ctx, "crops",
                        StringArgumentType.getString(ctx, "crop") + (o.flag("grown") ? ":grown" : ""), o)))));
        dress.then(CommandManager.literal("clear")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "dress clear"))
            .then(OptionsArgument.attach(dressRadius(), dressClear,
                (ctx, o) -> UtilSubcommandExecutors.dress(ctx, "clear", "", o))));
        near.then(dress);

        // /bp near state <property> [at=]: one state property of a block (the one looked at) turned to its next value
        near.then(CommandManager.literal("state")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "state"))
            .then(OptionsArgument.attach(CommandManager.argument("property", StringArgumentType.word())
                    .suggests((ctx, b) -> CommandSource.suggestMatching(
                        java.util.List.of("facing", "half", "axis", "open", "waterlogged", "shape", "type"), b)),
                OptionsArgument.AT, UtilSubcommandExecutors::blockState)));

        // /bp near sign "<line>" ... (up to four) [at=]: the front text of a sign (the one looked at)
        com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, String> signLines = null;
        for (int i = 4; i >= 1; i--) {
            var line = CommandManager.argument("line" + i, StringArgumentType.string());
            if (signLines != null) line.then(signLines);   // before the options slot: a quoted line is not an option
            final int lines = i;
            signLines = OptionsArgument.attach(line, OptionsArgument.AT,
                (ctx, o) -> UtilSubcommandExecutors.signText(ctx, lines, o));
        }
        near.then(CommandManager.literal("sign")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "sign"))
            .then(signLines));

        // ========== PLAYER SPEED COMMAND ==========
        sys.then(CommandManager.literal("speed")
            .executes(UtilCommandExecutor::executeSpeedInfo)
            .then(CommandManager.argument("multiplier", DoubleArgumentType.doubleArg(0.1, 10.0))
                .executes(UtilCommandExecutor::executeSpeedSet))
            .then(CommandManager.literal("reset")
                .executes(UtilCommandExecutor::executeSpeedReset)));

        // ========== BIOME COMMANDS ==========
        var biome = CommandManager.literal("biome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "world", "biome"));
        biome.then(CommandManager.literal("list")
            .executes(ctx -> UtilCommandExecutor.executeBiomeList(ctx, 1))
            .then(CommandManager.argument("page", IntegerArgumentType.integer(1))
                .executes(ctx -> UtilCommandExecutor.executeBiomeList(ctx, IntegerArgumentType.getInteger(ctx, "page")))));

        biome.then(CommandManager.literal("info")
            .executes(UtilCommandExecutor::executeBiomeInfo));
        worldCat.then(biome);

        // ========== ENTITY COMMANDS ==========
        var mobsOpts = OptionsArgument.declare(
            "armorstands", CommandOptions.Kind.BOOLEAN,
            "at", CommandOptions.Kind.VALUE);
        remove.then(CommandManager.literal("mobs")
            .executes(ctx -> UtilCommandExecutor.executeButcher(ctx, EditLimits.searchRadius(), ""))
            .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.searchRadius()),
                mobsOpts, (ctx, o) -> UtilCommandExecutor.executeButcher(ctx,
                    NumberArguments.searchRadius(ctx, "radius"), o)))
            .then(OptionsArgument.slot(mobsOpts,
                (ctx, o) -> UtilCommandExecutor.executeButcher(ctx, EditLimits.searchRadius(), o))));

        remove.then(CommandManager.literal("entity")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "remove entity"))
            .then(OptionsArgument.attach(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    String[] types = {"all", "items", "arrows", "boats", "minecarts", "xp", "paintings", "itemframes", "projectiles"};
                    for (String t : types) builder.suggest(t);
                    return builder.buildFuture();
                })
                .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.searchRadius()),
                    OptionsArgument.AT, UtilCommandExecutor::executeRemove)),
                OptionsArgument.AT, UtilCommandExecutor::executeRemoveDefault)));

        near.then(remove);

        // ========== CALCULATOR ==========
        sys.then(CommandManager.literal("calculate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "system", "calculate"))
            .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                .executes(UtilCommandExecutor::executeCalc)));

        // ========== SEARCH ITEM ==========
        sys.then(CommandManager.literal("searchitem")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "system", "searchitem"))
            .then(CommandManager.argument("query", StringArgumentType.word())
                .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilSearchItemHandler
                    .executeSearchItem(ctx, StringArgumentType.getString(ctx, "query"), 1))
                .then(CommandManager.argument("page", IntegerArgumentType.integer(1))
                    .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilSearchItemHandler
                        .executeSearchItem(ctx,
                            StringArgumentType.getString(ctx, "query"),
                            IntegerArgumentType.getInteger(ctx, "page"))))));

        // ========== LIMIT ==========
        // /bp mask source <mask|none> — FastAsyncWorldEdit's //gsmask: what every brush of yours sees, and what a
        //     copy or cut takes (the rest of the box is left out)
        mask.then(CommandManager.literal("source")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "mask", "source"))
            .then(CommandManager.argument("mask", MaskArgumentType.mask())
                .executes(ctx -> UtilSubcommandExecutors.setGlobalExtra(ctx, true, StringArgumentType.getString(ctx, "mask")))));
        // /bp mask transform <steps|none> — FastAsyncWorldEdit's //gtransform: where every brush dab and selection
        //     edit of yours writes (offset x y z; spread d; scale s; rotate deg — ";" between steps)
        mask.then(CommandManager.literal("transform")
            .then(CommandManager.argument("transform", StringArgumentType.greedyString())
                .executes(ctx -> UtilSubcommandExecutors.setGlobalExtra(ctx, false, StringArgumentType.getString(ctx, "transform")))));

        // /bp mask texture <mask|#clipboard|none> — FastAsyncWorldEdit's //gtexture: the blocks your #color patterns
        //     and pictures (gen image, the image brush) pick from — the palette's blocks the mask matches, or those
        //     in your clipboard
        mask.then(CommandManager.literal("texture")
            .then(CommandManager.argument("blocks", StringArgumentType.greedyString())
                .suggests((ctx, b) -> CommandSource.suggestMatching(
                    List.of("none", "clipboard()", "#wool", "#terracotta"), b))
                .executes(ctx -> UtilSubcommandExecutors.setGtexture(ctx, StringArgumentType.getString(ctx, "blocks")))));

        // FastAsyncWorldEdit's /cancel is /bp system job cancel all (JobControlCommands)

        // /bp system job confirm — FastAsyncWorldEdit's /confirm: runs the edit held for being over your limit
        //     (or the GUI paste held for being over the server's)
        job.then(CommandManager.literal("confirm")
            .executes(ctx -> {
                var player = ctx.getSource().getPlayer();
                if (player == null) return 0;
                return ServerPreflightManager.confirmPendingAction(player) ? 1 : 0;
            }));

        sys.then(CommandManager.literal("limit")
            .executes(UtilCommandExecutor::executeLimitInfo)
            .then(CommandManager.argument("blocks", IntegerArgumentType.integer(1, 20_000_000))
                .suggests((ctx, builder) -> {
                    for (String s : new String[]{"100000","500000","1000000","unlimited"})
                        builder.suggest(s);
                    return builder.buildFuture();
                })
                .executes(ctx -> UtilCommandExecutor.executeLimit(ctx, IntegerArgumentType.getInteger(ctx, "blocks"))))
            .then(CommandManager.literal("unlimited")
                .executes(ctx -> UtilCommandExecutor.executeLimit(ctx, -1))));

        // ========== FAST MODE ==========
        sys.then(CommandManager.literal("fast")
            .executes(UtilCommandExecutor::executeFastToggle)
            .then(CommandManager.literal("on")
                .executes(ctx -> UtilCommandExecutor.executeFastSet(ctx, true)))
            .then(CommandManager.literal("off")
                .executes(ctx -> UtilCommandExecutor.executeFastSet(ctx, false))));

        // ========== CHUNKS ==========
        // The chunks of the selection, or of a radius around the player, generated before building out there: an edit
        // that meets land never generated makes it as it goes (see FabricWorldAccess), which is the slow part of it.
        worldCat.then(CommandManager.literal("pregenerate")
            .executes(UtilPregenHandler::executeSelection)
            .then(CommandManager.literal("status")
                .executes(UtilPregenHandler::executeStatus))
            .then(CommandManager.literal("stop")
                .executes(UtilPregenHandler::executeStop))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                .executes(ctx -> UtilPregenHandler.executeRadius(ctx, IntegerArgumentType.getInteger(ctx, "radius")))));

        // ========== PHYSICS ==========
        // Off by default (Axiom-style): edits leave sand floating and water still.
        sys.then(CommandManager.literal("physics")
            .executes(ctx -> UtilSubcommandExecutors.executePhysics(ctx, null))
            .then(CommandManager.literal("on")
                .executes(ctx -> UtilSubcommandExecutors.executePhysics(ctx, true)))
            .then(CommandManager.literal("off")
                .executes(ctx -> UtilSubcommandExecutors.executePhysics(ctx, false))));

        // ========== PERF (WorldEdit's //perf: side effects one by one) ==========
        sys.then(CommandManager.literal("performance")
            .executes(UtilSubcommandExecutors::perfBox)
            .then(CommandManager.argument("effect", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (SideEffects.Effect e : SideEffects.Effect.values()) builder.suggest(e.id());
                    builder.suggest("all");
                    return builder.buildFuture();
                })
                .executes(ctx -> UtilSubcommandExecutors.perf(ctx, StringArgumentType.getString(ctx, "effect"), null))
                .then(CommandManager.argument("state", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (SideEffects.State s : SideEffects.State.values()) builder.suggest(s.id());
                        return builder.buildFuture();
                    })
                    .executes(ctx -> UtilSubcommandExecutors.perf(ctx, StringArgumentType.getString(ctx, "effect"),
                        StringArgumentType.getString(ctx, "state"))))));

        // ========== TIMEOUT (WorldEdit's //timeout) ==========
        sys.then(CommandManager.literal("timeout")
            .executes(ctx -> UtilSubcommandExecutors.timeout(ctx, -1))
            .then(CommandManager.argument("ms", IntegerArgumentType.integer(0, 3_600_000))
                .executes(ctx -> UtilSubcommandExecutors.timeout(ctx, IntegerArgumentType.getInteger(ctx, "ms")))));

        // ========== EXTINGUISH (WorldEdit's /ex [radius] [at=x,y,z]) ==========
        near.then(CommandManager.literal("extinguish")
            .executes(ctx -> UtilSubcommandExecutors.extinguish(ctx, Math.min(40, EditLimits.workloadRadius())))
            .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.workloadRadius()),
                OptionsArgument.AT_MASK, (ctx, o) -> UtilSubcommandExecutors.extinguish(ctx,
                    NumberArguments.workloadRadius(ctx, "radius"), o)))
            .then(OptionsArgument.slot(OptionsArgument.AT_MASK,
                (ctx, o) -> UtilSubcommandExecutors.extinguish(ctx, Math.min(40, EditLimits.workloadRadius()), o))));

        // ========== NATURE AROUND PLAYER ==========
        near.then(CommandManager.literal("forest")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "forest"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> CommandSource.suggestMatching(
                    FeatureScatter.treeTypes(), builder))
                .then(OptionsArgument.attach(
                    CommandManager.argument("radius", NumberArguments.workloadRadius())
                        .then(OptionsArgument.attach(CommandManager.argument("density", NumberArguments.density()),
                            OptionsArgument.AT_MASK, (ctx, o) -> executeNearForest(ctx, NumberArguments.density(ctx, "density"), o))),
                    OptionsArgument.AT_MASK, (ctx, o) -> executeNearForest(ctx, 5, o)))));

        near.then(CommandManager.literal("pumpkins")
            .executes(ctx -> executeNearPumpkins(ctx, Math.min(10, EditLimits.workloadRadius()), 2, CommandOptions.none()))
            .then(OptionsArgument.attach(
                CommandManager.argument("radius", NumberArguments.workloadRadius())
                    .then(OptionsArgument.attach(CommandManager.argument("density", NumberArguments.density()),
                        OptionsArgument.AT_MASK, (ctx, o) -> executeNearPumpkins(ctx,
                            NumberArguments.workloadRadius(ctx, "radius"),
                            NumberArguments.density(ctx, "density"), o))),
                OptionsArgument.AT_MASK, (ctx, o) -> executeNearPumpkins(ctx, NumberArguments.workloadRadius(ctx, "radius"), 2, o)))
            .then(OptionsArgument.slot(OptionsArgument.AT_MASK,
                (ctx, o) -> executeNearPumpkins(ctx, Math.min(10, EditLimits.workloadRadius()), 2, o))));

        near.then(CommandManager.literal("flora")
            .executes(ctx -> executeNearFlora(ctx, Math.min(10, EditLimits.workloadRadius()), 20, CommandOptions.none()))
            .then(OptionsArgument.attach(
                CommandManager.argument("radius", NumberArguments.workloadRadius())
                    .then(OptionsArgument.attach(CommandManager.argument("density", NumberArguments.density()),
                        OptionsArgument.AT_MASK, (ctx, o) -> executeNearFlora(ctx,
                            NumberArguments.workloadRadius(ctx, "radius"),
                            (int) Math.round(NumberArguments.density(ctx, "density")), o))),
                OptionsArgument.AT_MASK, (ctx, o) -> executeNearFlora(ctx, NumberArguments.workloadRadius(ctx, "radius"), 20, o)))
            .then(OptionsArgument.slot(OptionsArgument.AT_MASK,
                (ctx, o) -> executeNearFlora(ctx, Math.min(10, EditLimits.workloadRadius()), 20, o))));

        // ========== PLACEMENT (WorldEdit's //placement, //toggleplace) ==========
        sys.then(CommandManager.literal("placement")
            .executes(UtilSubcommandExecutors::showPlacement)
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"player", "pos1", "min", "max", "world"}) builder.suggest(t);
                    return builder.buildFuture();
                })
                .executes(ctx -> UtilSubcommandExecutors.setPlacement(ctx, 0, 0, 0))
                .then(CommandManager.argument("dx", IntegerArgumentType.integer())
                    .then(CommandManager.argument("dy", IntegerArgumentType.integer())
                        .then(CommandManager.argument("dz", IntegerArgumentType.integer())
                            .executes(ctx -> UtilSubcommandExecutors.setPlacement(ctx, IntegerArgumentType.getInteger(ctx, "dx"),
                                IntegerArgumentType.getInteger(ctx, "dy"), IntegerArgumentType.getInteger(ctx, "dz"))))))));
        sys.then(CommandManager.literal("toggleplace")
            .executes(ctx -> {
                var player = ctx.getSource().getPlayer();
                if (player == null) return 0;
                Placement.toggle(player);
                return UtilSubcommandExecutors.showPlacement(ctx);
            }));

        // ========== SET LIGHT (FastAsyncWorldEdit's //setblocklight, //setskylight, //removelighting) ==========
        // the stored light level of every block in the selection, set outright (undoable); the game keeps it
        // until something nearby makes it work that spot out again
        worldCat.then(CommandManager.literal("setblocklight")
            .then(CommandManager.argument("level", IntegerArgumentType.integer(0, 15))
                .executes(ctx -> UtilSubcommandExecutors.setLight(ctx, false, IntegerArgumentType.getInteger(ctx, "level")))));
        worldCat.then(CommandManager.literal("setskylight")
            .then(CommandManager.argument("level", IntegerArgumentType.integer(0, 15))
                .executes(ctx -> UtilSubcommandExecutors.setLight(ctx, true, IntegerArgumentType.getInteger(ctx, "level")))));
        worldCat.then(CommandManager.literal("removelighting")
            .executes(ctx -> UtilSubcommandExecutors.setLight(ctx, null, 0)));

        // ========== FIX LIGHTING ==========
        worldCat.then(CommandManager.literal("relight")
            .executes(ctx -> WorldRelight.start(ctx.getSource())));
        worldCat.then(CommandManager.literal("chunkinfo")
            .executes(SelTransformHandler::executeChunkInfo));

        parent.then(near);
        parent.then(worldCat);
        parent.then(mask);
        // these join the sel and sys nodes registered before: Brigadier merges children of a node with the same name
        parent.then(sel);
        sys.then(job);
        parent.then(sys);
    }

    public static boolean isFastMode(String playerId) {
        return UtilCommandExecutor.isFastMode(playerId);
    }

    public static int getPlayerLimit(String playerId) {
        return UtilCommandExecutor.getPlayerLimit(playerId);
    }

    private static int executeNearForest(CommandContext<ServerCommandSource> ctx, double density, CommandOptions options)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        BlockPos3i center = at == null ? null : BlockPos3i.of(at[0], at[1], at[2]);
        String type = StringArgumentType.getString(ctx, "type");
        int radius = NumberArguments.workloadRadius(ctx, "radius");
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        return FeatureScatter.report(ctx.getSource(),
            FeatureScatter.forestGen(player, radius, type, density, center, options.value("mask", null)), type);
    }

    private static int executeNearPumpkins(CommandContext<ServerCommandSource> ctx, int radius, double density, CommandOptions options) {
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        BlockPos3i center = at == null ? null : BlockPos3i.of(at[0], at[1], at[2]);
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        return FeatureScatter.report(ctx.getSource(),
            FeatureScatter.pumpkins(player, radius, density, center, options.value("mask", null)), "pumpkins");
    }

    private static int executeNearFlora(CommandContext<ServerCommandSource> ctx, int radius, int density, CommandOptions options) {
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        return ShapeCommandExecutor.execute(ctx, "flora " + radius + " " + density, at, options.value("mask", null), null);
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, Integer> dressRadius() {
        return CommandManager.argument("radius", NumberArguments.brushRadius());
    }
}
