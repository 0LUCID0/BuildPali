package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.history;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransformAdapters;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.history.SnapshotManager;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import dev.buildpali.api.world.Block;

/**
 * Handles snapshot commands: snapshot saving, restoring, listing, and deletion.
 */
public final class HistorySnapshotHandler {
    private HistorySnapshotHandler() {}

    /**
     * /bp history snapshot [name]
     * Captures all blocks in the current selection and stores them under {@code name}.
     */
    public static int executeSnapshot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.no_selection"), false);
            return 0;
        }

        if (SnapshotManager.isFull()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.full"), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        Map<BlockPos3i, String> blocks = new LinkedHashMap<>();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        // Full states ("oak_stairs[facing=east,...]"), not ids: an id-only snapshot
        // restored every stair, log and door in its default orientation.
        Map<BlockState, String> stateCache = new HashMap<>();

        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    bp.set(x, y, z);
                    BlockState state = world.getBlockState(bp);
                    String s = stateCache.computeIfAbsent(state, FabricBlockStates::toStateString);
                    blocks.put(new BlockPos3i(x, y, z), s);
                }
            }
        }

        int count = SnapshotManager.save(playerId, name, dimension(world), blocks);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.saved", "name", name, "count", count), false);
        return 1;
    }

    /**
     * /bp history restore [name]
     * Restores all blocks from the snapshot back to the world.
     */
    public static int executeRestore(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();

        // no name: the one chosen with /bp history snap (use, select, before, after), else the newest
        String resolvedName = name != null ? name : SnapshotManager.restoreName(playerId);
        if (resolvedName == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.empty"), false);
            return 0;
        }

        SnapshotManager.SnapshotData snap = SnapshotManager.get(playerId, resolvedName);
        if (snap == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.not_found", "name", resolvedName), false);
            return 0;
        }

        ServerWorld world = player.getServerWorld();
        // the same coordinates of another dimension hold something else
        if (!snap.world.equals(dimension(world))) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.other_world", "name", resolvedName, "world", snap.world), false);
            return 0;
        }

        Map<BlockPos3i, String> saved;
        try {
            saved = snap.blocks();
        } catch (InputException unreadable) {
            player.sendMessage(BuildPaliCoreFabricMod.msg(unreadable.getKey(), unreadable.getArgs()), false);
            return 0;
        }

        BlockPos.Mutable bp = new BlockPos.Mutable();
        Map<String, Block> blockCache = new HashMap<>();
        Map<BlockPos3i, Block> writes = new LinkedHashMap<>();

        // WorldEdit's //restore puts back the selection from the snapshot: with a selection that
        // overlaps the snapshot only those blocks; with none (or one elsewhere, or in another dimension) all of it
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        boolean onlySelection = sel != null && sel.isCompleteIn(snap.world)
            && saved.keySet().stream().anyMatch(sel::containsPos);

        for (Entry<BlockPos3i, String> e : saved.entrySet()) {
            BlockPos3i p = e.getKey();
            if (onlySelection && !sel.containsPos(p)) continue;
            bp.set(p.getX(), p.getY(), p.getZ());
            if (!world.isInBuildLimit(bp)) continue;
            Block block = blockCache.computeIfAbsent(e.getValue(), HistorySnapshotHandler::toBlock);
            if (block != null) writes.put(p, block);
        }

        if (!SessionEditRunner.allows(player, writes.size())) return 0;
        // Through the session like every other edit: a restore used to write the world
        // directly, so it couldn't be undone — a mistaken restore was permanent.
        SessionEditRunner.apply(player, session -> writes.forEach(session::setBlock));

        final int r = writes.size();
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.restored",
            "name", resolvedName, "count", r, "time", snap.formattedTime()), false);
        return 1;
    }

    private static String dimension(ServerWorld world) {
        return world.getRegistryKey().getValue().toString();
    }

    /** "id" or "id[k=v,...]" (older snapshots hold bare ids) -> block, or null if unknown. */
    private static Block toBlock(String state) {
        ClipboardTransformAdapters.ParsedState parsed = ClipboardTransformAdapters.parseBlockState(state);
        String id = parsed.id.contains(":") ? parsed.id : "minecraft:" + parsed.id;
        Identifier ident = Identifier.tryParse(id);
        if (ident == null || !Registries.BLOCK.containsId(ident)) return null;
        return new FabricBlockImpl(id, parsed.properties);
    }

    /** /bp history snapshots, /bp history snap list — newest first, numbered for snap sel (WorldEdit's /snap list) */
    public static int executeSnapshotList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        List<SnapshotManager.SnapshotData> snaps = SnapshotManager.byTime(playerId);
        if (snaps.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.empty"), false);
            return 1;
        }
        java.time.ZoneId zone = SnapshotManager.zone(playerId);
        String chosen = SnapshotManager.restoreName(playerId);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.list_header", "count", snaps.size()), false);
        for (int i = 0; i < snaps.size(); i++) {
            SnapshotManager.SnapshotData sd = snaps.get(i);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.list_numbered", "index", String.valueOf(i + 1),
                "name", sd.name, "time", sd.formattedTime(zone), "count", String.valueOf(sd.size()),
                "world", sd.world.equals(dimension(player.getServerWorld())) ? "" : " §e(" + sd.world + ")",
                "mark", sd.name.equals(chosen) ? " ◀" : ""), false);
        }
        return 1;
    }

    /** /bp history snap use <name> — WorldEdit's /snap use */
    public static int executeSnapUse(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        if (!SnapshotManager.select(player.getUuidAsString(), name)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.not_found", "name", name), false);
            return 0;
        }
        return announceChoice(player, SnapshotManager.get(player.getUuidAsString(), name));
    }

    /** /bp history snap sel <index> — WorldEdit's /snap sel: 1 is the newest */
    public static int executeSnapSel(CommandContext<ServerCommandSource> ctx, int index) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        List<SnapshotManager.SnapshotData> snaps = SnapshotManager.byTime(player.getUuidAsString());
        if (index < 1 || index > snaps.size()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.bad_index", "index", String.valueOf(index)), false);
            return 0;
        }
        SnapshotManager.SnapshotData sd = snaps.get(index - 1);
        SnapshotManager.select(player.getUuidAsString(), sd.name);
        return announceChoice(player, sd);
    }

    /** /bp history snap before|after <time> — WorldEdit's /snap before and after */
    public static int executeSnapTime(CommandContext<ServerCommandSource> ctx, boolean before, String text) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        long t = SnapshotManager.parseTime(text, SnapshotManager.zone(playerId), System.currentTimeMillis());
        if (t < 0) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.bad_time", "text", text), false);
            return 0;
        }
        SnapshotManager.SnapshotData sd = before ? SnapshotManager.newestBefore(playerId, t) : SnapshotManager.oldestAfter(playerId, t);
        if (sd == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg(before ? "msg.history.snap.none_before" : "msg.history.snap.none_after",
                "time", text), false);
            return 0;
        }
        SnapshotManager.select(playerId, sd.name);
        return announceChoice(player, sd);
    }

    private static int announceChoice(ServerPlayerEntity player, SnapshotManager.SnapshotData sd) {
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.selected", "name", sd.name,
            "time", sd.formattedTime(SnapshotManager.zone(player.getUuidAsString()))), false);
        return 1;
    }

    /** /bp history timezone [zone] — WorldEdit's /tz: the zone snapshot times are read and shown in */
    public static int executeTimeZone(CommandContext<ServerCommandSource> ctx, String zone) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String playerId = player.getUuidAsString();
        if (zone != null) {
            try {
                SnapshotManager.setZone(playerId, java.time.ZoneId.of(zone.trim()));
            } catch (java.time.DateTimeException e) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.tz.bad", "zone", zone), false);
                return 0;
            }
        }
        java.time.ZoneId z = SnapshotManager.zone(playerId);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.tz", "zone", z.getId(),
            "now", java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(java.time.ZonedDateTime.now(z))), false);
        return 1;
    }

    /** /bp history delsnap <name> */
    public static int executeDeleteSnapshot(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        boolean removed = SnapshotManager.delete(player.getUuidAsString(), name);
        if (!removed) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.not_found", "name", name), false);
            return 0;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.snap.deleted", "name", name), false);
        return 1;
    }
}