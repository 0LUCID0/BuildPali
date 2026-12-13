package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.api.world.BlockPos3i;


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

/**
 * History commands - unified history management for all operations.
 * Structure: /bp history <subcommand> ...
 *
 * <p>Parts: area restore helpers ({@code areaRestore}), list/find helpers, unified undo/redo,
 * sel/clip/brush history, branches, rollback/rerun, compound sessions, and snapshot management.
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

    /** rollback / rerun <player> [minutes] [radius [at=x,y,z] | inselection=true]. */
    private static LiteralArgumentBuilder<ServerCommandSource> areaRestore(String name, boolean rerun) {
        return CommandManager.literal(name)
            .then(CommandManager.argument("player", StringArgumentType.word())
                .suggests((ctx, b) -> CommandSource.suggestMatching(
                    ctx.getSource().getServer().getPlayerManager().getPlayerNames(), b))
                .executes(ctx -> restore(ctx, rerun, 60, null))
                .then(CommandManager.argument("minutes", IntegerArgumentType.integer(1, 60 * 24 * 7))
                    .executes(ctx -> restore(ctx, rerun, IntegerArgumentType.getInteger(ctx, "minutes"), null))
                    // within radius of you (0: the block you stand in), or around at=x,y,z;
                    // registered before the options slot so a number parses as the radius
                    .then(OptionsArgument.attach(CommandManager.argument("radius", IntegerArgumentType.integer(0, 1000)),
                        OptionsArgument.AT, (ctx, o) -> {
                            int r = IntegerArgumentType.getInteger(ctx, "radius");
                            int[] pos = OptionsArgument.at(ctx, o);
                            if (pos == OptionsArgument.INVALID_POS) return 0;
                            return restore(ctx, rerun, IntegerArgumentType.getInteger(ctx, "minutes"), player -> {
                                BlockPos3i at = pos != null
                                    ? BlockPos3i.of(pos[0], pos[1], pos[2])
                                    : BlockPos3i.of(player.getBlockX(), player.getBlockY(), player.getBlockZ());
                                return p -> HistoryRollback.near(p, at, r);
                            });
                        }))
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
        return findHistory(ctx, radius, minutes, (int[]) null);
    }

    /** ... around {@code pos} (null: around you). */
    private static int findHistory(CommandContext<ServerCommandSource> ctx, int radius, int minutes, int[] pos) {
        ServerPlayerEntity caller = ctx.getSource().getPlayer();
        if (caller == null) return 0;
        if (pos == OptionsArgument.INVALID_POS) return 0;
        boolean everyone = BuildPaliCoreFabricMod.hasPermission(ctx.getSource(), "buildpali.history.find.others", 3);
        BlockPos3i center = pos == null ? null : BlockPos3i.of(pos[0], pos[1], pos[2]);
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
                .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> UnifiedHistoryHandler.executeUnified(ctx, StringArgumentType.getString(ctx, "type"),
                        IntegerArgumentType.getInteger(ctx, "count"))))));

        // /bp history redo [type] [times]
        history.then(CommandManager.literal("redo")
            .executes(ctx -> UnifiedHistoryHandler.executeRedoUnified(ctx, "auto", 1))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    builder.suggest("auto").suggest("block").suggest("sel").suggest("all");
                    return builder.buildFuture();
                })
                .executes(ctx -> UnifiedHistoryHandler.executeRedoUnified(ctx, StringArgumentType.getString(ctx, "type"), 1))
                .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> UnifiedHistoryHandler.executeRedoUnified(ctx, StringArgumentType.getString(ctx, "type"),
                        IntegerArgumentType.getInteger(ctx, "count"))))));

        // ========== LEGACY BLOCK EDIT HISTORY (for compatibility) ==========

        // /bp history block undo [times]
        history.then(CommandManager.literal("block")
            .then(CommandManager.literal("undo")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "undo 1"))
                .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx,
                        "undo " + IntegerArgumentType.getInteger(ctx, "count")))))
            // /bp history block redo [times]
            .then(CommandManager.literal("redo")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "redo 1"))
                .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                    .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx,
                        "redo " + IntegerArgumentType.getInteger(ctx, "count")))))
            // /bp history block clear
            .then(CommandManager.literal("clear")
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearhistory"))));

        // /bp history clear - clear all history
        // /bp history clear [all]: your edit history; all: every kind (edits, selections, clipboards, brushes)
        history.then(CommandManager.literal("clear")
            .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearhistory"))
            .then(CommandManager.literal("all")
                .executes(UnifiedHistoryHandler::executeClearAll)));

        // /bp history info - show all history status
        history.then(CommandManager.literal("info")
            .executes(UnifiedHistoryHandler::executeHistoryInfo));

        // ========== SELECTION HISTORY ==========

        history.then(CommandManager.literal("selection")
            .executes(SelectionHistoryHandler::executeSelHistoryInfo)
            .then(CommandManager.literal("undo")
                .executes(SelectionHistoryHandler::executeSelHistoryUndo))
            .then(CommandManager.literal("redo")
                .executes(SelectionHistoryHandler::executeSelHistoryRedo))
            .then(CommandManager.literal("clear")
                .executes(SelectionHistoryHandler::executeSelHistoryClear)));

        // ========== CLIPBOARD HISTORY ==========

        // the same history as /bp clipboard history (these routed to an engine command that never existed)
        history.then(CommandManager.literal("clip")
            .executes(BasicClipboardActionHandler::executeHistoryList)
            .then(CommandManager.literal("list")
                .executes(BasicClipboardActionHandler::executeHistoryList))
            .then(CommandManager.literal("undo")
                .executes(BasicClipboardActionHandler::executeHistoryUndo))
            .then(CommandManager.literal("redo")
                .executes(BasicClipboardActionHandler::executeHistoryRedo))
            .then(CommandManager.literal("use")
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

        // ========== BRANCH (undo tree) ==========

        // /bp history branch list | use <index>
        history.then(CommandManager.literal("branch")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "history", "branch"))
            .then(CommandManager.literal("list")
                .executes(HistoryBranchHandler::executeListBranches))
            .then(CommandManager.literal("use")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "history", "branch use"))
                .then(CommandManager.argument("index", IntegerArgumentType.integer(0, 99))
                    .executes(ctx -> HistoryBranchHandler.executeSwitchBranch(ctx,
                            IntegerArgumentType.getInteger(ctx, "index"))))));

        // /bp history distribution — FastAsyncWorldEdit's //history distribution: what your last edit placed and removed, by block
        history.then(CommandManager.literal("distribution")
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

        // /bp history find [minutes] [radius] [at=x,y,z] — FastAsyncWorldEdit's //history find: whose edits of the last minutes
        //     (60) changed blocks within radius (5) of you (or at=x,y,z), each with its rollback. Without
        //     buildpali.history.find.others (level 3) it looks through your own edits only
        history.then(CommandManager.literal("find")
            .executes(ctx -> findHistory(ctx, 5, 60))
            .then(CommandManager.argument("minutes", IntegerArgumentType.integer(1, 60 * 24 * 7))
                .executes(ctx -> findHistory(ctx, 5, IntegerArgumentType.getInteger(ctx, "minutes")))
                .then(OptionsArgument.attach(CommandManager.argument("radius", IntegerArgumentType.integer(0, 1000)),
                    OptionsArgument.AT, (ctx, o) -> findHistory(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"),
                        IntegerArgumentType.getInteger(ctx, "minutes"), OptionsArgument.at(ctx, o))))
                .then(OptionsArgument.slot(OptionsArgument.AT, (ctx, o) -> findHistory(ctx,
                    5, IntegerArgumentType.getInteger(ctx, "minutes"), OptionsArgument.at(ctx, o)))))
            .then(OptionsArgument.slot(OptionsArgument.AT, (ctx, o) -> findHistory(ctx, 5, 60, OptionsArgument.at(ctx, o)))));

        // /bp history snapshot save|restore|list|delete|use|select|before|after
        com.mojang.brigadier.suggestion.SuggestionProvider<ServerCommandSource> snapshotSuggest = (ctx, builder) -> {
            ServerPlayerEntity p = ctx.getSource().getPlayer();
            if (p != null) SnapshotManager.list(p.getUuidAsString()).forEach(builder::suggest);
            return builder.buildFuture();
        };
        history.then(CommandManager.literal("snapshot")
            .executes(HistorySnapshotHandler::executeSnapshotList)
            .then(CommandManager.literal("save")
                .executes(ctx -> HistorySnapshotHandler.executeSnapshot(ctx, "default"))
                .then(CommandManager.argument("name", StringArgumentType.word())
                    .executes(ctx -> HistorySnapshotHandler.executeSnapshot(ctx,
                        StringArgumentType.getString(ctx, "name")))))
            .then(CommandManager.literal("restore")
                .executes(ctx -> HistorySnapshotHandler.executeRestore(ctx, null))
                .then(CommandManager.argument("name", StringArgumentType.word())
                    .suggests(snapshotSuggest)
                    .executes(ctx -> HistorySnapshotHandler.executeRestore(ctx,
                        StringArgumentType.getString(ctx, "name")))))
            .then(CommandManager.literal("list")
                .executes(HistorySnapshotHandler::executeSnapshotList))
            .then(CommandManager.literal("delete")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "history", "snapshot delete"))
                .then(CommandManager.argument("name", StringArgumentType.word())
                    .suggests(snapshotSuggest)
                    .executes(ctx -> HistorySnapshotHandler.executeDeleteSnapshot(ctx,
                        StringArgumentType.getString(ctx, "name")))))
            // use <name|number>: a number is the snapshot's place in the list
            .then(CommandManager.literal("use")
                .then(CommandManager.argument("nameOrIndex", StringArgumentType.word())
                    .suggests(snapshotSuggest)
                    .executes(ctx -> {
                        String v = StringArgumentType.getString(ctx, "nameOrIndex");
                        return v.matches("[1-9][0-9]{0,8}")
                            ? HistorySnapshotHandler.executeSnapSel(ctx, Integer.parseInt(v))
                            : HistorySnapshotHandler.executeSnapUse(ctx, v);
                    })))
            .then(CommandManager.literal("before")
                .then(CommandManager.argument("time", StringArgumentType.greedyString())
                    .executes(ctx -> HistorySnapshotHandler.executeSnapTime(ctx, true, StringArgumentType.getString(ctx, "time")))))
            .then(CommandManager.literal("after")
                .then(CommandManager.argument("time", StringArgumentType.greedyString())
                    .executes(ctx -> HistorySnapshotHandler.executeSnapTime(ctx, false, StringArgumentType.getString(ctx, "time"))))));

        // /bp history timezone [zone] — WorldEdit's /tz
        history.then(CommandManager.literal("timezone")
            .executes(ctx -> HistorySnapshotHandler.executeTimeZone(ctx, null))
            .then(CommandManager.argument("zone", StringArgumentType.greedyString())
                .executes(ctx -> HistorySnapshotHandler.executeTimeZone(ctx, StringArgumentType.getString(ctx, "zone")))));

        parent.then(history);
    }
}