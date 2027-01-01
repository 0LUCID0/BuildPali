package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import java.util.ArrayList;
import java.util.List;
import dev.buildpali.core.logic.type.Direction;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandExecutionHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.EntitiesAlong;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.RatioArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ExpressionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.*;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.UtilCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Execution handlers and coordinate helpers for {@link EditCommands}.
 *
 * <p>Parts:
 * <ul>
 *   <li>selection generators, fill, replace, walls, overlay, and flora/forest commands</li>
 *   <li>revolve, move, stack, clone, and entity-along edit execution</li>
 *   <li>biome, schematic, and expression option forwarding helpers</li>
 * </ul>
 */
final class EditCommandExecutors {

    private EditCommandExecutors() {}

    private static final Pattern BIOME_PATTERN =
        Pattern.compile("\\$([a-z0-9_.:/-]+)|#biome\\[([a-z0-9_.:/-]+)]", Pattern.CASE_INSENSITIVE);


    /** Runs a selection generator ({@code generate}, {@code ore}, {@code ores}, {@code caves}) with mask= and box=. */
    static int executeInSelection(CommandContext<ServerCommandSource> ctx, String engineLine, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, engineLine, options.value("mask", null), box);
    }

    static int executeGenerate(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return executeInSelection(ctx, "generate " + PatternArgumentType.getPattern(ctx, "pattern") + " "
            + ExpressionArgumentType.getExpression(ctx, "expression"), options);
    }

    static int executeOre(CommandContext<ServerCommandSource> ctx, int size, int count, CommandOptions options) {
        return executeInSelection(ctx, "ore " + PatternArgumentType.getPattern(ctx, "pattern") + " " + size + " " + count,
            options);
    }

    /** {@code edit caves}: density and an optional {@code seed=} (an integer) passed to the carver. */
    static int executeCaves(CommandContext<ServerCommandSource> ctx, double density, CommandOptions options) {
        String line = "caves " + RatioArgumentType.text(density);
        if (options.has("seed")) {
            String raw = options.value("seed", "");
            try {
                line += " " + Long.parseLong(raw);
            } catch (NumberFormatException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                    "word", "seed=" + raw, "allowed", "integer"));
                return 0;
            }
        }
        return executeInSelection(ctx, line, options);
    }

    static int executeNoise(CommandContext<ServerCommandSource> ctx, double scale, CommandOptions options) {
        String type = StringArgumentType.getString(ctx, "type").toLowerCase(Locale.ROOT);
        if (dev.buildpali.core.logic.edit.NoiseKind.of(type) == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                "word", type, "allowed", String.join(", ", dev.buildpali.core.logic.edit.NoiseKind.words())));
            return 0;
        }
        int[] coords = OptionsArgument.at(ctx, options);
        String rng = OptionsArgument.choice(ctx, options, "rng", "java", "java", "splitmix64");
        if (coords == OptionsArgument.INVALID_POS || rng == null) return 0;
        long seed;
        try {
            seed = options.has("seed") ? Long.parseLong(options.value("seed", ""))
                : java.util.concurrent.ThreadLocalRandom.current().nextLong();
        } catch (NumberFormatException invalid) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                "word", "seed=" + options.value("seed", ""), "allowed", "int64"));
            return 0;
        }
        String cmd = "noise " + type + " " + java.math.BigDecimal.valueOf(scale).toPlainString()
            + " seed=" + seed + " rng=" + rng;
        if (coords != null) cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        int result = BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
        if (result > 0) ctx.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("seed=" + seed + " rng=" + rng), false);
        return result;
    }

    static int executeSet(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.boxOrCell(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        String mask = options.value("mask", null);
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        if (mask == null && box == null) {
            Matcher biome = BIOME_PATTERN.matcher(pattern.trim());
            var player = ctx.getSource().getPlayer();
            boolean isArg = player != null && biome.matches() && biome.group(1) != null
                && ArgsService.getInstance().getArg(player.getUuidAsString(), biome.group(1)) != null;
            if (biome.matches() && !isArg) {
                String id = biome.group(1) != null ? biome.group(1) : biome.group(2);
                if (PlatformBlockInfo.get().biomeExists(PlatformBlockInfo.namespaced(id))) {
                    if (id.startsWith("minecraft:")) id = id.substring("minecraft:".length());
                    ctx.getSource().getServer().getCommandManager().executeWithPrefix(ctx.getSource(), "/bp edit biome set " + id);
                    return 1;
                }
            }
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "set " + pattern, mask, box);
    }

    static int executeReplace(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String from = PatternArgumentType.getPattern(ctx, "from");
        String to = PatternArgumentType.getPattern(ctx, "to");
        return executeWithOptions(ctx, "replace " + from + " " + to, options);
    }

    static int executeReplaceNonAir(CommandContext<ServerCommandSource> ctx) {
        String to = PatternArgumentType.getPattern(ctx, "from");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "replace !air " + to);
    }

    static int executeCommand(CommandContext<ServerCommandSource> ctx, String command) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, command);
    }

    static int executeWithOptions(CommandContext<ServerCommandSource> ctx, String command, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, command, options.value("mask", null), box);
    }

    static int executeWalls(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeWithOptions(ctx, "walls " + pattern, options);
    }

    static int executeFaces(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeWithOptions(ctx, "faces " + pattern, options);
    }

    static int executeCenter(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeWithOptions(ctx, "center " + pattern, options);
    }

    static int executeLine(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeWithOptions(ctx, "line " + pattern, options);
    }

    static int executeHollow(CommandContext<ServerCommandSource> ctx, int thickness, CommandOptions options) {
        return executeWithOptions(ctx, "hollow " + thickness, options);
    }

    static int executeSmooth(CommandContext<ServerCommandSource> ctx, int iterations, CommandOptions options) {
        return executeWithOptions(ctx, "smooth " + iterations, options);
    }

    static int executeNaturalize(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return executeWithOptions(ctx, "naturalize", options);
    }

    static int executeOverlay(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return executeWithOptions(ctx, "overlay " + pattern, options);
    }

    static int executeFlora(CommandContext<ServerCommandSource> ctx, double density, CommandOptions options) {
        return executeWithOptions(ctx, "flora " + RatioArgumentType.text(density), options);
    }

    static int executeForest(CommandContext<ServerCommandSource> ctx, String type, double density, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        return FeatureScatter.report(ctx.getSource(),
            FeatureScatter.forest(player, type, density * 100, box), type);
    }

    static int executeRevolve(CommandContext<ServerCommandSource> ctx, String rawCount) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        var sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.no_selection"));
            return 0;
        }
        boolean full = "full".equalsIgnoreCase(rawCount);
        int copies = 0;
        if (!full) {
            try {
                copies = Integer.parseInt(rawCount);
            } catch (NumberFormatException ignored) {
                copies = -1;
            }
            if (copies < dev.buildpali.core.logic.edit.RevolveMath.MIN_COPIES
                    || copies > dev.buildpali.core.logic.edit.RevolveMath.MAX_COPIES) {
                ctx.getSource().sendError(net.minecraft.text.Text.literal(
                    "Expected 'full' or an integer between " + dev.buildpali.core.logic.edit.RevolveMath.MIN_COPIES
                        + " and " + dev.buildpali.core.logic.edit.RevolveMath.MAX_COPIES));
                return 0;
            }
        }
        var world = player.getServerWorld();
        int px = player.getBlockX(), pz = player.getBlockZ();
        BlockPos3i min = sel.getMin(), max = sel.getMax();
        List<int[]> offsets = new ArrayList<>();
        List<dev.buildpali.api.world.Block> blocks = new ArrayList<>();
        var mut = new net.minecraft.util.math.BlockPos.Mutable();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    var state = world.getBlockState(mut.set(x, y, z));
                    if (state.isAir()) continue;
                    offsets.add(new int[]{x - px, y, z - pz});
                    blocks.add(new dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl(
                        net.minecraft.command.argument.BlockArgumentParser.stringifyBlockState(state)));
                }
            }
        }
        if (offsets.isEmpty()) return 0;
        final int finalCopies = copies;
        dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner.apply(player, session -> {
            int written = 0;
            if (full) {
                java.util.Map<Long, dev.buildpali.api.world.Block> profile = new java.util.HashMap<>();
                int maxR = 0;
                int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
                for (int i = 0; i < offsets.size(); i++) {
                    int[] o = offsets.get(i);
                    int r = dev.buildpali.core.logic.edit.RevolveMath.radialDistance(o[0], o[2]);
                    if (r > maxR) maxR = r;
                    if (o[1] < minY) minY = o[1];
                    if (o[1] > maxY) maxY = o[1];
                    long key = (((long) o[1]) << 32) | (r & 0xFFFFFFFFL);
                    profile.putIfAbsent(key, blocks.get(i));
                }
                for (int dx = -maxR; dx <= maxR; dx++) {
                    for (int dz = -maxR; dz <= maxR; dz++) {
                        int r = dev.buildpali.core.logic.edit.RevolveMath.radialDistance(dx, dz);
                        if (r > maxR) continue;
                        for (int y = minY; y <= maxY; y++) {
                            long key = (((long) y) << 32) | (r & 0xFFFFFFFFL);
                            var b = profile.get(key);
                            if (b != null) {
                                session.setBlock(BlockPos3i.of(px + dx, y, pz + dz), b);
                                written++;
                            }
                        }
                    }
                }
            } else {
                for (double angle : dev.buildpali.core.logic.edit.RevolveMath.copyAnglesRadians(finalCopies)) {
                    for (int i = 0; i < offsets.size(); i++) {
                        int[] o = offsets.get(i);
                        BlockPos3i rot = dev.buildpali.core.logic.edit.RevolveMath.rotateOffset(o[0], o[1], o[2], angle);
                        session.setBlock(BlockPos3i.of(px + rot.getX(), rot.getY(), pz + rot.getZ()), blocks.get(i));
                        written++;
                    }
                }
            }
            final int totalWritten = written;
            ctx.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Revolved: " + totalWritten + " blocks"), false);
        });
        return 1;
    }

    static int executeGreen(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return executeWithOptions(ctx, "green", options);
    }

    static int executeSnow(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return executeWithOptions(ctx, "snow", options);
    }

    static int executeThaw(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return executeWithOptions(ctx, "thaw", options);
    }

    static int executeMove(CommandContext<ServerCommandSource> ctx, int count, String direction, CommandOptions options) {
        String cmd = "move " + count + " " + direction;
        if (options.flag("moveselection")) cmd += " -s";
        if (options.flag("skipair")) cmd += " -a";
        return executeAlong(ctx, cmd, options, direction, true, (d, x, y, z) -> List.of(d.times(count)));
    }

    static int executeStack(CommandContext<ServerCommandSource> ctx, int count, String direction, CommandOptions options) {
        String cmd = "stack " + count + " " + direction;
        if (options.flag("moveselection")) cmd += " -s";
        return executeAlong(ctx, cmd, options, direction, false, (d, x, y, z) -> {
            int[] step = d.times(1);
            List<int[]> each = new ArrayList<>();
            for (int i = 1; i <= count; i++) each.add(new int[]{step[0] * x * i, step[1] * y * i, step[2] * z * i});
            return each;
        });
    }

    static int executeClone(CommandContext<ServerCommandSource> ctx, int count, String direction, CommandOptions options) {
        String cmd = "clone " + count + " " + direction;
        if (options.flag("moveselection")) cmd += " -s";
        return executeAlong(ctx, cmd, options, direction, false, (d, x, y, z) -> List.of(d.times(count)));
    }

    /** Where each copy of a selection of this size goes. */
    private interface Copies {
        List<int[]> at(Direction way, int sizeX, int sizeY, int sizeZ);
    }

    /** {@link #executeWithOptions}, the selection's entities going with its blocks when {@code entities} is given. */
    private static int executeAlong(CommandContext<ServerCommandSource> ctx, String cmd, CommandOptions options, String direction,
                                    boolean move, Copies copies) {
        Direction way = Direction.block(direction);
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        String entOpt = options.value("entities", null);
        dev.buildpali.core.logic.clipboard.EntityFilter filter = entOpt != null
            ? dev.buildpali.core.logic.clipboard.EntityFilter.parse(entOpt)
            : options.flag("entities") ? dev.buildpali.core.logic.clipboard.EntityFilter.ALL : dev.buildpali.core.logic.clipboard.EntityFilter.OFF;
        if (filter == dev.buildpali.core.logic.clipboard.EntityFilter.OFF || way == null || player == null) return executeWithOptions(ctx, cmd, options);
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        return CommandExecutionHelper.executeShapeCommand(ctx, cmd, options.value("mask", null), box, blocks ->
            EntitiesAlong.run(player, box, move, cmd, (x, y, z) -> copies.at(way, x, y, z), blocks, filter));
    }

    static int executeExtrude(CommandContext<ServerCommandSource> ctx, int amount, String direction, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        ServerCommandSource source = ctx.getSource();
        try {
            var player = source.getPlayerOrThrow();
            return reportInPlace(source, () -> ClipboardEngine.extrude(player, direction, amount, box));
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /** {@code /bp edit replace pairs}: the words read two at a time as mask and pattern. */
    static int executeReplacePairs(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        String[] words = StringArgumentType.getString(ctx, "pairs").trim().split("\\s+");
        if (words.length < 2 || words.length % 2 != 0) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.palette_replace.usage"));
            return 0;
        }
        java.util.List<String[]> pairs = new java.util.ArrayList<>();
        for (int i = 0; i < words.length; i += 2) pairs.add(new String[]{words[i], words[i + 1]});
        dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionWarps.paletteReplace(
            ctx.getSource().getPlayerOrThrow(), pairs);
        return 1;
    }

    static int executeDistort(CommandContext<ServerCommandSource> ctx, int amount) throws CommandSyntaxException {
        dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionWarps.distort(
            ctx.getSource().getPlayerOrThrow(), amount, IntegerArgumentType.getInteger(ctx, "size"));
        return 1;
    }

    static int executeShatter(CommandContext<ServerCommandSource> ctx, int crack) throws CommandSyntaxException {
        dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionWarps.shatter(
            ctx.getSource().getPlayerOrThrow(), IntegerArgumentType.getInteger(ctx, "pieces"), crack);
        return 1;
    }

    static int executeAutoshade(CommandContext<ServerCommandSource> ctx, String light) throws CommandSyntaxException {
        AutoShade.apply(ctx.getSource().getPlayerOrThrow(), PatternArgumentType.getPattern(ctx, "palette"), light);
        return 1;
    }

    static int executeInPlaceRotate(CommandContext<ServerCommandSource> ctx, double angle, String axis, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        ServerCommandSource source = ctx.getSource();
        String normAxis = axis == null ? "y" : axis.trim().toLowerCase(Locale.ROOT);
        if (!"x".equals(normAxis) && !"y".equals(normAxis) && !"z".equals(normAxis)) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                "word", "axis=" + axis, "allowed", "x, y, z"));
            return 0;
        }
        try {
            var player = source.getPlayerOrThrow();
            if (options.flag("displays")) {
                if (box != null) {
                    source.sendError(BuildPaliCoreFabricMod.msg("msg.option.not_together", "word", "box, displays"));
                    return 0;
                }
                DisplayEdits.rotateSelectionAsDisplays(player, angle, normAxis);
                return 1;
            }
            return reportInPlace(source, () -> ClipboardEngine.rotateSelectionInPlace(player, angle, normAxis, box));
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    static int executeInPlaceFlip(CommandContext<ServerCommandSource> ctx, String axis, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        ServerCommandSource source = ctx.getSource();
        try {
            var player = source.getPlayerOrThrow();
            return reportInPlace(source, () -> ClipboardEngine.flipSelectionInPlace(player, axis, box));
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /** Runs an in-place edit and reports its count: now, or once its job has run when earlier edits were ahead. */
    private static int reportInPlace(ServerCommandSource source, java.util.function.IntSupplier edit) {
        java.util.function.IntConsumer report = count -> {
            if (count < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result", "count", String.valueOf(count)), false);
            }
        };
        int count = SessionEditRunner.reporting(report, edit);
        if (count == SessionEditRunner.QUEUED) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.edit.queued"), false);
            return 1;
        }
        report.accept(count);
        return count < 0 ? 0 : 1;
    }

    static int executeSnowSmooth(CommandContext<ServerCommandSource> ctx, int iterations, int maxStack, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        ServerCommandSource source = ctx.getSource();
        var player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        int r = SnowSmoothing.run(player, iterations, maxStack, box);
        if (r == SnowSmoothing.ERR_NO_SELECTION) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
            return 0;
        }
        if (r == SnowSmoothing.ERR_TOO_LARGE) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
            return 0;
        }
        return 1;
    }

    static int executeUpdate(CommandContext<ServerCommandSource> ctx, boolean physics, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        ServerCommandSource source = ctx.getSource();
        var player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        int r = BlockUpdates.update(player, physics, box);
        if (r == BlockUpdates.ERR_NO_SELECTION) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
            return 0;
        }
        if (r == BlockUpdates.ERR_TOO_LARGE) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
            return 0;
        }
        return 1;
    }

    static int executeRegen(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        ServerCommandSource source = ctx.getSource();
        try {
            var player = source.getPlayerOrThrow();
            int n = RegenEngine.regenerate(player, box);
            if (n == RegenEngine.ERR_NO_SELECTION) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                return 0;
            }
            if (n == RegenEngine.ERR_TOO_LARGE) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
                return 0;
            }
            if (n == RegenEngine.REFUSED) return 0;
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.count.result", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    static int executeLight(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        return UtilCommandExecutor.executeFixLighting(ctx, box);
    }

    static final java.util.Map<String, CommandOptions.Kind> LIGHT_PLACE = OptionsArgument.declare(
        "side", CommandOptions.Kind.VALUE, "target", CommandOptions.Kind.WHOLE, "mount", CommandOptions.Kind.VALUE,
        "cells", CommandOptions.Kind.VALUE, "preview", CommandOptions.Kind.BOOLEAN, "box", CommandOptions.Kind.WHOLE);
    static final java.util.Map<String, CommandOptions.Kind> LIGHT_DARK = OptionsArgument.declare(
        "side", CommandOptions.Kind.VALUE, "target", CommandOptions.Kind.WHOLE, "cells", CommandOptions.Kind.VALUE,
        "box", CommandOptions.Kind.WHOLE);
    static final java.util.Map<String, String[]> LIGHT_VALUES = java.util.Map.of(
        "side", new String[]{"both", "inside", "outside"}, "mount", new String[]{"on", "flush"},
        "cells", new String[]{"spawn", "air"}, "target", new String[]{"1", "8", "15"});

    /** {@code /bp edit light place <block> [opts]}: the fewest sources of {@code block} that meet the target. */
    static int executeLightPlace(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        ServerCommandSource source = ctx.getSource();
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        LightOptions lo = lightOptions(ctx, options, true);
        if (lo == null) return 0;
        String text = PatternArgumentType.getPattern(ctx, "pattern").trim();
        net.minecraft.block.BlockState state;
        try {
            state = net.minecraft.command.argument.BlockArgumentParser
                .block(net.minecraft.registry.Registries.BLOCK.getReadOnlyWrapper(), text, false).blockState();
        } catch (CommandSyntaxException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.light.place.bad_block", "block", text));
            return 0;
        }
        var mount = "flush".equals(options.value("mount", "on"))
            ? dev.buildpali.core.logic.edit.light.LightGrid.Mount.FLUSH : dev.buildpali.core.logic.edit.light.LightGrid.Mount.ON;
        int r = LightPlacement.place(player,
            new LightPlacement.Options(state, lo.side, mount, lo.target, lo.spawnOnly, options.flag("preview")), box);
        return lightError(source, r, text, mount) ? 0 : 1;
    }

    /** {@code /bp edit light dark [opts]}: counts and marks the cells below the target by the game's light now. */
    static int executeLightDark(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        ServerCommandSource source = ctx.getSource();
        BlockPos3i[] box = OptionsArgument.box(ctx, options);
        if (box == OptionsArgument.INVALID_BOX) return 0;
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        LightOptions lo = lightOptions(ctx, options, false);
        if (lo == null) return 0;
        int r = LightPlacement.dark(player, lo.side, lo.spawnOnly, lo.target, box);
        if (lightError(source, r, "", null)) return 0;
        return Math.max(1, r);
    }

    private record LightOptions(dev.buildpali.core.logic.edit.light.LightGrid.Side side, int target, boolean spawnOnly) {}

    private static LightOptions lightOptions(CommandContext<ServerCommandSource> ctx, CommandOptions options, boolean place) {
        String side = OptionsArgument.choice(ctx, options, "side", "both", "both", "inside", "outside");
        String cells = OptionsArgument.choice(ctx, options, "cells", "spawn", "spawn", "air");
        if (side == null || cells == null) return null;
        if (place && OptionsArgument.choice(ctx, options, "mount", "on", "on", "flush") == null) return null;
        String t = options.value("target", "1");
        int target;
        try {
            target = Integer.parseInt(t);
        } catch (NumberFormatException e) {
            target = -1;
        }
        if (target < 1 || target > 15) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", "target=" + t, "allowed", "1..15"));
            return null;
        }
        var s = switch (side) {
            case "inside" -> dev.buildpali.core.logic.edit.light.LightGrid.Side.INSIDE;
            case "outside" -> dev.buildpali.core.logic.edit.light.LightGrid.Side.OUTSIDE;
            default -> dev.buildpali.core.logic.edit.light.LightGrid.Side.BOTH;
        };
        return new LightOptions(s, target, "spawn".equals(cells));
    }

    /** Tells the player what a negative {@link LightPlacement} code means; true when it was one. */
    private static boolean lightError(ServerCommandSource source, int r, String block,
                                      dev.buildpali.core.logic.edit.light.LightGrid.Mount mount) {
        switch (r) {
            case LightPlacement.ERR_NO_SELECTION -> source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
            case LightPlacement.ERR_TOO_LARGE -> source.sendError(BuildPaliCoreFabricMod.msg("msg.light.place.too_large",
                "max", LightPlacement.MAX_VOLUME));
            case LightPlacement.ERR_NOT_A_LIGHT -> source.sendError(BuildPaliCoreFabricMod.msg("msg.light.place.not_light",
                "block", block));
            case LightPlacement.ERR_CANT_MOUNT -> source.sendError(BuildPaliCoreFabricMod.msg(
                mount == dev.buildpali.core.logic.edit.light.LightGrid.Mount.FLUSH
                    ? "msg.light.place.cant_flush" : "msg.light.place.cant_on", "block", block));
            default -> { return false; }
        }
        return true;
    }

    static int executeSwap(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String block1 = PatternArgumentType.getPattern(ctx, "first");
        String block2 = PatternArgumentType.getPattern(ctx, "second");
        return executeWithOptions(ctx, "swap " + block1 + " " + block2, options);
    }

    static int executeRemapSingle(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String mapping = PatternArgumentType.getPattern(ctx, "from").trim();
        if (!mapping.contains(">")) {
            return HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "remap");
        }
        String[] parts = mapping.split(">", 2);
        String fromMaterial = parts[0].trim();
        String toMaterial = parts[1].trim();
        if (fromMaterial.isEmpty() || toMaterial.isEmpty()) {
            return HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "remap");
        }
        return executeWithOptions(ctx, "remap " + fromMaterial + " " + toMaterial, options);
    }

    static int executeRemapPair(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String fromMaterial = PatternArgumentType.getPattern(ctx, "from").trim();
        String toMaterial = StringArgumentType.getString(ctx, "to").trim();
        if (fromMaterial.isEmpty() || toMaterial.isEmpty()) {
            return HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "remap");
        }
        return executeWithOptions(ctx, "remap " + fromMaterial + " " + toMaterial, options);
    }

    static int executeDeform(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String expr = ExpressionArgumentType.getExpression(ctx, "expression");
        StringBuilder cmd = new StringBuilder("deform ");
        if (options.flag("raw")) cmd.append("raw=true ");
        if (options.flag("origin")) cmd.append("origin=true ");
        cmd.append("-- ").append(expr);
        return executeWithOptions(ctx, cmd.toString(), options);
    }
}
