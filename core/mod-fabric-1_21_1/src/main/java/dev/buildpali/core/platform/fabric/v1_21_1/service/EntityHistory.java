package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditIds;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Entity edits in the player's history: what each entity was before and after, so undo and redo put it back.
 *
 * <p>Entities aren't blocks, so an edit of them records its own {@link ChangeSet}; one command's entities are one step.</p>
 */
public final class EntityHistory {

    /** Undone and redone steps the server thread has still to carry out, in order. */
    private static final Queue<Runnable> RESTORES = new ConcurrentLinkedQueue<>();
    private static final ChunkTicketType<String> RESTORE_TICKET =
        ChunkTicketType.create("buildpali_entity_restore", String::compareTo);
    // Only the head of each player's queue holds tickets. Even a large undo loads at most two chunks at a time per player.
    private static final Map<ServerWorld, Map<String, RestoreQueue>> WAITING = new HashMap<>();

    private static final class RestoreQueue {
        final ArrayDeque<Restore> changes = new ArrayDeque<>();
        final CompletableFuture<Void> finished = new CompletableFuture<>();
    }

    private EntityHistory() {}

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(EntityHistory::resume);
        ServerWorldEvents.UNLOAD.register((server, world) -> {
            var players = WAITING.remove(world);
            if (players != null) players.forEach((player, queue) -> {
                queue.changes.getFirst().release(world, player);
                queue.finished.cancel(false);
            });
        });
    }

    /**
     * Carries out the undone steps still waiting for the server thread, which may be a few ticks behind the undo. Before
     * reading an entity to edit it (server thread): a step carried out later would write the entity's old data over the
     * edit. The undo doesn't wait itself: it holds the history's lock, which the server thread may be about to take.
     */
    public static void settle() {
        for (Runnable r; (r = RESTORES.poll()) != null; ) r.run();
        for (ServerWorld world : List.copyOf(WAITING.keySet())) resume(world);
    }

    /** On the server thread, wait for this player's earlier entity restores before admitting their next edit. */
    public static CompletableFuture<Void> whenSettled(String player) {
        settle();
        List<CompletableFuture<Void>> pending = new ArrayList<>();
        for (var players : WAITING.values()) {
            RestoreQueue queue = players.get(player);
            if (queue != null) pending.add(queue.finished);
        }
        return CompletableFuture.allOf(pending.toArray(CompletableFuture<?>[]::new));
    }

    private static void resume(ServerWorld world) {
        var players = WAITING.get(world);
        if (players == null) return;
        List<RestoreQueue> finished = new ArrayList<>();
        players.entrySet().removeIf(entry -> {
            var queue = entry.getValue();
            while (!queue.changes.isEmpty() && queue.changes.getFirst().tryApply(world, entry.getKey())) queue.changes.removeFirst();
            if (!queue.changes.isEmpty()) return false;
            finished.add(queue);
            return true;
        });
        if (players.isEmpty()) WAITING.remove(world);
        // Completing a future can immediately admit another edit. Finish iterating the maps first.
        finished.forEach(queue -> queue.finished.complete(null));
    }

    private static ChunkPos chunkOf(NbtCompound state) {
        if (state == null) return null;
        NbtList pos = state.getList("Pos", NbtElement.DOUBLE_TYPE);
        return pos.size() == 3 ? new ChunkPos(BlockPos.ofFloored(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2))) : null;
    }

    private static final class Restore {
        final UUID id;
        final NbtCompound from, to;
        final Set<ChunkPos> chunks = new HashSet<>(2);
        boolean ticketed;

        Restore(UUID id, NbtCompound from, NbtCompound to) {
            this.id = id;
            this.from = from;
            this.to = to;
            ChunkPos source = chunkOf(from);
            ChunkPos destination = chunkOf(to);
            if (source != null) chunks.add(source);
            if (destination != null) chunks.add(destination);
        }

        boolean tryApply(ServerWorld world, String player) {
            for (ChunkPos chunk : chunks) {
                // The long overload checks entity storage. Terrain can finish loading several ticks before its entities.
                if (!world.isChunkLoaded(chunk.toLong()) || !world.getChunkManager().isChunkLoaded(chunk.x, chunk.z)) {
                    if (!ticketed) {
                        for (ChunkPos pos : chunks) world.getChunkManager().addTicket(RESTORE_TICKET, pos, 1, player);
                        ticketed = true;
                    }
                    return false;
                }
            }
            try {
                become(world, id, from, to);
            } finally {
                release(world, player);
            }
            return true;
        }

        void release(ServerWorld world, String player) {
            if (ticketed) {
                for (ChunkPos pos : chunks) world.getChunkManager().removeTicket(RESTORE_TICKET, pos, 1, player);
                ticketed = false;
            }
        }
    }

    /** One entity's data (riders included) before and after an edit; null: it wasn't there. */
    public record Change(UUID id, NbtCompound before, NbtCompound after) {}

    /** The entity's data with its type and riders; null for one the game doesn't save (a lightning bolt, a dragon's part). */
    public static NbtCompound snapshot(Entity e) {
        NbtCompound nbt = new NbtCompound();
        return !(e instanceof EnderDragonPart) && e.saveSelfNbt(nbt) ? nbt : null;
    }

    public static void record(ServerPlayerEntity player, String description, List<Change> changes) {
        var history = CommandServices.getHistoryService();
        if (history == null || changes.isEmpty()) return;
        String id = player.getUuidAsString();
        history.record(id, new EntityChangeSet(player.getServerWorld(), List.copyOf(changes), id, description));
    }

    /** Removes {@code found} (players excepted) without drops, as one step to undo; how many went. */
    public static int remove(ServerPlayerEntity player, Collection<? extends Entity> found, String description) {
        take(player, found, description);
        return (int) found.stream().filter(e -> !(e instanceof PlayerEntity)).count();
    }

    /** {@link #remove}, with the data of what went (a rider that went too is in its mount's). */
    public static List<Change> take(ServerPlayerEntity player, Collection<? extends Entity> found, String description) {
        settle();
        Set<UUID> going = new HashSet<>();
        for (Entity e : found) {
            if (!(e instanceof PlayerEntity)) going.add(e.getUuid());
        }
        List<Change> changes = new ArrayList<>();
        for (Entity e : found) {
            // a rider whose mount goes too is in the mount's data
            if (e instanceof PlayerEntity || e.hasVehicle() && going.contains(e.getVehicle().getUuid())) continue;
            NbtCompound before = snapshot(e);
            if (before == null) continue;
            keepRiders(before, going);
            changes.add(new Change(e.getUuid(), before, null));
        }
        for (Entity e : found) {
            if (!(e instanceof PlayerEntity)) e.discard();
        }
        record(player, description, changes);
        return changes;
    }

    /** Leaves only the riders in {@code ids}: one that stays in the world must not come back a second time. */
    private static void keepRiders(NbtCompound nbt, Set<UUID> ids) {
        NbtList riders = nbt.getList("Passengers", NbtElement.COMPOUND_TYPE);
        for (int i = riders.size() - 1; i >= 0; i--) {
            NbtCompound rider = riders.getCompound(i);
            if (rider.containsUuid("UUID") && ids.contains(rider.getUuid("UUID"))) keepRiders(rider, ids);
            else riders.remove(i);
        }
        if (riders.isEmpty()) nbt.remove("Passengers");
    }

    private static void discard(ServerWorld world, NbtCompound state) {
        NbtList riders = state.getList("Passengers", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < riders.size(); i++) discard(world, riders.getCompound(i));
        Entity e = state.containsUuid("UUID") ? world.getEntity(state.getUuid("UUID")) : null;
        if (e != null && !(e instanceof PlayerEntity)) e.discard();
    }

    private static final class EntityChangeSet implements ChangeSet {
        private final String editId = EditIds.next();
        private final ServerWorld world;
        private final List<Change> changes;
        private final String sourceId;
        private final String description;
        private final long time = System.currentTimeMillis();

        EntityChangeSet(ServerWorld world, List<Change> changes, String sourceId, String description) {
            this.world = world;
            this.changes = changes;
            this.sourceId = sourceId;
            this.description = description;
        }

        @Override public String getId() { return editId; }
        @Override public int size() { return changes.size(); }
        @Override public void apply(WorldAccess ignored) { enqueue(false); }
        @Override public void revert(WorldAccess ignored) { enqueue(true); }
        @Override public long getTimestampMillis() { return time; }
        @Override public String getDescription() { return description; }
        @Override public String getSourceId() { return sourceId; }

        private void enqueue(boolean undo) {
            RESTORES.add(() -> {
                var queue = WAITING.computeIfAbsent(world, ignored -> new HashMap<>())
                    .computeIfAbsent(sourceId, ignored -> new RestoreQueue());
                for (Change c : changes) queue.changes.addLast(new Restore(c.id(), undo ? c.after() : c.before(), undo ? c.before() : c.after()));
            });
            if (world.getServer().isOnThread()) settle();
            else world.getServer().execute(EntityHistory::settle);
        }
    }

    private static void become(ServerWorld world, UUID id, NbtCompound from, NbtCompound to) {
        if (to == null) {
            if (from != null) discard(world, from);
            return;
        }
        Entity e = world.getEntity(id);
        if (e != null) {
            e.readNbt(to);
            return;
        }
        Entity back = EntityType.loadEntityWithPassengers(to, world, ent -> ent);
        if (back != null) world.spawnNewEntityAndPassengers(back);
    }
}
