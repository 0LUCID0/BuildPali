package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Util;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.text.Text;

/**
 * {@code /bp world pregenerate}: the chunks of a box (the selection, or a radius around the player) generated ahead of the
 * building, so an edit out there doesn't stop to generate them (which it does at a few hundred chunks a second, see
 * FabricWorldAccess's read-ahead). AT_ONCE chunks are asked for at a time, held at FULL by a ticket of ours while the
 * chunk workers make them and let go as soon as each is there, so the world isn't kept loaded behind us. The server
 * keeps ticking: nothing here runs on its thread but the asking and the counting.
 */
public final class UtilPregenHandler {

    private UtilPregenHandler() {}

    /** Chunks being generated at any time: enough to keep every chunk worker busy, few enough to let them unload. */
    private static final int AT_ONCE = 128;
    /** The most chunks one command may ask for (a 1024-block radius is 16,641). */
    private static final int MAX_CHUNKS = 262_144;
    private static final ChunkTicketType<ChunkPos> PREGEN_TICKET =
        ChunkTicketType.create("buildpali_pregen", Comparator.comparingLong(ChunkPos::toLong), 20 * 30);
    private static final Map<ServerWorld, Job> JOBS = new ConcurrentHashMap<>();

    /** One world's run: the chunk rectangle, where it has got to, and what is in flight. On the server thread. */
    private static final class Job {
        final ServerWorld world;
        final UUID asker;
        final int minCx, minCz, wide, total;
        final long startedNanos = System.nanoTime();
        int next;
        int done;
        int inFlight;
        boolean stopped;
        boolean asking;   // a chunk that is there already finishes inside ask(): it mustn't ask again from in there
        long lastBar;

        Job(ServerWorld world, UUID asker, int minCx, int minCz, int wide, int total) {
            this.world = world;
            this.asker = asker;
            this.minCx = minCx;
            this.minCz = minCz;
            this.wide = wide;
            this.total = total;
        }

        int percent() {
            return total == 0 ? 100 : (int) (100L * done / total);
        }
    }

    /** {@code /bp world pregenerate}: the selection's chunks. */
    public static int executeSelection(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (!CommandUtils.requireCompleteSelection(source, sel)) return 0;
        BlockPos3i p1 = sel.getPos1(), p2 = sel.getPos2();
        int minCx = Math.min(p1.getX(), p2.getX()) >> 4, maxCx = Math.max(p1.getX(), p2.getX()) >> 4;
        int minCz = Math.min(p1.getZ(), p2.getZ()) >> 4, maxCz = Math.max(p1.getZ(), p2.getZ()) >> 4;
        return start(source, player, minCx, minCz, maxCx - minCx + 1, maxCz - minCz + 1);
    }

    /** {@code /bp world pregenerate <radius>}: that many chunks out from the one the player stands in. */
    public static int executeRadius(CommandContext<ServerCommandSource> ctx, int radius) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        ChunkPos at = player.getChunkPos();
        return start(source, player, at.x - radius, at.z - radius, radius * 2 + 1, radius * 2 + 1);
    }

    /** {@code /bp world pregenerate status}. */
    public static int executeStatus(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        Job job = JOBS.get(source.getWorld());
        if (job == null) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.pregen.none"), false);
            return 0;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.pregen.status",
            "done", String.valueOf(job.done), "total", String.valueOf(job.total),
            "percent", String.valueOf(job.percent())), false);
        return 1;
    }

    /** {@code /bp world pregenerate stop}: no more are asked for; the ones in flight finish. */
    public static int executeStop(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        Job job = JOBS.get(source.getWorld());
        if (job == null) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.pregen.none"), false);
            return 0;
        }
        job.stopped = true;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.pregen.stopped",
            "done", String.valueOf(job.done), "total", String.valueOf(job.total)), false);
        return 1;
    }

    private static int start(ServerCommandSource source, ServerPlayerEntity player, int minCx, int minCz, int wide, int deep) {
        ServerWorld world = source.getWorld();
        Job running = JOBS.get(world);
        if (running != null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.util.pregen.busy",
                "done", String.valueOf(running.done), "total", String.valueOf(running.total)));
            return 0;
        }
        long total = (long) wide * deep;
        if (total > MAX_CHUNKS) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.util.pregen.too_big",
                "count", String.format("%,d", total), "max", String.format("%,d", MAX_CHUNKS)));
            return 0;
        }
        Job job = new Job(world, player.getUuid(), minCx, minCz, wide, (int) total);
        JOBS.put(world, job);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.util.pregen.started",
            "count", String.format("%,d", total)), false);
        ask(job);
        return 1;
    }

    /** Every server tick: what a job has finished, and the next chunks asked for. Registered from the mod's init. */
    public static void register() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Job job : JOBS.values()) ask(job);
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents.UNLOAD.register((server, world) -> {
            Job job = JOBS.remove(world);
            if (job != null) job.stopped = true;
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            for (Job job : JOBS.values()) job.stopped = true;
            JOBS.clear();
        });
    }

    /** Chunks asked for while fewer than AT_ONCE are in flight, and the job ended when there are none left. */
    private static void ask(Job job) {
        if (job.asking) return;
        job.asking = true;
        try {
            askInner(job);
        } finally {
            job.asking = false;
        }
        if (job.inFlight == 0 && (job.stopped || job.next >= job.total)) finish(job);
    }

    private static void askInner(Job job) {
        var world = job.world;
        var cm = world.getChunkManager();
        while (!job.stopped && job.inFlight < AT_ONCE && job.next < job.total) {
            int i = job.next++;
            ChunkPos pos = new ChunkPos(job.minCx + i % job.wide, job.minCz + i / job.wide);
            job.inFlight++;
            cm.addTicket(PREGEN_TICKET, pos, 0, pos);
            // asked from off the server thread: called on it, getChunkFutureSyncOnMainThread waits there for the chunk
            CompletableFuture
                .supplyAsync(() -> cm.getChunkFutureSyncOnMainThread(pos.x, pos.z, ChunkStatus.FULL, true), Util.getMainWorkerExecutor())
                .thenCompose(f -> f)
                .whenCompleteAsync((chunk, e) -> {
                    job.inFlight--;
                    job.done++;
                    cm.removeTicket(PREGEN_TICKET, pos, 0, pos);   // generated and saved: it may unload again
                    if (job.stopped || world.getServer() == null || !world.getServer().isRunning()) return;
                    ask(job);
                }, world.getServer());
        }
        bar(job);
    }

    /** The asker's action bar, at most five times a second. */
    private static void bar(Job job) {
        long now = System.currentTimeMillis();
        if (now - job.lastBar < 200) return;
        job.lastBar = now;
        var server = job.world.getServer();
        if (server == null) return;
        ServerPlayerEntity player = server.getPlayerManager().getPlayer(job.asker);
        if (player == null) return;
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.pregen.progress",
            "done", String.format("%,d", job.done), "total", String.format("%,d", job.total),
            "percent", String.valueOf(job.percent())), true);
    }

    private static void finish(Job job) {
        if (JOBS.remove(job.world, job)) {
            var server = job.world.getServer();
            ServerPlayerEntity player = server == null ? null : server.getPlayerManager().getPlayer(job.asker);
            if (player != null) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.pregen.done",
                    "count", String.format("%,d", job.done),
                    "seconds", String.format("%.1f", (System.nanoTime() - job.startedNanos) / 1e9)), false);
                player.sendMessage(Text.empty(), true);   // the action bar's last progress goes
            }
        }
    }
}
