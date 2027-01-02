package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import net.minecraft.text.Texts;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.Command;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandExecutionHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import dev.buildpali.core.logic.clipboard.transform.PasteStamp;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionPackets;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerNetworkHandler;
import dev.buildpali.core.logic.clipboard.ClipboardHistory;
import dev.buildpali.core.logic.clipboard.EntityFilter;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.StoredClipboards;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardPool;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.util.math.BlockPos;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Handles basic clipboard manipulation and delegations to ShapeCommands.
 */
public final class BasicClipboardActionHandler {
    private BasicClipboardActionHandler() {}

    /**
     * {@code command} once the player's edits issued before it are done: it reads or changes the clipboard they leave.
     * Its result, or 1 when it has to wait (it reports to the player itself when it runs).
     */
    public static int inTurn(CommandContext<ServerCommandSource> ctx, Command<ServerCommandSource> command) {
        IntSupplier work = () -> {
            try {
                return command.run(ctx);
            } catch (CommandSyntaxException e) {
                ctx.getSource().sendError(Texts.toText(e.getRawMessage()));
                return 0;
            }
        };
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return work.getAsInt();   // nobody's clipboard: a list of files from the console
        int result = ClipboardEngine.inTurn(player, work);
        return result == SessionEditRunner.QUEUED ? 1 : result;
    }

    public static int executeCopy(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return runCopy(ctx, false, options);
    }

    /** What {@code entities=} takes on a copy and a cut. */
    public static final String[] ENTITY_WORDS = {"off", "decor", "all", "true", "false"};

