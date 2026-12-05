package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.api.world.BlockPos3i;

import net.minecraft.command.argument.BlockPosArgumentType;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.logic.history.SnapshotManager;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.BasicClipboardActionHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.BrushHistoryHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.HistoryBranchHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.HistorySnapshotHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.SelectionHistoryHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history.UnifiedHistoryHandler;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.core.logic.history.ChangeSetImpl;
import dev.buildpali.core.logic.history.CompoundChangeSet;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.HistoryBrowse;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.HistoryRollback;
import net.minecraft.command.CommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.HistoryCompoundSession;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.util.math.BlockPos;

/**
 * History commands - unified history management for all operations.
 * Structure: /bp history <subcommand> ...
 *
 * Subcommands:
 * - undo, redo: Block edit history
 * - clear: Clear all history
 * - sel: Selection history (undo/redo/clear)
 * - clip: Clipboard history (list/undo/redo/slot/clear)
 * - brush: Brush binding history (undo/redo/clear)
 * - info: Show all history status
 */
public final class HistoryCommands {
    private HistoryCommands() {}

    /** "stone 40, dirt 12, ..." — the eight most, most first. */
    private static String top(Map<String, Integer> counts) {
        if (counts.isEmpty()) return "-";
        return counts.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(8)
            .map(e -> e.getKey() + " " + String.format(Locale.ROOT, "%,d", e.getValue())).collect(Collectors.joining(", "));
    }

