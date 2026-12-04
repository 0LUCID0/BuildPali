package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.UtilCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import java.util.Objects;
import java.util.function.Function;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTransform;
import dev.buildpali.core.logic.edit.ImagePalette;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilAnalysisHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilPregenHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushExtras;
import dev.buildpali.core.platform.fabric.v1_21_1.service.LightEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ServerPreflightManager;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.IdentifierArgumentType;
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
 * Registers the non-selection /bp utilities: near-player removal and fixes, global masks, limits, fast mode and world info.
 */
public final class UtilCommands {

    private UtilCommands() {}

    private static RequiredArgumentBuilder<ServerCommandSource, Integer> centerCoordsArgument(
            Function<CommandContext<ServerCommandSource>, Integer> executor) {
        return CommandManager.argument("x", IntegerArgumentType.integer())
            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                    .executes(executor::apply)));
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        Objects.requireNonNull(dispatcher);
        LiteralArgumentBuilder<ServerCommandSource> util = CommandManager.literal("util")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "util"));

        // ========== MASK COMMANDS ==========
        util.then(CommandManager.literal("mask")
            .executes(UtilCommandExecutor::executeMaskClear)
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(UtilCommandExecutor::executeMaskSet)));

        util.then(CommandManager.literal("gmask")
            .executes(UtilCommandExecutor::executeGmaskClear)
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(UtilCommandExecutor::executeGmaskSet)));

        // ========== ANALYSIS COMMANDS (selection required) ==========
        util.then(CommandManager.literal("count")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "count"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(UtilCommandExecutor::executeCount)));

        util.then(CommandManager.literal("distr")
            .executes(ctx -> UtilCommandExecutor.executeDistr(ctx, false))
            .then(CommandManager.literal("-c")
                .executes(ctx -> UtilCommandExecutor.executeDistr(ctx, true)))
            // -d: one line per block state (WorldEdit's //distr -d), e.g. each stair facing
            .then(CommandManager.literal("-d")
                .executes(ctx -> UtilAnalysisHandler
                    .executeDistr(ctx, false, true))));

        // ========== WATER/LAVA COMMANDS (player position or specified coords) ==========
        util.then(CommandManager.literal("drain")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "drain"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                .executes(UtilCommandExecutor::executeDrain)
                .then(centerCoordsArgument(ctx2 -> {
                    int radius = IntegerArgumentType.getInteger(ctx2, "radius");
                    return UtilCommandExecutor.executeWithCenterCoords(ctx2, "drain " + radius);
                }))));

        util.then(CommandManager.literal("fixwater")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "fixwater"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                .executes(UtilCommandExecutor::executeFixWater)
                .then(centerCoordsArgument(ctx2 -> {
                    int radius = IntegerArgumentType.getInteger(ctx2, "radius");
                    return UtilCommandExecutor.executeWithCenterCoords(ctx2, "fixwater " + radius);
                }))));

        util.then(CommandManager.literal("fixlava")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "fixlava"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                .executes(UtilCommandExecutor::executeFixLava)
                .then(centerCoordsArgument(ctx2 -> {
                    int radius = IntegerArgumentType.getInteger(ctx2, "radius");
                    return UtilCommandExecutor.executeWithCenterCoords(ctx2, "fixlava " + radius);
                }))));

        // ========== REMOVE COMMANDS (player position or specified coords) ==========
        util.then(CommandManager.literal("removeabove")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "removeabove"))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 256))
                .executes(ctx -> UtilCommandExecutor.executeRemoveAbove(ctx, IntegerArgumentType.getInteger(ctx, "size"), 256))
                .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 384))
                    .executes(ctx -> UtilCommandExecutor.executeRemoveAbove(ctx,
                        IntegerArgumentType.getInteger(ctx, "size"),
                        IntegerArgumentType.getInteger(ctx, "height")))
                    .then(centerCoordsArgument(ctx2 -> {
                        int size = IntegerArgumentType.getInteger(ctx2, "size");
                        int height = IntegerArgumentType.getInteger(ctx2, "height");
                        return UtilCommandExecutor.executeWithCenterCoords(ctx2, "removeabove " + size + " " + height);
                    })))));

        util.then(CommandManager.literal("removebelow")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "removebelow"))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 256))
                .executes(ctx -> UtilCommandExecutor.executeRemoveBelow(ctx, IntegerArgumentType.getInteger(ctx, "size"), 256))
                .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 384)) // matches "depth" argument in register
                    .executes(ctx -> UtilCommandExecutor.executeRemoveBelow(ctx,
                        IntegerArgumentType.getInteger(ctx, "size"),
                        IntegerArgumentType.getInteger(ctx, "height")))
                    .then(centerCoordsArgument(ctx2 -> {
                        int size = IntegerArgumentType.getInteger(ctx2, "size");
                        int depth = IntegerArgumentType.getInteger(ctx2, "height");
                        return UtilCommandExecutor.executeWithCenterCoords(ctx2, "removebelow " + size + " " + depth);
                    })))));

        util.then(CommandManager.literal("removenear")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "removenear"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 256))
                    .executes(UtilCommandExecutor::executeRemoveNear)
                    .then(centerCoordsArgument(ctx2 -> {
                        String block = PatternArgumentType.getPattern(ctx2, "block");
                        int size = IntegerArgumentType.getInteger(ctx2, "size");
                        return UtilCommandExecutor.executeWithCenterCoords(ctx2, "removenear " + block + " " + size);
                    })))));

        util.then(CommandManager.literal("replacenear")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "replacenear"))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 256))
                .then(CommandManager.argument("from", PatternArgumentType.pattern())
                    .then(CommandManager.argument("to", PatternArgumentType.pattern())
                        .executes(UtilCommandExecutor::executeReplaceNear)
                        .then(centerCoordsArgument(ctx2 -> UtilCommandExecutor.executeReplaceNearAt(
                            ctx2,
                            IntegerArgumentType.getInteger(ctx2, "x"),
                            IntegerArgumentType.getInteger(ctx2, "y"),
                            IntegerArgumentType.getInteger(ctx2, "z")
                        )))))));

        // ========== FILL COMMANDS (player position) ==========
        util.then(CommandManager.literal("fill")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "fill"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                    .executes(ctx -> UtilCommandExecutor.executeFill(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 1))
                    .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> UtilCommandExecutor.executeFill(ctx,
                            IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "depth")))))));

        util.then(CommandManager.literal("fillr")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "fillr"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                    .executes(UtilCommandExecutor::executeFillRecursive))));

        // ========== PLAYER SPEED COMMAND ==========
        util.then(CommandManager.literal("speed")
            .executes(UtilCommandExecutor::executeSpeedInfo)
            .then(CommandManager.argument("multiplier", DoubleArgumentType.doubleArg(0.1, 10.0))
                .executes(UtilCommandExecutor::executeSpeedSet))
            .then(CommandManager.literal("reset")
                .executes(UtilCommandExecutor::executeSpeedReset)));

        // ========== BIOME COMMANDS ==========
        util.then(CommandManager.literal("setbiome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "setbiome"))
            .then(CommandManager.argument("biome", IdentifierArgumentType.identifier())
                .suggests((ctx, builder) -> {
                    try {
                        var world = ctx.getSource().getWorld();
                        var biomeRegistry = world.getRegistryManager().get(RegistryKeys.BIOME);
                        biomeRegistry.getIds().forEach(id -> builder.suggest(id.toString()));
                    } catch (Exception ignored) {}
                    return builder.buildFuture();
                })
                .executes(UtilCommandExecutor::executeSetBiome)));

        util.then(CommandManager.literal("biomelist")
            .executes(ctx -> UtilCommandExecutor.executeBiomeList(ctx, 1))
            .then(CommandManager.argument("page", IntegerArgumentType.integer(1))
                .executes(ctx -> UtilCommandExecutor.executeBiomeList(ctx, IntegerArgumentType.getInteger(ctx, "page")))));

        util.then(CommandManager.literal("biomeinfo")
            .executes(UtilCommandExecutor::executeBiomeInfo));

        // ========== ENTITY COMMANDS ==========
        util.then(CommandManager.literal("butcher")
            .executes(ctx -> UtilCommandExecutor.executeButcher(ctx, -1, ""))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(-1, 256))
                .executes(ctx -> UtilCommandExecutor.executeButcher(ctx, IntegerArgumentType.getInteger(ctx, "radius"), ""))
                .then(CommandManager.argument("flags", StringArgumentType.greedyString())
                    .executes(ctx -> UtilCommandExecutor.executeButcher(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"),
                        StringArgumentType.getString(ctx, "flags"))))));

        util.then(CommandManager.literal("remove")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "remove"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    String[] types = {"all", "items", "arrows", "boats", "minecarts", "xp", "paintings", "itemframes", "projectiles"};
                    for (String t : types) builder.suggest(t);
                    return builder.buildFuture();
                })
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(-1, 256))
                    .executes(UtilCommandExecutor::executeRemove))));

        // ========== SUPER PICKAXE COMMANDS ==========
        LiteralArgumentBuilder<ServerCommandSource> sp = CommandManager.literal("sp")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "sp"));

        sp.then(CommandManager.literal("single")
            .executes(ctx -> UtilCommandExecutor.executeSuperPickaxe(ctx, "single", 0)));

        sp.then(CommandManager.literal("area")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 10))
                .executes(ctx -> UtilCommandExecutor.executeSuperPickaxe(ctx, "area", IntegerArgumentType.getInteger(ctx, "radius")))));

        sp.then(CommandManager.literal("recur")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 10))
                .executes(ctx -> UtilCommandExecutor.executeSuperPickaxe(ctx, "recur", IntegerArgumentType.getInteger(ctx, "radius")))));

        sp.then(CommandManager.literal("off")
            .executes(ctx -> UtilCommandExecutor.executeSuperPickaxe(ctx, "off", 0)));

        util.then(sp);

        // ========== CALCULATOR ==========
        util.then(CommandManager.literal("calc")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "calc"))
            .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                .executes(UtilCommandExecutor::executeCalc)));

        // ========== SEARCH ITEM ==========
        util.then(CommandManager.literal("searchitem")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "searchitem"))
            .then(CommandManager.argument("query", StringArgumentType.word())
                .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilSearchItemHandler
                    .executeSearchItem(ctx, StringArgumentType.getString(ctx, "query"), 1))
                .then(CommandManager.argument("page", IntegerArgumentType.integer(1))
                    .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilSearchItemHandler
                        .executeSearchItem(ctx,
                            StringArgumentType.getString(ctx, "query"),
                            IntegerArgumentType.getInteger(ctx, "page"))))));

        // ========== LIMIT ==========
        // /bp util gsmask <mask|none> — FastAsyncWorldEdit's //gsmask: what every brush of yours sees, and what a
        //     copy or cut takes (the rest of the box is left out)
        util.then(CommandManager.literal("gsmask")
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(ctx -> UtilSubcommandExecutors.setGlobalExtra(ctx, true, StringArgumentType.getString(ctx, "mask")))));
        // /bp util gtransform <steps|none> — FastAsyncWorldEdit's //gtransform: where every brush dab and selection
        //     edit of yours writes (offset x y z; spread d; scale s; rotate deg — ";" between steps)
        util.then(CommandManager.literal("gtransform")
            .then(CommandManager.argument("transform", StringArgumentType.greedyString())
                .executes(ctx -> UtilSubcommandExecutors.setGlobalExtra(ctx, false, StringArgumentType.getString(ctx, "transform")))));

        // /bp util gtexture <mask|#clipboard|none> — FastAsyncWorldEdit's //gtexture: the blocks your #color patterns
        //     and pictures (gen image, the image brush) pick from — the palette's blocks the mask matches, or those
        //     in your clipboard
        util.then(CommandManager.literal("gtexture")
            .then(CommandManager.argument("blocks", StringArgumentType.greedyString())
                .suggests((ctx, b) -> CommandSource.suggestMatching(
                    List.of("none", "#clipboard", "##wool", "##terracotta"), b))
                .executes(ctx -> UtilSubcommandExecutors.setGtexture(ctx, StringArgumentType.getString(ctx, "blocks")))));

        // /bp util cancel — FastAsyncWorldEdit's /cancel: every edit of yours, running or waiting, cancelled
        util.then(CommandManager.literal("cancel")
            .executes(JobControlCommands::handleCancelAll));

        // /bp util confirm — FastAsyncWorldEdit's /confirm: runs the edit held for being over your limit
        //     (or the GUI paste held for being over the server's). The hold message named "/bp confirm",
        //     which didn't exist.
        util.then(CommandManager.literal("confirm")
            .executes(ctx -> {
                var player = ctx.getSource().getPlayer();
                if (player == null) return 0;
                return ServerPreflightManager.confirmPendingAction(player) ? 1 : 0;
            }));

        util.then(CommandManager.literal("limit")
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
        util.then(CommandManager.literal("fast")
            .executes(UtilCommandExecutor::executeFastToggle)
            .then(CommandManager.literal("on")
                .executes(ctx -> UtilCommandExecutor.executeFastSet(ctx, true)))
            .then(CommandManager.literal("off")
                .executes(ctx -> UtilCommandExecutor.executeFastSet(ctx, false))));

        // ========== CHUNKS ==========
        // The chunks of the selection, or of a radius around the player, generated before building out there: an edit
        // that meets land never generated makes it as it goes (see FabricWorldAccess), which is the slow part of it.
        util.then(CommandManager.literal("pregen")
            .executes(UtilPregenHandler::executeSelection)
            .then(CommandManager.literal("status")
                .executes(UtilPregenHandler::executeStatus))
            .then(CommandManager.literal("stop")
                .executes(UtilPregenHandler::executeStop))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                .executes(ctx -> UtilPregenHandler.executeRadius(ctx, IntegerArgumentType.getInteger(ctx, "radius")))));

        // ========== PHYSICS ==========
        // Off by default (Axiom-style): edits leave sand floating and water still.
        util.then(CommandManager.literal("physics")
            .executes(ctx -> UtilSubcommandExecutors.executePhysics(ctx, null))
            .then(CommandManager.literal("on")
                .executes(ctx -> UtilSubcommandExecutors.executePhysics(ctx, true)))
            .then(CommandManager.literal("off")
                .executes(ctx -> UtilSubcommandExecutors.executePhysics(ctx, false))));

        // ========== PERF (WorldEdit's //perf: side effects one by one) ==========
        util.then(CommandManager.literal("perf")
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
        util.then(CommandManager.literal("timeout")
            .executes(ctx -> UtilSubcommandExecutors.timeout(ctx, -1))
            .then(CommandManager.argument("ms", IntegerArgumentType.integer(0, 3_600_000))
                .executes(ctx -> UtilSubcommandExecutors.timeout(ctx, IntegerArgumentType.getInteger(ctx, "ms")))));

        // ========== EXTINGUISH (WorldEdit's /ex [radius]) ==========
        for (String name : new String[]{"extinguish", "ex"}) {
            util.then(CommandManager.literal(name)
                .executes(ctx -> UtilSubcommandExecutors.extinguish(ctx, 40))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 200))
                    .executes(ctx -> UtilSubcommandExecutors.extinguish(ctx, IntegerArgumentType.getInteger(ctx, "radius")))));
        }

        // ========== PLACEMENT (WorldEdit's //placement, //toggleplace) ==========
        util.then(CommandManager.literal("placement")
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
        util.then(CommandManager.literal("toggleplace")
            .executes(ctx -> {
                var player = ctx.getSource().getPlayer();
                if (player == null) return 0;
                Placement.toggle(player);
                return UtilSubcommandExecutors.showPlacement(ctx);
            }));

        // ========== SET LIGHT (FastAsyncWorldEdit's //setblocklight, //setskylight, //removelighting) ==========
        // the stored light level of every block in the selection, set outright (undoable); the game keeps it
        // until something nearby makes it work that spot out again
        util.then(CommandManager.literal("setblocklight")
            .then(CommandManager.argument("level", IntegerArgumentType.integer(0, 15))
                .executes(ctx -> UtilSubcommandExecutors.setLight(ctx, false, IntegerArgumentType.getInteger(ctx, "level")))));
        util.then(CommandManager.literal("setskylight")
            .then(CommandManager.argument("level", IntegerArgumentType.integer(0, 15))
                .executes(ctx -> UtilSubcommandExecutors.setLight(ctx, true, IntegerArgumentType.getInteger(ctx, "level")))));
        util.then(CommandManager.literal("removelighting")
            .executes(ctx -> UtilSubcommandExecutors.setLight(ctx, null, 0)));

        // ========== FIX LIGHTING ==========
        util.then(CommandManager.literal("fixlighting")
            .executes(UtilCommandExecutor::executeFixLighting));
        util.then(CommandManager.literal("light")
            .executes(UtilCommandExecutor::executeFixLighting));

        parent.then(util);
    }

    public static boolean isFastMode(String playerId) {
        return UtilCommandExecutor.isFastMode(playerId);
    }

    public static int getPlayerLimit(String playerId) {
        return UtilCommandExecutor.getPlayerLimit(playerId);
    }
}