    /** Shared copy/cut entry point; reports the outcome to the player. */
    private static int runCopy(CommandContext<ServerCommandSource> ctx, boolean cut, CommandOptions options) {
        ServerCommandSource source = ctx.getSource();
        String which = OptionsArgument.choice(ctx, options, "entities", "off", ENTITY_WORDS);
        if (which == null) return 0;
        EntityFilter entities = EntityFilter.parse(which);
        String maskText = options.value("mask", null), fillText = options.value("fill", null);
        if (maskText != null && CommandExecutionHelper.prepareMask(source, maskText) == null) return 0;
        Pattern fill;
        try {
            fill = fillText == null ? null : PatternParser.parse(fillText, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.tool.bad_pattern", "pattern", fillText));
            return 0;
        }
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            IntConsumer report = count -> {
                if (count == ClipboardEngine.ERR_NO_MATCH) {
                    source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_match"));
                    return;
                }
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                    cut ? "msg.cut.success" : "msg.copy.success", "count", String.valueOf(count)), false);
                if (entities != EntityFilter.OFF) {
                    int found = ClipboardEngine.entitiesOf(BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString())).size();
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(cut ? "msg.cut.entities" : "msg.copy.entities", "count", String.valueOf(found)), false);
                }
                syncGhost(player);
            };
            int n = SessionEditRunner.reporting(report, () -> ClipboardEngine.copy(player, cut, entities,
                maskText == null ? null : MaskParser.parse(maskText), fill, options.flag("biomes")));
            if (n == ClipboardEngine.ERR_NO_SELECTION) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                return 0;
            }
            if (n == ClipboardEngine.ERR_TOO_LARGE) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
                return 0;
            }
            if (n == SessionEditRunner.QUEUED) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.edit.queued"), false);
                return 1;
            }
            if (n != 0) report.accept(n);   // 0: a limit refused it, and the player has been told
            return n > 0 ? 1 : 0;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /**
     * Sends the current clipboard to the client's paste preview (an empty map clears
     * it). Only copy used to, so after a rotate, flip, clear or history step the
     * preview kept showing the old clipboard. The editor's list of kept clipboards goes with it.
     */
    public static void syncGhost(ServerPlayerEntity player) {
        try {
            StoredClipboards.send(player);
            var cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
            if (cb != null && cb.getBlockCount() > 0) {
                ShapeBiomeGhostHelper
                    .sendClipboardGhostMapFromClipboard(player, cb);
            } else {
                VisualizerNetworkHandler
                    .sendGhostBlockMap(player, Map.of());
            }
        } catch (Exception ignored) { }
    }

    public static int executeCut(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        return runCopy(ctx, true, options);
    }

    /** What every command that pastes takes ({@link #paste}). */
    public static final Map<String, CommandOptions.Kind> STAMP_OPTIONS = OptionsArgument.declare(
        "ground", CommandOptions.Kind.BOOLEAN, "fillgap", CommandOptions.Kind.BOOLEAN,
        "randomrotate", CommandOptions.Kind.BOOLEAN, "randomflip", CommandOptions.Kind.BOOLEAN,
        "seed", CommandOptions.Kind.WHOLE);

    public static PasteStamp stamp(ServerCommandSource source, ServerPlayerEntity player, CommandOptions options) {
        try {
            long seed = options.has("seed") ? Long.parseLong(options.value("seed", ""))
                : SessionEditRunner.seedFor(player.getUuidAsString());
            return new PasteStamp(options.flag("ground"), options.flag("fillgap"),
                options.flag("randomrotate"), options.flag("randomflip"), seed);
        } catch (NumberFormatException invalid) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                "word", "seed=" + options.value("seed", ""), "allowed", "int64"));
            return null;
        }
    }

    public static final Map<String, CommandOptions.Kind> PASTE_OPTIONS;
    static {
        var all = new java.util.LinkedHashMap<>(STAMP_OPTIONS);
        all.putAll(OptionsArgument.declare(
        "held", CommandOptions.Kind.BOOLEAN,
        "at", CommandOptions.Kind.WHOLE,
        "skipair", CommandOptions.Kind.BOOLEAN,
        "origin", CommandOptions.Kind.BOOLEAN,
        "corner", CommandOptions.Kind.BOOLEAN,
        "moveselection", CommandOptions.Kind.BOOLEAN,
        "selectonly", CommandOptions.Kind.BOOLEAN,
        "biomes", CommandOptions.Kind.BOOLEAN,
        "mask", CommandOptions.Kind.VALUE));
        PASTE_OPTIONS = java.util.Collections.unmodifiableMap(all);
    }

    public static int executePaste(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        return paste(ctx, () -> {
            if (player == null) return null;
            String id = player.getUuidAsString();
            if (options.flag("held")) return BuildPaliCoreFabricMod.getPlayerClipboard(id);
            return ClipboardPool.forPaste(id, options.has("seed") ? Long.valueOf(options.value("seed", ""))
                : SessionEditRunner.pinnedSeed(id));
        }, options);
    }

    /**
     * Pastes what {@code which} gives: its copy point where the player stands, or its smallest corner with {@code corner}
     * (there) or {@code at} (at that place), or where it was copied from with {@code origin}. With {@code selectonly} no
     * block is written: the selection goes where the paste would.
     */
    public static int paste(CommandContext<ServerCommandSource> ctx, Supplier<Clipboard> which, CommandOptions options) {
        ServerCommandSource source = ctx.getSource();
        boolean ignoreAir = options.flag("skipair"), atOrigin = options.flag("origin"), selectPasted = options.flag("moveselection");
        boolean corner = options.flag("corner");
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        if (atOrigin && (at != null || corner)) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option.not_together", "word", (at != null ? "at" : "corner") + ", origin"));
            return 0;
        }
        String maskText = options.value("mask", null);
        if (maskText != null && CommandExecutionHelper.prepareMask(source, maskText) == null) return 0;
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String uuid = player.getUuidAsString();
            PasteStamp stamp = stamp(source, player, options);
            if (stamp == null) return 0;
            Supplier<Clipboard> oriented = () -> ClipboardEngine.orient(player, which.get(), stamp);
            BlockPos3i here = ClipboardEngine.standing(player);
            int[] result = {1};
            Function<Clipboard, BlockPos3i> where = cb -> at != null ? BlockPos3i.of(at[0], at[1], at[2])
                : atOrigin && cb.getOrigin() != null ? cb.getOrigin()
                : corner ? here : ClipboardEngine.relativeTo(here, cb);
            if (options.flag("selectonly")) {
                int n = ClipboardEngine.inTurn(player, () -> {
                    Clipboard cb = oriented.get();
                    if (cb == null || cb.getBlockCount() == 0) {
                        source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                        return 0;
                    }
                    Clipboard part = ClipboardEngine.part(player, cb, maskText == null ? null : MaskParser.parse(maskText), false);
                    var landing = ClipboardEngine.landing(player, part, where.apply(cb), stamp);
                    if (landing == null) {
                        source.sendError(BuildPaliCoreFabricMod.msg("msg.paste.no_ground"));
                        return 0;
                    }
                    selectPasted(uuid, cb, landing.corner());
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.paste.selected"), false);
                    return 1;
                });
                return n == SessionEditRunner.QUEUED ? 1 : n;
            }
            Clipboard[] whole = {null};   // what is selected afterwards: all of it, whatever the mask left out
            ClipboardEngine.pasteInTurn(player, () -> ClipboardEngine.part(player, whole[0] = oriented.get(),
                    maskText == null ? null : MaskParser.parse(maskText), options.flag("biomes")), where, ignoreAir, stamp, (cb, target, n) -> {
                    if (n < 0) {
                        boolean held = whole[0] != null && whole[0].getBlockCount() > 0;
                        if (n != ClipboardEngine.REFUSED) source.sendError(BuildPaliCoreFabricMod.msg(n == ClipboardEngine.ERR_TOO_LARGE
                            ? "msg.clipboard.too_large" : n == ClipboardEngine.ERR_NO_GROUND ? "msg.paste.no_ground" : held ? "msg.clipboard.no_match" : "msg.clipboard.empty"));
                        result[0] = 0;
                        return;
                    }
                    if (selectPasted) selectPasted(uuid, whole[0], target);
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                        "msg.paste.success", "count", String.valueOf(n)), false);
                });
            return result[0];
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /** The selection moved onto what {@code cb} covers when pasted at {@code target}. */
    private static void selectPasted(String uuid, Clipboard cb, BlockPos3i target) {
        ClipboardBounds bounds = cb.getBounds();
        BlockPos3i min = bounds.getMin();
        BlockPos3i max = bounds.getMax();
        if (min == null || max == null) return;
        BlockPos3i p1 = BlockPos3i.of(target.getX() + min.getX(), target.getY() + min.getY(), target.getZ() + min.getZ());
        BlockPos3i p2 = BlockPos3i.of(target.getX() + max.getX(), target.getY() + max.getY(), target.getZ() + max.getZ());
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(uuid);
        if (sel != null) {
            sel.setPos1(p1);
            sel.setPos2(p2);
        }
        VisualizerNetworkHandler.sendSelectionToPlayer(
            uuid,
            new BlockPos(p1.getX(), p1.getY(), p1.getZ()),
            new BlockPos(p2.getX(), p2.getY(), p2.getZ()),
            SelectionPackets.RegionType.CUBOID);
    }

    public static int executeRotate(CommandContext<ServerCommandSource> ctx, String axis) {
        int angle = IntegerArgumentType.getInteger(ctx, "angle");
        ServerCommandSource source = ctx.getSource();
        String normAxis = axis == null ? "y" : axis.trim().toLowerCase(Locale.ROOT);
        if (!"x".equals(normAxis) && !"y".equals(normAxis) && !"z".equals(normAxis)) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                "word", "axis=" + axis, "allowed", "x, y, z"));
            return 0;
        }
        try {
            int n = ClipboardEngine.rotate(source.getPlayerOrThrow(), angle, normAxis);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            syncGhost(source.getPlayerOrThrow());
            final int deg = angle;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.rotate.success", "angle", String.valueOf(deg)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeScale(CommandContext<ServerCommandSource> ctx) {
        double factor = DoubleArgumentType.getDouble(ctx, "factor");
        ServerCommandSource source = ctx.getSource();
        try {
            int n = ClipboardEngine.scale(source.getPlayerOrThrow(), factor);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clip.scale.fail",
                    "max", String.valueOf(ClipboardEngine.MAX_SCALED_BLOCKS)));
                return 0;
            }
            syncGhost(source.getPlayerOrThrow());
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clip.scale.done",
                "factor", String.format(Locale.ROOT, "%.2f", factor), "count", String.valueOf(n)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /** Mirrors the clipboard along {@code axis} ({@code x}, {@code y} or {@code z}; {@code me} is resolved by the argument). */
    public static int executeFlip(CommandContext<ServerCommandSource> ctx, String axis) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            int n = ClipboardEngine.flip(player, axis);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            syncGhost(player);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.flip.success", "axis", axis), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeClear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), null);
            syncGhost(player);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clipboard.cleared"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            int n = ClipboardEngine.size(player);
            if (n == 0) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clipboard.empty"), false);
                return 1;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.clipboard.info", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    // ---- clipboard history (these routed to a selection command that never existed)

    public static int executeHistoryList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String id = player.getUuidAsString();
            var slots = ClipboardHistory.list(id);
            if (slots.isEmpty()) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.cliphistory.empty"), false);
                return 1;
            }
            int cur = ClipboardHistory.cursor(id);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.cliphistory.header", "count", String.valueOf(slots.size())), false);
            for (int i = 0; i < slots.size(); i++) {
                final String slot = String.valueOf(i);
                final String blocks = String.valueOf(slots.get(i).getBlockCount());
                final String mark = i == cur ? "▸" : " ";
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                    "msg.cliphistory.entry", "mark", mark, "slot", slot, "count", blocks), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    public static int executeHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        return historyMove(ctx, id -> ClipboardHistory.undo(id));
    }

    public static int executeHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        return historyMove(ctx, id -> ClipboardHistory.redo(id));
    }

    public static int executeHistorySlot(CommandContext<ServerCommandSource> ctx) {
        int slot = IntegerArgumentType.getInteger(ctx, "index");
        return historyMove(ctx, id -> ClipboardHistory.select(id, slot));
    }

    public static int executeHistoryClear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ClipboardHistory.clear(source.getPlayerOrThrow().getUuidAsString());
            StoredClipboards.send(source.getPlayerOrThrow());
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.cliphistory.cleared"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    /** Moves the history cursor and makes the resulting clipboard current. */
    private static int historyMove(CommandContext<ServerCommandSource> ctx,
                                   Function<String, Clipboard> move) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            String id = player.getUuidAsString();
            var cb = move.apply(id);
            if (cb == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.cliphistory.none"));
                return 0;
            }
            BuildPaliCoreFabricMod.setPlayerClipboard(id, cb);
            syncGhost(player);
            final String slot = String.valueOf(
                ClipboardHistory.cursor(id));
            final String blocks = String.valueOf(cb.getBlockCount());
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.cliphistory.selected", "slot", slot, "count", blocks), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }

    // ---- clipboard apply (WorldEdit //hollow and //center semantics, on the clipboard)

    public static int executeApplyHollow(CommandContext<ServerCommandSource> ctx, int thickness) {
        return applyOp(ctx, p -> ClipboardEngine.applyHollow(p, thickness));
    }

    public static int executeApplyCenter(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        try {
            PatternParser.parsePerCell(pattern, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)));
            return 0;
        }
        return applyOp(ctx, p -> ClipboardEngine.applyCenter(p, pattern));
    }

    private static int applyOp(CommandContext<ServerCommandSource> ctx,
                               ToIntFunction<ServerPlayerEntity> op) {
        ServerCommandSource source = ctx.getSource();
        try {
            int n = op.applyAsInt(source.getPlayerOrThrow());
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            syncGhost(source.getPlayerOrThrow());
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.count.result", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
    }
}