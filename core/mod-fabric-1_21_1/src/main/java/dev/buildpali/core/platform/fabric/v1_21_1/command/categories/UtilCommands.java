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

public final class UtilCommands {

    private UtilCommands() {}

    /** /bp util gtexture: the palette blocks the player's colours pick from; "none" gives back all of them. */
    private static int setGtexture(CommandContext<ServerCommandSource> ctx, String value) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        String v = value.trim();
        java.util.function.Predicate<String> allowed;
        if (v.equalsIgnoreCase("none")) {
            dev.buildpali.core.logic.edit.ImagePalette.restrict(id, null);
            ctx.getSource().sendFeedback(() -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.util.gtexture.cleared"), false);
            return 1;
        }
        if (v.equalsIgnoreCase("#clipboard") || v.equalsIgnoreCase("#copy")) {
            var clipboard = dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.getPlayerClipboard(id);
            java.util.Set<String> ids = new java.util.HashSet<>();
            if (clipboard != null) clipboard.streamBlocks().forEach(e -> { if (e.block() != null) ids.add(e.block().getId()); });
            allowed = ids::contains;
        } else {
            try {
                var mask = dev.buildpali.core.logic.edit.mask.MaskParser.parse(v);
                allowed = blockId -> mask.test(dev.buildpali.api.world.BlockPos3i.ZERO, blockId);
            } catch (Exception e) {
                ctx.getSource().sendError(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(
                    "msg.error", "message", String.valueOf(e.getMessage())));
                return 0;
            }
        }
        int count = dev.buildpali.core.logic.edit.ImagePalette.count(allowed);
        if (count == 0) {
            ctx.getSource().sendError(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.util.gtexture.none", "value", v));
            return 0;
        }
        dev.buildpali.core.logic.edit.ImagePalette.restrict(id, allowed);
        ctx.getSource().sendFeedback(() -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.util.gtexture.set",
            "count", String.valueOf(count), "value", v), false);
        return 1;
    }

