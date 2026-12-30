package dev.buildpali.core.platform.fabric.v1_21_1.service;

import net.minecraft.nbt.NbtIo;
import java.io.IOException;
import java.io.DataOutputStream;
import java.io.DataInputStream;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.KeptSteps;
import dev.buildpali.core.logic.history.PlatformChangeSet;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditIds;
import dev.buildpali.api.io.SafeFiles;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.util.WorldSavePath;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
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

    /** An entity file that cannot be read never counts as loaded: go on without that entity after this long. */
    private static final int LOAD_TICKS = 600;

    private static final class RestoreQueue {
        final ArrayDeque<Restore> changes = new ArrayDeque<>();
        final CompletableFuture<Void> finished = new CompletableFuture<>();
    }

    /** Its steps' name in the history files. */
    public static final String KIND = "entity";

    private EntityHistory() {}

    /** A step read back from its file. */
    public static PlatformChangeSet read(String id, String description, String sourceId, long time, DataInputStream in) throws IOException {
        ServerWorld world = KeptSteps.world(in.readUTF());
        List<Change> changes = new ArrayList<>();
        for (int i = in.readInt(); i > 0; i--) {
            UUID entity = new UUID(in.readLong(), in.readLong());
            changes.add(new Change(entity, in.readBoolean() ? NbtIo.readCompound(in) : null, in.readBoolean() ? NbtIo.readCompound(in) : null));
        }
        return new EntityChangeSet(id, time, world, changes, sourceId, description);
    }

    private static void write(DataOutputStream out, NbtCompound data) throws IOException {
        out.writeBoolean(data != null);
        if (data != null) NbtIo.write(data, out);
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(EntityHistory::resume);
        ServerWorldEvents.LOAD.register((server, world) -> loadWaiting(world));
        ServerWorldEvents.UNLOAD.register((server, world) -> {
            var players = WAITING.remove(world);
            if (players != null) {
                saveWaiting(world, players);
                players.forEach((player, queue) -> {
                    if (!queue.changes.isEmpty()) queue.changes.getFirst().release(world, player);
                    queue.finished.cancel(false);
                });
            }
        });
    }

    private static Path waitingFile(ServerWorld world) {
        String dim = world.getRegistryKey().getValue().toString().replace(':', '_').replace('/', '_');
        return world.getServer().getSavePath(WorldSavePath.ROOT).resolve("buildpali")
            .resolve("pending-entity-restores-" + dim + ".bin");
    }

    private static void saveWaiting(ServerWorld world, Map<String, RestoreQueue> players) {
        if (players.isEmpty()) return;
        List<Map.Entry<String, Restore>> entries = new ArrayList<>();
        players.forEach((player, queue) -> {
            for (Restore r : queue.changes) entries.add(Map.entry(player, r));
        });
        if (entries.isEmpty()) return;
        try {
            SafeFiles.write(waitingFile(world), out -> {
                DataOutputStream dos = new DataOutputStream(out);
                dos.writeInt(entries.size());
                for (var e : entries) {
                    dos.writeUTF(e.getKey());
                    Restore r = e.getValue();
                    dos.writeLong(r.id.getMostSignificantBits());
                    dos.writeLong(r.id.getLeastSignificantBits());
                    write(dos, r.from);
                    write(dos, r.to);
                }
            });
        } catch (IOException ex) {
            BuildPaliCoreFabricMod.LOGGER.error("Failed to save pending entity restores for {}", world.getRegistryKey().getValue(), ex);
        }
    }

    private static void loadWaiting(ServerWorld world) {
        Path file = waitingFile(world);
        if (!Files.isRegularFile(file)) return;
        try {
            byte[] bytes = Files.readAllBytes(file);
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
                int count = in.readInt();
                var players = WAITING.computeIfAbsent(world, k -> new HashMap<>());
                for (int i = 0; i < count; i++) {
                    String player = in.readUTF();
                    UUID id = new UUID(in.readLong(), in.readLong());
                    NbtCompound from = in.readBoolean() ? NbtIo.readCompound(in) : null;
                    NbtCompound to = in.readBoolean() ? NbtIo.readCompound(in) : null;
                    players.computeIfAbsent(player, k -> new RestoreQueue()).changes.addLast(new Restore(id, from, to));
                }
            }
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            BuildPaliCoreFabricMod.LOGGER.error("Failed to load pending entity restores from {}", file, ex);
        }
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
        long deadline;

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
                        deadline = world.getServer().getTicks() + LOAD_TICKS;
                    }
                    if (world.getServer().getTicks() < deadline) return false;
                    BuildPaliCoreFabricMod.LOGGER.warn("Entity {} was not restored: the entities of chunk {} did not load", id, chunk);
                    release(world, player);
                    return true;
                }
            }
            try {
                become(world, id, from, to);
            } catch (RuntimeException ex) {
                // one bad entity must not hold up the player's queue, nor stop the server from the tick this runs in
                BuildPaliCoreFabricMod.LOGGER.error("Entity {} was not restored", id, ex);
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

    /** An entity as it stands: its own data without its riders, with them, and what it rides (null: nothing). */
    public record State(NbtCompound own, NbtCompound whole, UUID vehicle) {}

    /** {@code e} as it stands; null for one the game doesn't save. */
    public static State state(Entity e) {
        NbtCompound whole = snapshot(e);
        if (whole == null) return null;
        NbtCompound own = whole;
        if (whole.contains("Passengers")) {
            own = whole.copy();
            own.remove("Passengers");
        }
        return new State(own, whole, e.getVehicle() == null ? null : e.getVehicle().getUuid());
    }

    /** The edits that lead from {@code before} to {@code after}. A rider that came or went with its mount is in the mount's data. */
    public static List<Change> between(Map<UUID, State> before, Map<UUID, State> after) {
        List<Change> changes = new ArrayList<>();
        Set<UUID> gone = new HashSet<>(before.keySet());
        gone.removeAll(after.keySet());
        Set<UUID> come = new HashSet<>(after.keySet());
        come.removeAll(before.keySet());
        before.forEach((id, was) -> {
            State now = after.get(id);
            if (now == null) {
                if (!gone.contains(was.vehicle())) changes.add(new Change(id, with(was, gone), null));
            } else if (!was.own().equals(now.own())) {
                changes.add(new Change(id, was.own(), now.own()));
            }
        });
        after.forEach((id, now) -> {
            if (come.contains(id) && !come.contains(now.vehicle())) changes.add(new Change(id, null, with(now, come)));
        });
        return changes;
    }

    private static NbtCompound with(State state, Set<UUID> riders) {
        NbtCompound nbt = state.whole().copy();
        keepRiders(nbt, riders);
        return nbt;
    }

    /** {@code changes} as one step of {@code player}'s history, not recorded yet. */
    public static ChangeSet changeSet(ServerPlayerEntity player, ServerWorld world, String description, List<Change> changes) {
        return new EntityChangeSet(world, List.copyOf(changes), player.getUuidAsString(), description);
    }

    public static void record(ServerPlayerEntity player, String description, List<Change> changes) {
        var history = CommandServices.getHistoryService();
        if (history == null || changes.isEmpty()) return;
        history.record(player.getUuidAsString(), changeSet(player, player.getServerWorld(), description, changes));
    }

    /** Removes {@code found} (players and what stands on others' land excepted) without drops, as one step to undo; how many went. */
    public static int remove(ServerPlayerEntity player, Collection<? extends Entity> found, String description) {
        List<? extends Entity> open = FabricLandProtectionService.open(player, found);
        takeOpen(player, open, description);
        return (int) open.stream().filter(e -> !(e instanceof PlayerEntity)).count();
    }

    /** {@link #remove}, with the data of what went (a rider that went too is in its mount's). */
    public static List<Change> take(ServerPlayerEntity player, Collection<? extends Entity> found, String description) {
        return takeOpen(player, FabricLandProtectionService.open(player, found), description);
    }

    private static List<Change> takeOpen(ServerPlayerEntity player, List<? extends Entity> found, String description) {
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

    private static final class EntityChangeSet implements PlatformChangeSet {
        private final String editId;
        private final ServerWorld world;
        private final List<Change> changes;
        private final String sourceId;
        private final String description;
        private final long time;

        EntityChangeSet(ServerWorld world, List<Change> changes, String sourceId, String description) {
            this(EditIds.next(), System.currentTimeMillis(), world, changes, sourceId, description);
        }

        EntityChangeSet(String editId, long time, ServerWorld world, List<Change> changes, String sourceId, String description) {
            this.editId = editId;
            this.time = time;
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

        @Override public String kind() { return KIND; }

        @Override
        public void write(DataOutputStream out) throws IOException {
            out.writeUTF(world.getRegistryKey().getValue().toString());
            out.writeInt(changes.size());
            for (Change c : changes) {
                out.writeLong(c.id().getMostSignificantBits());
                out.writeLong(c.id().getLeastSignificantBits());
                EntityHistory.write(out, c.before());
                EntityHistory.write(out, c.after());
            }
        }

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
            // reading data leaves what it does not name (a name, effects) as it is
            if (!to.contains("CustomName")) e.setCustomName(null);
            e.readNbt(to);
            NbtCompound whole = to.copy();
            whole.remove("Passengers");
            State now = state(e);
            if (e.hasVehicle() || e.hasPassengers() || now == null || now.own().equals(whole)) return;
            e.discard();
            to = whole;
        }
        Entity back = EntityType.loadEntityWithPassengers(to, world, ent -> ent);
        if (back != null) world.spawnNewEntityAndPassengers(back);
    }
}
