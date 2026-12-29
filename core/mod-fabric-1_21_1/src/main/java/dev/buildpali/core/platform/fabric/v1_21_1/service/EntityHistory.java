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
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Entity edits in the player's history: what each entity was before and after, so undo and redo put it back.
 *
 * <p>Entities aren't blocks, so an edit of them records its own {@link ChangeSet}; one command's entities are one step.</p>
 */
public final class EntityHistory {

    /** Undone and redone steps the server thread has still to carry out, in order. */
    private static final Queue<Runnable> RESTORES = new ConcurrentLinkedQueue<>();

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

    /**
     * Carries out the undone steps still waiting for the server thread, which may be a few ticks behind the undo. Before
     * reading an entity to edit it (server thread): a step carried out later would write the entity's old data over the
     * edit. The undo doesn't wait itself: it holds the history's lock, which the server thread may be about to take.
     */
    public static void settle() {
        for (Runnable r; (r = RESTORES.poll()) != null; ) r.run();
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
        @Override public void apply(WorldAccess ignored) { onServer(() -> changes.forEach(c -> become(c.id(), c.before(), c.after()))); }
        @Override public void revert(WorldAccess ignored) { onServer(() -> changes.forEach(c -> become(c.id(), c.after(), c.before()))); }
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

        private void onServer(Runnable run) {
            RESTORES.add(run);
            if (world.getServer().isOnThread()) settle();
            else world.getServer().execute(EntityHistory::settle);
        }

        private void become(UUID id, NbtCompound from, NbtCompound to) {
            if (to == null) {
                discard(world, from);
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
}