    /**
     * /bp history rollback | rerun: the named player (online, or known to the server) by UUID, over
     * {@code area}: null everywhere; else a radius around you or a block, or the selection.
     */
    private static int restore(CommandContext<ServerCommandSource> ctx, boolean rerun, int minutes,
                               Function<ServerPlayerEntity, Predicate<BlockPos3i>> area) {
        ServerPlayerEntity caller = ctx.getSource().getPlayer();
        if (caller == null) return 0;
        String name = StringArgumentType.getString(ctx, "player");
        var server = ctx.getSource().getServer();
        var online = server.getPlayerManager().getPlayer(name);
        UUID id = online != null ? online.getUuid()
            : server.getUserCache() == null ? null
            : server.getUserCache().findByName(name).map(GameProfile::getId).orElse(null);
        if (id == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.history.rollback.unknown", "player", name));
            return 0;
        }
        // your own edits are yours to roll back; someone else's takes more than using history
        if (!id.equals(caller.getUuid())
                && !BuildPaliCoreFabricMod.hasPermission(ctx.getSource(), "buildpali.history.rollback.others", 3)) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.no_permission"));
            return 0;
        }
        Predicate<BlockPos3i> where = area == null ? p -> true : area.apply(caller);
        if (where == null) return 0;   // no selection: the caller was told
        return HistoryRollback.apply(caller, id.toString(), name, minutes, where, rerun) > 0 ? 1 : 0;
    }

    /** rollback / rerun <player> [minutes] [radius [x y z] | inselection=true]. */
    private static LiteralArgumentBuilder<ServerCommandSource> areaRestore(String name, boolean rerun) {
        return CommandManager.literal(name)
            .then(CommandManager.argument("player", StringArgumentType.word())
                .suggests((ctx, b) -> CommandSource.suggestMatching(
                    ctx.getSource().getServer().getPlayerManager().getPlayerNames(), b))
                .executes(ctx -> restore(ctx, rerun, 60, null))
                .then(CommandManager.argument("minutes", IntegerArgumentType.integer(1, 60 * 24 * 7))
                    .executes(ctx -> restore(ctx, rerun, IntegerArgumentType.getInteger(ctx, "minutes"), null))
                    // within radius of you (0: the block you stand in); registered before the options slot so a
                    // number parses as the radius
                    .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 1000))
                        .executes(ctx -> {
                            int r = IntegerArgumentType.getInteger(ctx, "radius");
                            return restore(ctx, rerun, IntegerArgumentType.getInteger(ctx, "minutes"), player -> {
                                BlockPos3i at = BlockPos3i.of(player.getBlockX(), player.getBlockY(), player.getBlockZ());
                                return p -> HistoryRollback.near(p, at, r);
                            });
                        })
                        // ... or of a block (the editor's aimed block; radius 0: that block alone)
                        .then(CommandManager.argument("pos", BlockPosArgumentType.blockPos())
                            .executes(ctx -> {
                                int r = IntegerArgumentType.getInteger(ctx, "radius");
                                var b = BlockPosArgumentType.getBlockPos(ctx, "pos");
                                BlockPos3i at = BlockPos3i.of(b.getX(), b.getY(), b.getZ());
                                return restore(ctx, rerun, IntegerArgumentType.getInteger(ctx, "minutes"),
                                    player -> p -> HistoryRollback.near(p, at, r));
                            })))
                    // inselection=true: the selection's blocks
                    .then(OptionsArgument.slot(OptionsArgument.declare("inselection", CommandOptions.Kind.BOOLEAN),
                        (ctx, o) -> restore(ctx, rerun, IntegerArgumentType.getInteger(ctx, "minutes"),
                            o.flag("inselection") ? HistoryCommands::inSelection : null)))));
    }

    /** The caller's selection as an area, or null (and they're told) when there is none. */
    private static Predicate<BlockPos3i> inSelection(ServerPlayerEntity player) {
        var sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
            return null;
        }
        var region = sel.getActiveRegion();
        BlockPos3i mn = sel.getMin(), mx = sel.getMax();
        return p -> p.getX() >= mn.getX() && p.getX() <= mx.getX() && p.getY() >= mn.getY() && p.getY() <= mx.getY()
            && p.getZ() >= mn.getZ() && p.getZ() <= mx.getZ() && (region == null || region.contains(p));
    }

    /** /bp history list: yours, or (with the permission) a named player's. */
    private static int listHistory(CommandContext<ServerCommandSource> ctx, String name, int page) {
        ServerPlayerEntity caller = ctx.getSource().getPlayer();
        if (caller == null) return 0;
        if (name == null) {
            return HistoryBrowse.list(caller, caller.getUuidAsString(),
                caller.getGameProfile().getName(), true, page) > 0 ? 1 : 0;
        }
        var server = ctx.getSource().getServer();
        var online = server.getPlayerManager().getPlayer(name);
        UUID id = online != null ? online.getUuid()
            : server.getUserCache() == null ? null
            : server.getUserCache().findByName(name).map(GameProfile::getId).orElse(null);
        if (id == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.history.rollback.unknown", "player", name));
            return 0;
        }
        boolean own = id.equals(caller.getUuid());
        if (!own && !BuildPaliCoreFabricMod.hasPermission(ctx.getSource(), "buildpali.history.list.others", 3)) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.no_permission"));
            return 0;
        }
        return HistoryBrowse.list(caller, id.toString(), name, own, page) > 0 ? 1 : 0;
    }

    /** /bp history find: everyone's edits with the permission, your own without. */
    private static int findHistory(CommandContext<ServerCommandSource> ctx, int radius, int minutes) {
        return findHistory(ctx, radius, minutes, null);
    }

    /** ... around {@code at} (null: around you). */
    private static int findHistory(CommandContext<ServerCommandSource> ctx, int radius, int minutes, BlockPos at) {
        ServerPlayerEntity caller = ctx.getSource().getPlayer();
        if (caller == null) return 0;
        boolean everyone = BuildPaliCoreFabricMod.hasPermission(ctx.getSource(), "buildpali.history.find.others", 3);
        BlockPos3i center = at == null ? null : BlockPos3i.of(at.getX(), at.getY(), at.getZ());
        return HistoryBrowse.showFind(caller, radius, minutes, everyone, center) > 0 ? 1 : 0;
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> history = CommandManager.literal("history")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.history", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "history"));   // the status: /bp history info

        // ========== UNIFIED UNDO/REDO (smart detection) ==========

        // /bp history undo [type] [times]
        history.then(CommandManager.literal("undo")
            .executes(ctx -> UnifiedHistoryHandler.executeUnified(ctx, "auto", 1))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    builder.suggest("auto").suggest("block").suggest("sel").suggest("all");
                    return builder.buildFuture();
                })
                .executes(ctx -> UnifiedHistoryHandler.executeUnified(ctx, StringArgumentType.getString(ctx, "type"), 1))
                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> UnifiedHistoryHandler.executeUnified(ctx, StringArgumentType.getString(ctx, "type"),
                        IntegerArgumentType.getInteger(ctx, "times"))))));

        // /bp history redo [type] [times]
        history.then(CommandManager.literal("redo")
            .executes(ctx -> UnifiedHistoryHandler.executeRedoUnified(ctx, "auto", 1))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    builder.suggest("auto").suggest("block").suggest("sel").suggest("all");
                    return builder.buildFuture();
                })
                .executes(ctx -> UnifiedHistoryHandler.executeRedoUnified(ctx, StringArgumentType.getString(ctx, "type"), 1))
                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> UnifiedHistoryHandler.executeRedoUnified(ctx, StringArgumentType.getString(ctx, "type"),
                        IntegerArgumentType.getInteger(ctx, "times"))))));

        // ========== LEGACY BLOCK EDIT HISTORY (for compatibility) ==========

        // /bp history block undo [times]
        history.then(CommandManager.literal("block")
            .then(CommandManager.literal("undo")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "undo 1"))
                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx,
                        "undo " + IntegerArgumentType.getInteger(ctx, "times")))))
            // /bp history block redo [times]
            .then(CommandManager.literal("redo")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "redo 1"))
                .then(CommandManager.argument("times", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx,
                        "redo " + IntegerArgumentType.getInteger(ctx, "times")))))
            // /bp history block clear
            .then(CommandManager.literal("clear")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearhistory"))));

        // /bp history clear - clear all history
        history.then(CommandManager.literal("clear")
            .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearhistory")));

        // /bp history info - show all history status
        history.then(CommandManager.literal("info")
            .executes(UnifiedHistoryHandler::executeHistoryInfo));

        // ========== SELECTION HISTORY ==========

        history.then(CommandManager.literal("sel")
            .executes(SelectionHistoryHandler::executeSelHistoryInfo)
            .then(CommandManager.literal("undo")
                .executes(SelectionHistoryHandler::executeSelHistoryUndo))
            .then(CommandManager.literal("redo")
                .executes(SelectionHistoryHandler::executeSelHistoryRedo))
            .then(CommandManager.literal("clear")
                .executes(SelectionHistoryHandler::executeSelHistoryClear)));

        // ========== CLIPBOARD HISTORY ==========

        // the same history as /bp clip history (these routed to an engine command that never existed)
        history.then(CommandManager.literal("clip")
            .executes(BasicClipboardActionHandler::executeHistoryList)
            .then(CommandManager.literal("list")
                .executes(BasicClipboardActionHandler::executeHistoryList))
            .then(CommandManager.literal("undo")
                .executes(BasicClipboardActionHandler::executeHistoryUndo))
            .then(CommandManager.literal("redo")
                .executes(BasicClipboardActionHandler::executeHistoryRedo))
            .then(CommandManager.literal("slot")
                .then(CommandManager.argument("index", IntegerArgumentType.integer(0, 9))
                    .executes(BasicClipboardActionHandler::executeHistorySlot)))
            .then(CommandManager.literal("clear")
                .executes(BasicClipboardActionHandler::executeHistoryClear)));

        // ========== BRUSH HISTORY ==========

        history.then(CommandManager.literal("brush")
            .executes(BrushHistoryHandler::executeBrushHistoryInfo)
            .then(CommandManager.literal("undo")
                .executes(BrushHistoryHandler::executeBrushHistoryUndo))
            .then(CommandManager.literal("redo")
                .executes(BrushHistoryHandler::executeBrushHistoryRedo))
            .then(CommandManager.literal("clear")
                .executes(BrushHistoryHandler::executeBrushHistoryClear)));

        // ========== CLEAR ALL ==========

        history.then(CommandManager.literal("clearall")
            .executes(UnifiedHistoryHandler::executeClearAll));

        // ========== BRANCH (undo tree) ==========

        history.then(CommandManager.literal("branches")
            .executes(HistoryBranchHandler::executeListBranches));

        history.then(CommandManager.literal("branch")
            .executes(HistoryBranchHandler::executeListBranches));

        history.then(CommandManager.literal("switch")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "history", "switch"))
            .then(CommandManager.argument("index", IntegerArgumentType.integer(0, 99))
                .executes(ctx -> HistoryBranchHandler.executeSwitchBranch(ctx,
                        IntegerArgumentType.getInteger(ctx, "index")))));

        // ========== SNAPSHOT ==========

        history.then(CommandManager.literal("snapshot")
            .executes(ctx -> HistorySnapshotHandler.executeSnapshot(ctx, "default"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> HistorySnapshotHandler.executeSnapshot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        history.then(CommandManager.literal("restore")
            .executes(ctx -> HistorySnapshotHandler.executeRestore(ctx, null))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                    if (p != null) {
                        SnapshotManager.list(p.getUuidAsString())
                            .forEach(builder::suggest);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> HistorySnapshotHandler.executeRestore(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        history.then(CommandManager.literal("snapshots")
            .executes(HistorySnapshotHandler::executeSnapshotList));

        // /bp history distr — FastAsyncWorldEdit's //history distr: what your last edit placed and removed, by block
        history.then(CommandManager.literal("distr")
            .executes(ctx -> {
                ServerPlayerEntity p = ctx.getSource().getPlayer();
                if (p == null) return 0;
                var list = CommandServices.getHistoryService().undoList(p.getUuidAsString(), 1);
                if (list.isEmpty()) {
                    p.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.distr.none"), false);
                    return 0;
                }
                Map<String, Integer> placed = new TreeMap<>(), removed = new TreeMap<>();
                ArrayDeque<ChangeSet> todo = new ArrayDeque<>(list);
                while (!todo.isEmpty()) {
                    var cs = todo.poll();
                    if (cs instanceof CompoundChangeSet compound) todo.addAll(compound.getChildren());
                    if (!(cs instanceof ChangeSetImpl impl)) continue;
                    for (var change : impl.getBlockChangesInternal().values()) {
                        String after = change.getAfter() == null ? "minecraft:air" : change.getAfter().getId();
                        String before = change.getBefore() == null ? "minecraft:air" : change.getBefore().getId();
                        if (after.equals(before)) continue;
                        if (!after.endsWith("air")) placed.merge(after.replace("minecraft:", ""), 1, Integer::sum);
                        if (!before.endsWith("air")) removed.merge(before.replace("minecraft:", ""), 1, Integer::sum);
                    }
                }
                p.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.distr", "desc", String.valueOf(list.get(0).getDescription()),
                    "placed", top(placed), "removed", top(removed)), false);
                return 1;
            }));

        // /bp history rollback <player> [minutes] [radius] — FastAsyncWorldEdit's //history rollback: that player's
        //     edits from the last minutes (60), near you with a radius, put back as they were; yours to undo.
        //     Another player's edits need buildpali.history.rollback.others (level 3)
        // /bp history rollback job [tag] — Selectively rolls back a compound job without undoing newer human edits
        var rollbackNode = areaRestore("rollback", false);
        rollbackNode.then(CommandManager.literal("job")
            .executes(ctx -> {
                ServerPlayerEntity player = ctx.getSource().getPlayer();
                if (player == null) return 0;
                return HistoryRollback.rollbackJob(player, null) > 0 ? 1 : 0;
            })
            .then(CommandManager.argument("tag", StringArgumentType.greedyString())
                .executes(ctx -> {
                    ServerPlayerEntity player = ctx.getSource().getPlayer();
                    if (player == null) return 0;
                    String tag = StringArgumentType.getString(ctx, "tag");
                    return HistoryRollback.rollbackJob(player, tag) > 0 ? 1 : 0;
                })));
        history.then(rollbackNode);

        // /bp history compound start <name> | end
        history.then(CommandManager.literal("compound")
            .then(CommandManager.literal("start")
                .then(CommandManager.argument("name", StringArgumentType.greedyString())
                    .executes(ctx -> {
                        ServerPlayerEntity player = ctx.getSource().getPlayer();
                        if (player == null) return 0;
                        String name = StringArgumentType.getString(ctx, "name");
                        HistoryCompoundSession.begin(player, name);
                        return Command.SINGLE_SUCCESS;
                    })))
            .then(CommandManager.literal("end")
                .executes(ctx -> {
                    ServerPlayerEntity player = ctx.getSource().getPlayer();
                    if (player == null) return 0;
                    HistoryCompoundSession.end(player);
                    return Command.SINGLE_SUCCESS;
                })));

        // /bp history rerun <player> [minutes] [radius [x y z] | sel] — FastAsyncWorldEdit's //history rerun: the
        //     same area as that player's edits left it (what a rollback took back, put again); yours to undo
        history.then(areaRestore("rerun", true));

        // /bp history list [page] | list <player> [page] — FastAsyncWorldEdit's //history list: the entries, newest
        //     first. Another player's need buildpali.history.list.others (level 3), like rolling them back
        history.then(CommandManager.literal("list")
            .executes(ctx -> listHistory(ctx, null, 1))
            .then(CommandManager.argument("page", IntegerArgumentType.integer(1))
                .executes(ctx -> listHistory(ctx, null, IntegerArgumentType.getInteger(ctx, "page"))))
            .then(CommandManager.argument("player", StringArgumentType.word())
                .suggests((ctx, b) -> CommandSource.suggestMatching(
                    ctx.getSource().getServer().getPlayerManager().getPlayerNames(), b))
                .executes(ctx -> listHistory(ctx, StringArgumentType.getString(ctx, "player"), 1))
                .then(CommandManager.argument("page", IntegerArgumentType.integer(1))
                    .executes(ctx -> listHistory(ctx, StringArgumentType.getString(ctx, "player"),
                        IntegerArgumentType.getInteger(ctx, "page"))))));

        // /bp history find [radius] [minutes] — FastAsyncWorldEdit's //history find: whose edits of the last minutes
        //     (60) changed blocks within radius (5) of you, each with its rollback. Without
        //     buildpali.history.find.others (level 3) it looks through your own edits only
        history.then(CommandManager.literal("find")
            .executes(ctx -> findHistory(ctx, 5, 60))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 1000))
                .executes(ctx -> findHistory(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 60))
                .then(CommandManager.argument("minutes", IntegerArgumentType.integer(1, 60 * 24 * 7))
                    .executes(ctx -> findHistory(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                        IntegerArgumentType.getInteger(ctx, "minutes")))
                    // around a block instead of you (the editor's aimed block)
                    .then(CommandManager.argument("pos", BlockPosArgumentType.blockPos())
                        .executes(ctx -> findHistory(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "minutes"), BlockPosArgumentType.getBlockPos(ctx, "pos")))))));

        // /bp history snap list|use|sel|before|after — WorldEdit's /snap: which snapshot a restore uses
        history.then(CommandManager.literal("snap")
            .executes(HistorySnapshotHandler::executeSnapshotList)
            .then(CommandManager.literal("list").executes(HistorySnapshotHandler::executeSnapshotList))
            .then(CommandManager.literal("use")
                .then(CommandManager.argument("name", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayer();
                        if (p != null) SnapshotManager.list(p.getUuidAsString()).forEach(builder::suggest);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> HistorySnapshotHandler.executeSnapUse(ctx, StringArgumentType.getString(ctx, "name")))))
            .then(CommandManager.literal("sel")
                .then(CommandManager.argument("index", IntegerArgumentType.integer(1))
                    .executes(ctx -> HistorySnapshotHandler.executeSnapSel(ctx,
                        IntegerArgumentType.getInteger(ctx, "index")))))
            .then(CommandManager.literal("before")
                .then(CommandManager.argument("time", StringArgumentType.greedyString())
                    .executes(ctx -> HistorySnapshotHandler.executeSnapTime(ctx, true, StringArgumentType.getString(ctx, "time")))))
            .then(CommandManager.literal("after")
                .then(CommandManager.argument("time", StringArgumentType.greedyString())
                    .executes(ctx -> HistorySnapshotHandler.executeSnapTime(ctx, false, StringArgumentType.getString(ctx, "time"))))));

        // /bp history tz [zone] — WorldEdit's /tz
        history.then(CommandManager.literal("tz")
            .executes(ctx -> HistorySnapshotHandler.executeTimeZone(ctx, null))
            .then(CommandManager.argument("zone", StringArgumentType.greedyString())
                .executes(ctx -> HistorySnapshotHandler.executeTimeZone(ctx, StringArgumentType.getString(ctx, "zone")))));

        history.then(CommandManager.literal("delsnap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "history", "delsnap"))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                    if (p != null) {
                        SnapshotManager.list(p.getUuidAsString())
                            .forEach(builder::suggest);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> HistorySnapshotHandler.executeDeleteSnapshot(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        parent.then(history);
    }
}