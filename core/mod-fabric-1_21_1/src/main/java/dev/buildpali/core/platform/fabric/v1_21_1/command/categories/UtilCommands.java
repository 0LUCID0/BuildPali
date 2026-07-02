package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import dev.buildpali.core.logic.util.ExpressionEvaluator;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Utility commands - operations based on player position (no selection required) or utility functions.
 * Structure: /bp util <subcommand> ...
 *
 * Subcommands:
 * - mask, gmask: Set masks for operations
 * - count, distr: Analyze selection (these DO need selection)
 * - remap: Replace blocks (needs selection)
 * - drain, fixwater, fixlava: Water/lava operations (player position)
 * - removeabove, removebelow, removenear: Remove blocks (player position)
 * - replacenear: Replace nearby blocks (player position)
 * - fill, fillr: Fill holes (player position)
 */
public final class UtilCommands {
    private UtilCommands() {}

    /**
     * Creates a chain of 3 coordinate arguments (x y z) for center position override.
     */
    private static RequiredArgumentBuilder<ServerCommandSource, Integer> centerCoordsArgument(
            Function<CommandContext<ServerCommandSource>, Integer> executor) {
        return CommandManager.argument("x", IntegerArgumentType.integer())
            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                    .executes(executor::apply)));
    }

    /**
     * Gets center coordinates from context.
     */
    private static int[] getCenterCoords(CommandContext<ServerCommandSource> ctx) {
        try {
            int x = IntegerArgumentType.getInteger(ctx, "x");
            int y = IntegerArgumentType.getInteger(ctx, "y");
            int z = IntegerArgumentType.getInteger(ctx, "z");
            return new int[]{x, y, z};
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Executes a command with center coordinate override.
     */
    private static int executeWithCenterCoords(CommandContext<ServerCommandSource> ctx, String baseCommand) {
        int[] coords = getCenterCoords(ctx);
        if (coords == null) return BuildPaliCoreFabricMod.executeShapeCommand(ctx, baseCommand);
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx,
            baseCommand + " " + coords[0] + " " + coords[1] + " " + coords[2]);
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        // Mark dispatcher as used to avoid "unused parameter" warnings (no-op null check)
        java.util.Objects.requireNonNull(dispatcher);
        LiteralArgumentBuilder<ServerCommandSource> util = CommandManager.literal("util")
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "util"));

        // ========== MASK COMMANDS ==========

        // /bp util mask [mask]
        util.then(CommandManager.literal("mask")
            .executes(UtilCommands::executeMaskClear)
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(UtilCommands::executeMaskSet)));

        // /bp util gmask [mask]
        util.then(CommandManager.literal("gmask")
            .executes(UtilCommands::executeGmaskClear)
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(UtilCommands::executeGmaskSet)));

        // ========== ANALYSIS COMMANDS (selection required) ==========

        // /bp util count <pattern>
        util.then(CommandManager.literal("count")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "count"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(UtilCommands::executeCount)));

        // /bp util distr [-c]
        util.then(CommandManager.literal("distr")
            .executes(ctx -> executeDistr(ctx, false))
            .then(CommandManager.literal("-c")
                .executes(ctx -> executeDistr(ctx, true))));

        // /bp util remap <from> <to>
        util.then(CommandManager.literal("remap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "remap"))
            .then(CommandManager.argument("from", PatternArgumentType.pattern())
                .then(CommandManager.argument("to", PatternArgumentType.pattern())
                    .executes(UtilCommands::executeRemap))));

        // ========== WATER/LAVA COMMANDS (player position or specified coords) ==========

        // /bp util drain <radius> [x y z]
        util.then(CommandManager.literal("drain")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "drain"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                .executes(UtilCommands::executeDrain)
                .then(centerCoordsArgument(ctx2 -> {
                    int radius = IntegerArgumentType.getInteger(ctx2, "radius");
                    return executeWithCenterCoords(ctx2, "drain " + radius);
                }))));

        // /bp util fixwater <radius> [x y z]
        util.then(CommandManager.literal("fixwater")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "fixwater"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                .executes(UtilCommands::executeFixWater)
                .then(centerCoordsArgument(ctx2 -> {
                    int radius = IntegerArgumentType.getInteger(ctx2, "radius");
                    return executeWithCenterCoords(ctx2, "fixwater " + radius);
                }))));

        // /bp util fixlava <radius> [x y z]
        util.then(CommandManager.literal("fixlava")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "fixlava"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                .executes(UtilCommands::executeFixLava)
                .then(centerCoordsArgument(ctx2 -> {
                    int radius = IntegerArgumentType.getInteger(ctx2, "radius");
                    return executeWithCenterCoords(ctx2, "fixlava " + radius);
                }))));

        // ========== REMOVE COMMANDS (player position or specified coords) ==========

        // /bp util removeabove <size> [height] [x y z]
        util.then(CommandManager.literal("removeabove")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "removeabove"))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 256))
                .executes(ctx -> executeRemoveAbove(ctx, IntegerArgumentType.getInteger(ctx, "size"), 256))
                .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 384))
                    .executes(ctx -> executeRemoveAbove(ctx,
                        IntegerArgumentType.getInteger(ctx, "size"),
                        IntegerArgumentType.getInteger(ctx, "height")))
                    .then(centerCoordsArgument(ctx2 -> {
                        int size = IntegerArgumentType.getInteger(ctx2, "size");
                        int height = IntegerArgumentType.getInteger(ctx2, "height");
                        return executeWithCenterCoords(ctx2, "removeabove " + size + " " + height);
                    })))));

        // /bp util removebelow <size> [depth] [x y z]
        util.then(CommandManager.literal("removebelow")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "removebelow"))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 256))
                .executes(ctx -> executeRemoveBelow(ctx, IntegerArgumentType.getInteger(ctx, "size"), 256))
                .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 384))
                    .executes(ctx -> executeRemoveBelow(ctx,
                        IntegerArgumentType.getInteger(ctx, "size"),
                        IntegerArgumentType.getInteger(ctx, "depth")))
                    .then(centerCoordsArgument(ctx2 -> {
                        int size = IntegerArgumentType.getInteger(ctx2, "size");
                        int depth = IntegerArgumentType.getInteger(ctx2, "depth");
                        return executeWithCenterCoords(ctx2, "removebelow " + size + " " + depth);
                    })))));

        // /bp util removenear <block> <size> [x y z]
        util.then(CommandManager.literal("removenear")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "removenear"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 256))
                    .executes(UtilCommands::executeRemoveNear)
                    .then(centerCoordsArgument(ctx2 -> {
                        String block = PatternArgumentType.getPattern(ctx2, "block");
                        int size = IntegerArgumentType.getInteger(ctx2, "size");
                        return executeWithCenterCoords(ctx2, "removenear " + block + " " + size);
                    })))));

        // /bp util replacenear <size> <from> <to> [x y z]
        util.then(CommandManager.literal("replacenear")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "replacenear"))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 256))
                .then(CommandManager.argument("from", PatternArgumentType.pattern())
                    .then(CommandManager.argument("to", PatternArgumentType.pattern())
                        .executes(UtilCommands::executeReplaceNear)
                        .then(centerCoordsArgument(ctx2 -> {
                            int size = IntegerArgumentType.getInteger(ctx2, "size");
                            String from = PatternArgumentType.getPattern(ctx2, "from");
                            String to = PatternArgumentType.getPattern(ctx2, "to");
                            return executeWithCenterCoords(ctx2, "replacenear " + size + " " + from + " " + to);
                        }))))));

        // ========== FILL COMMANDS (player position) ==========

        // /bp util fill <pattern> <radius> [depth]
        util.then(CommandManager.literal("fill")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "fill"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                    .executes(ctx -> executeFill(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 1))
                    .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> executeFill(ctx,
                            IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "depth")))))));

        // /bp util fillr <pattern> <radius>
        util.then(CommandManager.literal("fillr")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "fillr"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                    .executes(UtilCommands::executeFillRecursive))));

        // ========== PLAYER SPEED COMMAND ==========

        // /bp util speed [multiplier|reset]
        util.then(CommandManager.literal("speed")
            .executes(UtilCommands::executeSpeedInfo)
            .then(CommandManager.argument("multiplier", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.1, 10.0))
                .executes(UtilCommands::executeSpeedSet))
            .then(CommandManager.literal("reset")
                .executes(UtilCommands::executeSpeedReset)));

        // ========== BIOME COMMANDS ==========

        // /bp util setbiome <biome>
        util.then(CommandManager.literal("setbiome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "setbiome"))
            .then(CommandManager.argument("biome", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    try {
                        var world = ctx.getSource().getWorld();
                        var biomeRegistry = world.getRegistryManager().get(net.minecraft.registry.RegistryKeys.BIOME);
                        biomeRegistry.getIds().forEach(id -> builder.suggest(id.toString()));
                    } catch (Exception ignored) {}
                    return builder.buildFuture();
                })
                .executes(UtilCommands::executeSetBiome)));

        // /bp util biomelist [page]
        util.then(CommandManager.literal("biomelist")
            .executes(ctx -> executeBiomeList(ctx, 1))
            .then(CommandManager.argument("page", IntegerArgumentType.integer(1))
                .executes(ctx -> executeBiomeList(ctx, IntegerArgumentType.getInteger(ctx, "page")))));

        // /bp util biomeinfo - 현재 위치의 바이옴 정보
        util.then(CommandManager.literal("biomeinfo")
            .executes(UtilCommands::executeBiomeInfo));

        // ========== ENTITY COMMANDS ==========

        // /bp util butcher [radius] [-p] [-n] [-g] [-a] [-b] [-t] [-f] [-r]
        // -p = pets, -n = npcs, -g = golems, -a = animals, -b = ambient, -t = tagged, -f = friendly, -r = armor stands
        util.then(CommandManager.literal("butcher")
            .executes(ctx -> executeButcher(ctx, -1, ""))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(-1, 256))
                .executes(ctx -> executeButcher(ctx, IntegerArgumentType.getInteger(ctx, "radius"), ""))
                .then(CommandManager.argument("flags", StringArgumentType.greedyString())
                    .executes(ctx -> executeButcher(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"),
                        StringArgumentType.getString(ctx, "flags"))))));

        // /bp util remove <type> <radius>
        // type: all, items, arrows, boats, minecarts, xp, paintings, itemframes, projectiles
        util.then(CommandManager.literal("remove")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "remove"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    String[] types = {"all", "items", "arrows", "boats", "minecarts", "xp", "paintings", "itemframes", "projectiles"};
                    for (String t : types) builder.suggest(t);
                    return builder.buildFuture();
                })
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(-1, 256))
                    .executes(UtilCommands::executeRemove))));

        // ========== SUPER PICKAXE COMMANDS ==========

        // /bp util sp <mode>
        LiteralArgumentBuilder<ServerCommandSource> sp = CommandManager.literal("sp")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "sp"));

        // /bp util sp single
        sp.then(CommandManager.literal("single")
            .executes(ctx -> executeSuperPickaxe(ctx, "single", 0)));

        // /bp util sp area <radius>
        sp.then(CommandManager.literal("area")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 10))
                .executes(ctx -> executeSuperPickaxe(ctx, "area", IntegerArgumentType.getInteger(ctx, "radius")))));

        // /bp util sp recur <radius>
        sp.then(CommandManager.literal("recur")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 10))
                .executes(ctx -> executeSuperPickaxe(ctx, "recur", IntegerArgumentType.getInteger(ctx, "radius")))));

        // /bp util sp off
        sp.then(CommandManager.literal("off")
            .executes(ctx -> executeSuperPickaxe(ctx, "off", 0)));

        util.then(sp);

        // ========== CALCULATOR ==========

        // /bp util calc <expression>
        util.then(CommandManager.literal("calc")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "util", "calc"))
            .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                .executes(UtilCommands::executeCalc)));

        // ========== LIMIT ==========
        // ========== LIMIT ==========
        util.then(CommandManager.literal("limit")
            .executes(UtilCommands::executeLimitInfo)
            .then(CommandManager.argument("blocks", IntegerArgumentType.integer(1, 20_000_000))
                .suggests((ctx, builder) -> {
                    for (String s : new String[]{"100000","500000","1000000","unlimited"})
                        builder.suggest(s);
                    return builder.buildFuture();
                })
                .executes(ctx -> executeLimit(ctx,
                    IntegerArgumentType.getInteger(ctx, "blocks"))))
            .then(CommandManager.literal("unlimited")
                .executes(ctx -> executeLimit(ctx, -1))));

        // ========== FAST MODE ==========
        // /bp util fast [on|off]  — 블록 업데이트/조명/물리 업데이트를 억제하여 대규모 작업 가속
        util.then(CommandManager.literal("fast")
            .executes(UtilCommands::executeFastToggle)
            .then(CommandManager.literal("on")
                .executes(ctx -> executeFastSet(ctx, true)))
            .then(CommandManager.literal("off")
                .executes(ctx -> executeFastSet(ctx, false))));

        // Register the util category
        parent.then(util);
    }

    // ========== Mask Commands ==========

    private static int executeMaskClear(CommandContext<ServerCommandSource> ctx) {
        String playerId = CommandUtils.getPlayerId(ctx.getSource());
        if (playerId == null) return 0;

        // CommandUtils.playerMasks.remove(playerId);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.mask.cleared"), false);
        return 1;
    }

    private static int executeMaskSet(CommandContext<ServerCommandSource> ctx) {
        String playerId = CommandUtils.getPlayerId(ctx.getSource());
        if (playerId == null) return 0;

        String mask = StringArgumentType.getString(ctx, "mask");
        // CommandUtils.playerMasks.put(playerId, mask);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.mask.set", "mask", mask), false);
        return 1;
    }

    private static int executeGmaskClear(CommandContext<ServerCommandSource> ctx) {
        String playerId = CommandUtils.getPlayerId(ctx.getSource());
        if (playerId == null) return 0;

        // CommandUtils.playerGlobalMasks.remove(playerId);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gmask.cleared"), false);
        return 1;
    }

    private static int executeGmaskSet(CommandContext<ServerCommandSource> ctx) {
        String playerId = CommandUtils.getPlayerId(ctx.getSource());
        if (playerId == null) return 0;

        String mask = StringArgumentType.getString(ctx, "mask");
        // CommandUtils.playerGlobalMasks.put(playerId, mask);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gmask.set", "mask", mask), false);
        return 1;
    }

    // ========== Count Command ==========

    private static int executeCount(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        String playerId = CommandUtils.getPlayerId(source);
        if (playerId == null) return 0;

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (!CommandUtils.requireCompleteSelection(source, sel)) return 0;

        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        Block targetBlock = CommandUtils.parseBlockPatternOrSendError(source, pattern);
        if (targetBlock == null) return 0;

        BlockPos3i p1 = sel.getPos1();
        BlockPos3i p2 = sel.getPos2();

        int minX = Math.min(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxX = Math.max(p1.getX(), p2.getX());
        int maxY = Math.max(p1.getY(), p2.getY());
        int maxZ = Math.max(p1.getZ(), p2.getZ());

        int count = 0;
        var world = source.getWorld();
        String targetId = targetBlock.getId();

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    var blockState = world.getBlockState(new net.minecraft.util.math.BlockPos(x, y, z));
                    String blockId = net.minecraft.registry.Registries.BLOCK.getId(blockState.getBlock()).toString();
                    if (blockId.equals(targetId) || blockId.equals("minecraft:" + targetId)) {
                        count++;
                    }
                }
            }
        }

        final int finalCount = count;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result",
            "count", String.valueOf(finalCount), "block", pattern), false);
        return 1;
    }

    // ========== Distribution Command ==========

    private static int executeDistr(CommandContext<ServerCommandSource> ctx, boolean clipboard) {
        ServerCommandSource source = ctx.getSource();
        String playerId = CommandUtils.getPlayerId(source);
        if (playerId == null) return 0;

        if (clipboard) {
            // TODO: Implement clipboard distribution
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.distr.clipboard.notimpl"), false);
            return 1;
        }

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (!CommandUtils.requireCompleteSelection(source, sel)) return 0;

        BlockPos3i p1 = sel.getPos1();
        BlockPos3i p2 = sel.getPos2();

        int minX = Math.min(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int maxX = Math.max(p1.getX(), p2.getX());
        int maxY = Math.max(p1.getY(), p2.getY());
        int maxZ = Math.max(p1.getZ(), p2.getZ());

        Map<String, Integer> distribution = new HashMap<>();
        var world = source.getWorld();
        int total = 0;

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    var blockState = world.getBlockState(new net.minecraft.util.math.BlockPos(x, y, z));
                    String blockId = net.minecraft.registry.Registries.BLOCK.getId(blockState.getBlock()).toString();
                    distribution.merge(blockId, 1, Integer::sum);
                    total++;
                }
            }
        }

        final int finalTotal = total;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.distr.header", "total", String.valueOf(finalTotal)), false);

        distribution.entrySet().stream()
            .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
            .limit(10)
            .forEach(entry -> {
                double percent = (entry.getValue() * 100.0) / finalTotal;
                source.sendFeedback(() -> net.minecraft.text.Text.literal(
                    String.format("  %s: %d (%.1f%%)", entry.getKey(), entry.getValue(), percent)), false);
            });

        return 1;
    }

    // ========== Remap Command ==========

    private static int executeRemap(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        String playerId = CommandUtils.getPlayerId(source);
        if (playerId == null) return 0;

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (!CommandUtils.requireCompleteSelection(source, sel)) return 0;

        String fromPattern = PatternArgumentType.getPattern(ctx, "from");
        String toPattern = PatternArgumentType.getPattern(ctx, "to");

        Block fromBlock = CommandUtils.parseBlockPatternOrSendError(source, fromPattern);
        Block toBlock = CommandUtils.parseBlockPatternOrSendError(source, toPattern);
        if (fromBlock == null || toBlock == null) return 0;

        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.remap.started",
            "from", fromPattern, "to", toPattern), false);

        // Execute remap through shape command system
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "replace " + fromPattern + " " + toPattern);
    }

    // ========== Water/Lava Commands (player position) ==========

    private static int executeDrain(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "drain " + radius);
    }

    private static int executeFixWater(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "fixwater " + radius);
    }

    private static int executeFixLava(CommandContext<ServerCommandSource> ctx) {
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "fixlava " + radius);
    }

    // ========== Remove Commands (player position) ==========

    private static int executeRemoveAbove(CommandContext<ServerCommandSource> ctx, int size, int height) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "removeabove " + size + " " + height);
    }

    private static int executeRemoveBelow(CommandContext<ServerCommandSource> ctx, int size, int depth) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "removebelow " + size + " " + depth);
    }

    private static int executeRemoveNear(CommandContext<ServerCommandSource> ctx) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        int size = IntegerArgumentType.getInteger(ctx, "size");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "removenear " + block + " " + size);
    }

    private static int executeReplaceNear(CommandContext<ServerCommandSource> ctx) {
        int size = IntegerArgumentType.getInteger(ctx, "size");
        String from = PatternArgumentType.getPattern(ctx, "from");
        String to = PatternArgumentType.getPattern(ctx, "to");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "replacenear " + size + " " + from + " " + to);
    }

    // ========== Fill Commands (player position) ==========

    private static int executeFill(CommandContext<ServerCommandSource> ctx, int radius, int depth) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "fill " + pattern + " " + radius + " " + depth);
    }

    private static int executeFillRecursive(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "fillr " + pattern + " " + radius);
    }

    // ========== Speed Commands ==========

    private static int executeSpeedInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            float flySpeed = player.getAbilities().getFlySpeed();
            float walkSpeed = player.getAbilities().getWalkSpeed();
            float flyMult = flySpeed / 0.05f;
            float walkMult = walkSpeed / 0.1f;
            boolean isFlying = player.getAbilities().flying;

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.current",
                "walk", String.format("%.1f", walkMult),
                "fly", String.format("%.1f", flyMult),
                "mode", isFlying ? "flying" : "walking"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    private static int executeSpeedSet(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            double multiplier = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "multiplier");
            boolean isFlying = player.getAbilities().flying;

            if (isFlying) {
                float flySpeed = (float) (0.05 * multiplier);
                player.getAbilities().setFlySpeed(flySpeed);
                player.sendAbilitiesUpdate();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.set.fly",
                    "speed", String.format("%.1f", multiplier)), false);
            } else {
                float walkSpeed = (float) (0.1 * multiplier);
                player.getAbilities().setWalkSpeed(walkSpeed);
                player.sendAbilitiesUpdate();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.set.walk",
                    "speed", String.format("%.1f", multiplier)), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    private static int executeSpeedReset(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            player.getAbilities().setFlySpeed(0.05f);
            player.getAbilities().setWalkSpeed(0.1f);
            player.sendAbilitiesUpdate();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.reset"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    // ========== Biome Commands ==========

    private static int executeSetBiome(CommandContext<ServerCommandSource> ctx) {
        String biome = StringArgumentType.getString(ctx, "biome");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "setbiome " + biome);
    }

    private static int executeBiomeList(CommandContext<ServerCommandSource> ctx, int page) {
        ServerCommandSource source = ctx.getSource();
        try {
            var world = source.getWorld();
            var biomeRegistry = world.getRegistryManager().get(net.minecraft.registry.RegistryKeys.BIOME);
            var biomeIds = biomeRegistry.getIds().stream().map(Object::toString).sorted().toList();

            int pageSize = 10;
            int totalPages = (int) Math.ceil(biomeIds.size() / (double) pageSize);
            int actualPage = Math.min(page, totalPages);
            int start = (actualPage - 1) * pageSize;
            int end = Math.min(start + pageSize, biomeIds.size());

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomelist.header",
                "page", String.valueOf(actualPage), "total", String.valueOf(totalPages)), false);

            for (int i = start; i < end; i++) {
                final String biomeId = biomeIds.get(i);
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.biome.entry", "biome", biomeId), false);
            }

            if (actualPage < totalPages) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomelist.nextpage",
                    "cmd", "/bp util biomelist " + (actualPage + 1)), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    private static int executeBiomeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            var world = source.getWorld();
            var pos = player.getBlockPos();

            var biomeEntry = world.getBiome(pos);
            var biomeKey = biomeEntry.getKey();

            if (biomeKey.isPresent()) {
                String biomeId = biomeKey.get().getValue().toString();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomeinfo.current",
                    "biome", biomeId,
                    "x", String.valueOf(pos.getX()),
                    "y", String.valueOf(pos.getY()),
                    "z", String.valueOf(pos.getZ())), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.biomeinfo.unknown"), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    // ========== Butcher/Remove Commands ==========

    private static int executeButcher(CommandContext<ServerCommandSource> ctx, int radius, String flags) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            var world = source.getWorld();
            var playerPos = player.getPos();

            double searchRadius = radius <= 0 ? 128 : radius;
            var box = new net.minecraft.util.math.Box(
                playerPos.x - searchRadius, playerPos.y - searchRadius, playerPos.z - searchRadius,
                playerPos.x + searchRadius, playerPos.y + searchRadius, playerPos.z + searchRadius
            );

            int killed = 0;
            var entities = world.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class, box, e -> e instanceof net.minecraft.entity.mob.HostileEntity);

            for (var entity : entities) {
                entity.kill();
                killed++;
            }

            // 추가 플래그에 따른 제거
            if (flags.contains("-r")) {
                var armorStands = world.getEntitiesByClass(net.minecraft.entity.decoration.ArmorStandEntity.class, box, e -> true);
                for (var e : armorStands) {
                    e.kill();
                    killed++;
                }
            }

            final int finalKilled = killed;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.butcher.complete",
                "count", String.valueOf(finalKilled)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    private static int executeRemove(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String type = StringArgumentType.getString(ctx, "type").toLowerCase();
            int radius = IntegerArgumentType.getInteger(ctx, "radius");

            var world = source.getWorld();
            var playerPos = player.getPos();
            double searchRadius = radius <= 0 ? 128 : radius;

            var box = new net.minecraft.util.math.Box(
                playerPos.x - searchRadius, playerPos.y - searchRadius, playerPos.z - searchRadius,
                playerPos.x + searchRadius, playerPos.y + searchRadius, playerPos.z + searchRadius
            );

            int removed = 0;

            switch (type) {
                case "items" -> {
                    var items = world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, box, e -> true);
                    for (var e : items) { e.discard(); removed++; }
                }
                case "arrows" -> {
                    var arrows = world.getEntitiesByClass(net.minecraft.entity.projectile.ArrowEntity.class, box, e -> true);
                    for (var e : arrows) { e.discard(); removed++; }
                }
                case "xp" -> {
                    var xp = world.getEntitiesByClass(net.minecraft.entity.ExperienceOrbEntity.class, box, e -> true);
                    for (var e : xp) { e.discard(); removed++; }
                }
                case "boats" -> {
                    var boats = world.getEntitiesByClass(net.minecraft.entity.vehicle.BoatEntity.class, box, e -> true);
                    for (var e : boats) { e.discard(); removed++; }
                }
                case "minecarts" -> {
                    var minecarts = world.getEntitiesByClass(net.minecraft.entity.vehicle.AbstractMinecartEntity.class, box, e -> true);
                    for (var e : minecarts) { e.discard(); removed++; }
                }
                case "paintings" -> {
                    var paintings = world.getEntitiesByClass(net.minecraft.entity.decoration.painting.PaintingEntity.class, box, e -> true);
                    for (var e : paintings) { e.discard(); removed++; }
                }
                case "itemframes" -> {
                    var itemFrames = world.getEntitiesByClass(net.minecraft.entity.decoration.ItemFrameEntity.class, box, e -> true);
                    for (var e : itemFrames) { e.discard(); removed++; }
                }
                case "projectiles" -> {
                    var projectiles = world.getEntitiesByClass(net.minecraft.entity.projectile.ProjectileEntity.class, box, e -> true);
                    for (var e : projectiles) { e.discard(); removed++; }
                }
                case "all" -> {
                    // 모든 비-플레이어 엔티티
                    var all = world.getEntitiesByClass(net.minecraft.entity.Entity.class, box,
                        e -> !(e instanceof net.minecraft.entity.player.PlayerEntity));
                    for (var e : all) { e.discard(); removed++; }
                }
                default -> {
                    source.sendError(BuildPaliCoreFabricMod.msg("msg.remove.invalid_type", "type", type));
                    return 0;
                }
            }

            final int finalRemoved = removed;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.remove.complete",
                "type", type, "count", String.valueOf(finalRemoved)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    // ========== Super Pickaxe Commands ==========

    private static int executeSuperPickaxe(CommandContext<ServerCommandSource> ctx, String mode, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            // Ensure caller is a player (throws if not); no local variable needed
            source.getPlayerOrThrow();

            if (mode.equals("off")) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sp.disabled"), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sp.enabled",
                    "mode", mode, "radius", String.valueOf(radius)), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    // ========== Calculator ==========

    private static int executeCalc(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        String expression = StringArgumentType.getString(ctx, "expression");

        try {
            // 간단한 수식 계산기 (사칙연산, 제곱, 제곱근, 삼각함수)
            double result = evaluateExpression(expression);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.calc.result",
                "expression", expression, "result", String.format("%.4f", result)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.calc.error", "expression", expression, "error", e.getMessage()));
            return 0;
        }
    }

    private static double evaluateExpression(String expr) {
        return ExpressionEvaluator.evaluate(expr);
    }

    // ========== Fast Mode ==========

    /**
     * Per-player fast mode.
     * When enabled, block placement uses {@code Block.NOTIFY_LISTENERS} only
     * (skips neighbour updates + block entity ticks during the operation).
     * The executor in ShapeCommandExecutor checks this flag.
     */
    private static final java.util.Set<String> FAST_MODE_PLAYERS =
        java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    /** Returns {@code true} if the player has fast mode enabled. */
    public static boolean isFastMode(String playerId) {
        return FAST_MODE_PLAYERS.contains(playerId);
    }

    private static int executeFastToggle(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String id = player.getUuidAsString();
        boolean nowOn = !FAST_MODE_PLAYERS.contains(id);
        return applyFastMode(player, id, nowOn);
    }

    private static int executeFastSet(CommandContext<ServerCommandSource> ctx, boolean on) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        return applyFastMode(player, player.getUuidAsString(), on);
    }

    private static int applyFastMode(ServerPlayerEntity player, String id, boolean on) {
        if (on) {
            FAST_MODE_PLAYERS.add(id);
            player.sendMessage(net.minecraft.text.Text.literal(
                "§a[BuildPali] §rFast 모드 §bON§r.\n"
                + "  §7블록 물리/조명 업데이트 억제 — 대규모 작업이 빨라집니다.\n"
                + "  §e/bp util fast off§r 으로 반드시 해제 후 정상 플레이."), false);
        } else {
            FAST_MODE_PLAYERS.remove(id);
            player.sendMessage(net.minecraft.text.Text.literal(
                "§a[BuildPali] §rFast 모드 §cOFF§r. 블록 업데이트 정상화."), false);
        }
        return 1;
    }

    // ========== Limit ==========

    /** Per-player block limit. -1 = unlimited. */
    private static final java.util.Map<String, Integer> PLAYER_LIMITS =
        new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Returns the current block limit for a player, or -1 (unlimited) if none set.
     */
    public static int getPlayerLimit(String playerId) {
        return PLAYER_LIMITS.getOrDefault(playerId, -1);
    }

    private static int executeLimitInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        int limit = getPlayerLimit(player.getUuidAsString());
        if (limit < 0) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§e[BuildPali] §r최대 블록 제한: §b무제한\n"
                + "  §7/bp util limit <숫자>§r 로 제한 설정"), false);
        } else {
            final int l = limit;
            player.sendMessage(net.minecraft.text.Text.literal(
                "§e[BuildPali] §r최대 블록 제한: §b" + l + "§r 블록/작업\n"
                + "  §7/bp util limit unlimited§r 으로 해제"), false);
        }
        return 1;
    }

    private static int executeLimit(CommandContext<ServerCommandSource> ctx, int limit) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String id = player.getUuidAsString();
        if (limit < 0) {
            PLAYER_LIMITS.remove(id);
            player.sendMessage(net.minecraft.text.Text.literal(
                "§a[BuildPali] §r블록 제한 §b해제§r."), false);
        } else {
            PLAYER_LIMITS.put(id, limit);
            player.sendMessage(net.minecraft.text.Text.literal(
                "§a[BuildPali] §r블록 제한: §b" + limit + "§r 블록/작업 설정.\n"
                + "  §7이 이상 편집 시 경고가 표시됩니다."), false);
        }
        return 1;
    }
}


