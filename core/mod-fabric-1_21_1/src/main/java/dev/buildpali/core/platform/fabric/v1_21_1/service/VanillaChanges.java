package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.history.ChangeSetImpl;
import dev.buildpali.core.logic.history.CompoundChangeSet;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What a command of the game's own changes while it runs, as one step to undo: blocks are noted as the game writes
 * them, entities (players excepted) are compared before and after. Server thread only.
 */
public final class VanillaChanges implements AutoCloseable {

    /** Entities of a world compared at most; with more, only blocks can be undone and the caller says so. */
    public static final int MAX_ENTITIES = 4096;

    /** What a command changed: blocks and entities recorded, and what could not be. */
    public record Summary(int blocks, int entities, boolean entitiesSkipped, boolean otherWorld) {}

    private static VanillaChanges active;

    private final ServerWorld world;
    private final Long2ObjectLinkedOpenHashMap<Block> before = new Long2ObjectLinkedOpenHashMap<>();
    /** Null when the world has more than {@link #MAX_ENTITIES}. */
    private final Map<UUID, EntityHistory.State> entities;
    private final Set<UUID> spawned = new HashSet<>();
    private boolean otherWorld;

    private VanillaChanges(ServerWorld world) {
        this.world = world;
        this.entities = entitiesOf(world);
    }

    /** Starts noting changes in {@code world}; null while another command is being noted (its changes include these). */
    public static VanillaChanges begin(ServerWorld world) {
        if (active != null) return null;
        return active = new VanillaChanges(world);
    }

    /** The game is about to change the block or block entity at {@code pos} of {@code chunk}. */
    public static void beforeBlock(World in, WorldChunk chunk, BlockPos pos) {
        VanillaChanges now = active;
        if (now == null || in == null || in.isClient || !now.world.getServer().isOnThread()) return;
        if (in != now.world) {
            now.otherWorld = true;
            return;
        }
        long key = PackedPos.pack(pos.getX(), pos.getY(), pos.getZ());
        if (!now.before.containsKey(key)) now.before.put(key, now.at(chunk, pos));
    }

    /** The game is about to change what {@code data} holds, without writing its block. */
    public static void beforeData(BlockEntity data) {
        World in = data.getWorld();
        if (active != null && in != null && !in.isClient) beforeBlock(in, in.getWorldChunk(data.getPos()), data.getPos());
    }

    /** {@code entity} is being put into its world (it does not come with a loading chunk). */
    public static void spawned(Entity entity) {
        VanillaChanges now = active;
        if (now == null || !now.world.getServer().isOnThread()) return;
        if (entity.getWorld() == now.world) now.spawned.add(entity.getUuid());
        else now.otherWorld = true;
    }

    /** From the chunk itself: asking the world for the chunk could wait for one that is being loaded right now. */
    private Block at(WorldChunk chunk, BlockPos pos) {
        BlockState state = chunk.getBlockState(pos);
        BlockEntity data = state.hasBlockEntity() ? chunk.getBlockEntity(pos) : null;
        return FabricWorldAccess.blockOf(state, data == null ? null : data.createNbtWithId(world.getRegistryManager()));
    }

    @Override
    public void close() {
        if (active == this) active = null;
    }

    /** Stops noting and puts what changed into {@code player}'s history as one step. */
    public Summary record(ServerPlayerEntity player, String description) {
        close();
        String owner = player.getUuidAsString();
        ChangeSetImpl blocks = new ChangeSetImpl(description, owner).madeIn(world.getRegistryKey().getValue().toString());
        for (var e : before.long2ObjectEntrySet()) {
            long key = e.getLongKey();
            BlockPos pos = new BlockPos(PackedPos.unpackX(key), PackedPos.unpackY(key), PackedPos.unpackZ(key));
            Block now = at(world.getWorldChunk(pos), pos);
            if (!BulkBlockWriter.sameBlock(e.getValue(), now)) blocks.recordPacked(key, e.getValue(), now);
        }
        Map<UUID, EntityHistory.State> now = entities == null ? null : entitiesOf(world);
        List<EntityHistory.Change> changed = List.of();
        if (now != null) {
            Set<UUID> moved = new HashSet<>();
            for (UUID id : entities.keySet()) {
                if (!now.containsKey(id) && elsewhere(id)) moved.add(id);
            }
            if (!moved.isEmpty()) otherWorld = true;
            entities.keySet().removeAll(moved);
            now.keySet().removeIf(id -> !entities.containsKey(id) && !spawned.contains(id));
            changed = EntityHistory.between(entities, now);
        }
        List<ChangeSet> parts = new ArrayList<>(2);
        if (blocks.size() > 0) parts.add(blocks);
        if (!changed.isEmpty()) parts.add(EntityHistory.changeSet(player, world, description, changed));
        var history = CommandServices.getHistoryService();
        if (history != null && !parts.isEmpty()) {
            history.record(owner, parts.size() == 1 ? parts.get(0) : new CompoundChangeSet(description, owner, parts));
        }
        return new Summary(blocks.size(), changed.size(), now == null, otherWorld);
    }

    /** Every loaded entity that is no player; null when there are too many. */
    private static Map<UUID, EntityHistory.State> entitiesOf(ServerWorld world) {
        Map<UUID, EntityHistory.State> found = new LinkedHashMap<>();
        for (Entity e : world.iterateEntities()) {
            if (e instanceof PlayerEntity || e.isRemoved()) continue;
            if (found.size() >= MAX_ENTITIES) return null;
            EntityHistory.State state = EntityHistory.state(e);
            if (state != null) found.put(e.getUuid(), state);
        }
        return found;
    }

    /** Whether {@code id} left {@code world} for another one: putting it back here would make two of it. */
    private boolean elsewhere(UUID id) {
        for (ServerWorld other : world.getServer().getWorlds()) {
            if (other != world && other.getEntity(id) != null) return true;
        }
        return false;
    }
}