    /** /bp util gsmask (source) or /bp util gtransform for the player; "none" takes it off. */
    private static int setGlobalExtra(CommandContext<ServerCommandSource> ctx, boolean source, String value) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        String v = value.trim();
        boolean off = v.equalsIgnoreCase("none");
        try {
            if (source) {
                if (!off) dev.buildpali.core.logic.edit.mask.MaskParser.parse(v);
                dev.buildpali.core.platform.fabric.v1_21_1.service.BrushExtras.setGlobalSourceMask(id, off ? null : v);
            } else {
                dev.buildpali.core.platform.fabric.v1_21_1.service.BrushExtras.setGlobalTransform(id,
                    off ? null : dev.buildpali.core.logic.brush.BrushTransform.parse(v));
            }
        } catch (Exception e) {
            ctx.getSource().sendError(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(
                "msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
        String key = (source ? "msg.util.gsmask" : "msg.util.gtransform") + (off ? ".cleared" : ".set");
        ctx.getSource().sendFeedback(() -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(key, "value", v), false);
        return 1;
    }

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
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "util"));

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
                .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilAnalysisHandler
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
                        .then(centerCoordsArgument(ctx2 -> {
                            int size = IntegerArgumentType.getInteger(ctx2, "size");
                            String from = PatternArgumentType.getPattern(ctx2, "from");
                            String to = PatternArgumentType.getPattern(ctx2, "to");
                            return UtilCommandExecutor.executeWithCenterCoords(ctx2, "replacenear " + size + " " + from + " " + to);
                        }))))));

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
            .then(CommandManager.argument("biome", net.minecraft.command.argument.IdentifierArgumentType.identifier())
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

        // ========== LIMIT ==========
        // /bp util gsmask <mask|none> — FastAsyncWorldEdit's //gsmask: what every brush of yours sees, and what a
        //     copy or cut takes (the rest of the box is left out)
        util.then(CommandManager.literal("gsmask")
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(ctx -> setGlobalExtra(ctx, true, StringArgumentType.getString(ctx, "mask")))));
        // /bp util gtransform <steps|none> — FastAsyncWorldEdit's //gtransform: where every brush dab and selection
        //     edit of yours writes (offset x y z; spread d; scale s; rotate deg — ";" between steps)
        util.then(CommandManager.literal("gtransform")
            .then(CommandManager.argument("transform", StringArgumentType.greedyString())
                .executes(ctx -> setGlobalExtra(ctx, false, StringArgumentType.getString(ctx, "transform")))));

        // /bp util gtexture <mask|#clipboard|none> — FastAsyncWorldEdit's //gtexture: the blocks your #color patterns
        //     and pictures (gen image, the image brush) pick from — the palette's blocks the mask matches, or those
        //     in your clipboard
        util.then(CommandManager.literal("gtexture")
            .then(CommandManager.argument("blocks", StringArgumentType.greedyString())
                .suggests((ctx, b) -> net.minecraft.command.CommandSource.suggestMatching(
                    java.util.List.of("none", "#clipboard", "##wool", "##terracotta"), b))
                .executes(ctx -> setGtexture(ctx, StringArgumentType.getString(ctx, "blocks")))));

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
                return dev.buildpali.core.platform.fabric.v1_21_1.service.ServerPreflightManager.confirmPendingAction(player) ? 1 : 0;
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

        // ========== PHYSICS ==========
        // Off by default (Axiom-style): edits leave sand floating and water still.
        util.then(CommandManager.literal("physics")
            .executes(ctx -> executePhysics(ctx, null))
            .then(CommandManager.literal("on")
                .executes(ctx -> executePhysics(ctx, true)))
            .then(CommandManager.literal("off")
                .executes(ctx -> executePhysics(ctx, false))));

        // ========== PERF (WorldEdit's //perf: side effects one by one) ==========
        util.then(CommandManager.literal("perf")
            .executes(UtilCommands::perfBox)
            .then(CommandManager.argument("effect", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (SideEffects.Effect e : SideEffects.Effect.values()) builder.suggest(e.id());
                    builder.suggest("all");
                    return builder.buildFuture();
                })
                .executes(ctx -> perf(ctx, StringArgumentType.getString(ctx, "effect"), null))
                .then(CommandManager.argument("state", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (SideEffects.State s : SideEffects.State.values()) builder.suggest(s.id());
                        return builder.buildFuture();
                    })
                    .executes(ctx -> perf(ctx, StringArgumentType.getString(ctx, "effect"),
                        StringArgumentType.getString(ctx, "state"))))));

        // ========== TIMEOUT (WorldEdit's //timeout) ==========
        util.then(CommandManager.literal("timeout")
            .executes(ctx -> timeout(ctx, -1))
            .then(CommandManager.argument("ms", IntegerArgumentType.integer(0, 3_600_000))
                .executes(ctx -> timeout(ctx, IntegerArgumentType.getInteger(ctx, "ms")))));

        // ========== EXTINGUISH (WorldEdit's /ex [radius]) ==========
        for (String name : new String[]{"extinguish", "ex"}) {
            util.then(CommandManager.literal(name)
                .executes(ctx -> extinguish(ctx, 40))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 200))
                    .executes(ctx -> extinguish(ctx, IntegerArgumentType.getInteger(ctx, "radius")))));
        }

        // ========== PLACEMENT (WorldEdit's //placement, //toggleplace) ==========
        util.then(CommandManager.literal("placement")
            .executes(ctx -> showPlacement(ctx))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"player", "pos1", "min", "max", "world"}) builder.suggest(t);
                    return builder.buildFuture();
                })
                .executes(ctx -> setPlacement(ctx, 0, 0, 0))
                .then(CommandManager.argument("dx", IntegerArgumentType.integer())
                    .then(CommandManager.argument("dy", IntegerArgumentType.integer())
                        .then(CommandManager.argument("dz", IntegerArgumentType.integer())
                            .executes(ctx -> setPlacement(ctx, IntegerArgumentType.getInteger(ctx, "dx"),
                                IntegerArgumentType.getInteger(ctx, "dy"), IntegerArgumentType.getInteger(ctx, "dz"))))))));
        util.then(CommandManager.literal("toggleplace")
            .executes(ctx -> {
                var player = ctx.getSource().getPlayer();
                if (player == null) return 0;
                dev.buildpali.core.platform.fabric.v1_21_1.service.Placement.toggle(player);
                return showPlacement(ctx);
            }));

        // ========== SET LIGHT (FastAsyncWorldEdit's //setblocklight, //setskylight, //removelighting) ==========
        // the stored light level of every block in the selection, set outright (undoable); the game keeps it
        // until something nearby makes it work that spot out again
        util.then(CommandManager.literal("setblocklight")
            .then(CommandManager.argument("level", IntegerArgumentType.integer(0, 15))
                .executes(ctx -> setLight(ctx, false, IntegerArgumentType.getInteger(ctx, "level")))));
        util.then(CommandManager.literal("setskylight")
            .then(CommandManager.argument("level", IntegerArgumentType.integer(0, 15))
                .executes(ctx -> setLight(ctx, true, IntegerArgumentType.getInteger(ctx, "level")))));
        util.then(CommandManager.literal("removelighting")
            .executes(ctx -> setLight(ctx, null, 0)));

        // ========== FIX LIGHTING ==========
        util.then(CommandManager.literal("fixlighting")
            .executes(UtilCommandExecutor::executeFixLighting));
        util.then(CommandManager.literal("light")
            .executes(UtilCommandExecutor::executeFixLighting));

        parent.then(util);
    }

    /** {@code on} null toggles. */
    /** Shows ({@code ms} < 0) or sets how long generate, deform and the script brush may run. */
    private static int timeout(CommandContext<ServerCommandSource> ctx, long ms) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        if (ms >= 0) dev.buildpali.core.platform.fabric.v1_21_1.service.Placement.setTimeout(id, ms);
        long now = dev.buildpali.core.platform.fabric.v1_21_1.service.Placement.timeout(id);
        player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(now <= 0 ? "msg.util.timeout.none" : "msg.util.timeout",
            "ms", String.valueOf(now)), false);
        return 1;
    }

    /** Fire and soul fire within {@code radius} of the player go, through the session (undoable). */
    private static int extinguish(CommandContext<ServerCommandSource> ctx, int radius) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        var world = player.getServerWorld();
        var centre = player.getBlockPos();
        dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner.apply(player, session -> {
            var air = new dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl("minecraft:air");
            long r2 = (long) radius * radius;
            int n = 0;
            for (net.minecraft.util.math.BlockPos p : net.minecraft.util.math.BlockPos.iterate(
                    centre.add(-radius, -radius, -radius), centre.add(radius, radius, radius))) {
                if (p.getSquaredDistance(centre) > r2 || world.isOutOfHeightLimit(p)) continue;
                if (!world.getBlockState(p).isIn(net.minecraft.registry.tag.BlockTags.FIRE)) continue;
                session.setBlock(dev.buildpali.api.world.BlockPos3i.of(p.getX(), p.getY(), p.getZ()), air);
                n++;
            }
            player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.util.extinguished",
                "count", String.valueOf(n), "radius", String.valueOf(radius)), false);
        });
        return 1;
    }

    private static int showPlacement(CommandContext<ServerCommandSource> ctx) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.util.placement",
            "placement", dev.buildpali.core.platform.fabric.v1_21_1.service.Placement.describe(player)), false);
        return 1;
    }

    private static int setPlacement(CommandContext<ServerCommandSource> ctx, int dx, int dy, int dz) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String name = StringArgumentType.getString(ctx, "type");
        var type = dev.buildpali.core.platform.fabric.v1_21_1.service.Placement.parse(name);
        if (type == null) {
            ctx.getSource().sendError(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.util.placement.unknown", "type", name));
            return 0;
        }
        dev.buildpali.core.platform.fabric.v1_21_1.service.Placement.set(player, type, dx, dy, dz);
        return showPlacement(ctx);
    }

    private static int executePhysics(com.mojang.brigadier.context.CommandContext<net.minecraft.server.command.ServerCommandSource> ctx,
                                      Boolean on) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        boolean next = on != null ? on
            : !dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics.isEnabled(id);
        dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics.setEnabled(id, next);
        ctx.getSource().sendFeedback(() -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(next ? "msg.physics.on" : "msg.physics.off"), false);
        return 1;
    }

    /** Blocks one light edit may set. */
    private static final long LIGHT_MAX_VOLUME = 4_000_000L;

    /** {@code sky} true: sky light; false: block light; null: both to {@code level} (removelighting). */
    private static int setLight(CommandContext<ServerCommandSource> ctx, Boolean sky, int level) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        var sel = dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.getPlayerSelection(id);
        if (sel == null || !sel.isComplete()) {
            ctx.getSource().sendError(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.error", "message",
                "No selection! Set pos1/pos2 first."));
            return 0;
        }
        var min = sel.getMin();
        var max = sel.getMax();
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > LIGHT_MAX_VOLUME) {
            ctx.getSource().sendError(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.light.too_big",
                "count", String.valueOf(volume), "max", String.valueOf(LIGHT_MAX_VOLUME)));
            return 0;
        }
        net.minecraft.world.LightType[] types = sky == null
            ? new net.minecraft.world.LightType[]{net.minecraft.world.LightType.BLOCK, net.minecraft.world.LightType.SKY}
            : new net.minecraft.world.LightType[]{sky ? net.minecraft.world.LightType.SKY : net.minecraft.world.LightType.BLOCK};
        String what = dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.getLocalizedString(
            sky == null ? "msg.light.type.both" : sky ? "msg.light.type.sky" : "msg.light.type.block");
        // in the player's queue with their other edits, on the server thread
        dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner.inOrder(player, () -> {
            var history = dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices.getHistoryService();
            if (history != null && types.length > 1) history.startCompound(id, "Remove lighting");
            int changed = 0, skipped = 0;
            try {
                for (net.minecraft.world.LightType t : types) {
                    var r = dev.buildpali.core.platform.fabric.v1_21_1.service.LightEdits.set(player.getServerWorld(), id, min, max, t, level);
                    if (r.change() != null && history != null) history.record(id, r.change());
                    changed += r.changed();
                    skipped += r.skipped();
                }
            } finally {
                if (history != null && types.length > 1) history.endCompound(id);
            }
            player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.light.set",
                "type", what, "level", String.valueOf(level), "count", String.valueOf(changed),
                "skipped", String.valueOf(skipped)), false);
            return java.util.concurrent.CompletableFuture.completedFuture(null);
        });
        return 1;
    }

    private static String effectName(SideEffects.Effect e) {
        return dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.getLocalizedString("msg.perf.effect." + e.id());
    }

    private static String stateName(SideEffects.State s) {
        return dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.getLocalizedString("msg.perf.state." + s.id());
    }

    /** {@code /bp util perf}: each side effect with its states, the current one lit, the others clickable. */
    private static int perfBox(CommandContext<ServerCommandSource> ctx) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        SideEffects.Settings now = SideEffects.of(player.getUuidAsString());
        net.minecraft.text.MutableText box = dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.title")
            .formatted(net.minecraft.util.Formatting.GOLD);
        for (SideEffects.Effect e : SideEffects.Effect.values()) {
            net.minecraft.text.MutableText line = net.minecraft.text.Text.literal("\n ");
            SideEffects.State[] shown = e.canDelay ? SideEffects.State.values()
                : new SideEffects.State[]{SideEffects.State.ON, SideEffects.State.OFF};
            for (SideEffects.State s : shown) {
                net.minecraft.text.MutableText opt = net.minecraft.text.Text.literal("[" + stateName(s) + "]");
                if (now.get(e) == s) {
                    opt.formatted(net.minecraft.util.Formatting.GREEN, net.minecraft.util.Formatting.BOLD)
                        .styled(st -> st.withHoverEvent(new net.minecraft.text.HoverEvent(net.minecraft.text.HoverEvent.Action.SHOW_TEXT,
                            dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.current"))));
                } else {
                    opt.formatted(net.minecraft.util.Formatting.GRAY)
                        .styled(st -> st.withClickEvent(new net.minecraft.text.ClickEvent(net.minecraft.text.ClickEvent.Action.RUN_COMMAND,
                                "/bp util perf " + e.id() + " " + s.id()))
                            .withHoverEvent(new net.minecraft.text.HoverEvent(net.minecraft.text.HoverEvent.Action.SHOW_TEXT,
                                dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.change_to", "state", stateName(s)))));
                }
                line.append(opt).append(" ");
            }
            line.append(net.minecraft.text.Text.literal(effectName(e)).formatted(net.minecraft.util.Formatting.WHITE))
                .append(net.minecraft.text.Text.literal(" - ").formatted(net.minecraft.util.Formatting.DARK_GRAY))
                .append(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.effect." + e.id() + ".desc")
                    .formatted(net.minecraft.util.Formatting.GRAY));
            box.append(line);
        }
        player.sendMessage(box, false);
        return 1;
    }

    /** {@code /bp util perf <effect|all> [state]}: shows or sets one side effect, or sets them all. */
    private static int perf(CommandContext<ServerCommandSource> ctx, String effectArg, String stateArg) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String id = player.getUuidAsString();
        boolean all = "all".equalsIgnoreCase(effectArg);
        SideEffects.Effect effect = all ? null : SideEffects.Effect.parse(effectArg);
        if (!all && effect == null) {
            ctx.getSource().sendError(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.unknown", "effect", effectArg));
            return 0;
        }
        if (stateArg == null) {
            if (all) return perfBox(ctx);
            player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.get",
                "effect", effectName(effect), "state", stateName(SideEffects.of(id).get(effect))), false);
            return 1;
        }
        SideEffects.State state = SideEffects.State.parse(stateArg);
        if (state == null) {
            ctx.getSource().sendError(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.bad_state", "state", stateArg));
            return 0;
        }
        if (all) {
            SideEffects.setAll(id, state);
            ctx.getSource().sendFeedback(() -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.set_all",
                "state", stateName(state)), false);
            return 1;
        }
        if (state == SideEffects.State.DELAYED && !effect.canDelay) {
            ctx.getSource().sendError(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.no_delay",
                "effect", effectName(effect)));
            return 0;
        }
        if (SideEffects.of(id).get(effect) == state) {
            player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.already",
                "effect", effectName(effect), "state", stateName(state)), false);
            return 1;
        }
        SideEffects.set(id, effect, state);
        ctx.getSource().sendFeedback(() -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.perf.set",
            "effect", effectName(effect), "state", stateName(state)), false);
        return 1;
    }

    public static boolean isFastMode(String playerId) {
        return UtilCommandExecutor.isFastMode(playerId);
    }

    public static int getPlayerLimit(String playerId) {
        return UtilCommandExecutor.getPlayerLimit(playerId);
    }
}
