package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

/**
 * Display entities (Axiom's display editing): place a block, item or text display at a
 * block, change its content, size and turn, or remove it. Entities aren't blocks, so each
 * change records its own {@link ChangeSet} — the entity's data before and after — and undo
 * and redo put it back, like any edit.
 */
public final class DisplayEdits {

    private DisplayEdits() {}

    /**
     * @param kind    block, item or text
     * @param content a block id, an item id, or the text
     */
    public static void spawn(ServerPlayerEntity player, BlockPos at, String kind, String content, float scale, float yaw) {
        ServerWorld world = player.getServerWorld();
        NbtCompound nbt = new NbtCompound();
        if (!fill(player, world, nbt, kind, content)) return;
        nbt.put("transformation", transformation(scale, kind));
        NbtList rot = new NbtList();
        rot.add(NbtFloat.of(yaw));
        rot.add(NbtFloat.of(0f));
        nbt.put("Rotation", rot);
        Entity e = EntityType.loadEntityWithPassengers(nbt, world, ent -> {
            ent.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0f);
            return ent;
        });
        if (e == null || !world.spawnNewEntityAndPassengers(e)) {
            player.sendMessage(Text.literal("§cDisplay: could not place it"), false);
            return;
        }
        record(player, new EntityChange(world, null, snapshot(e), e.getUuid(), player.getUuidAsString(), "Place display"));
    }

    /** Changes a display's content (if given), size and turn. */
    public static void edit(ServerPlayerEntity player, UUID id, String content, float scale, float yaw) {
        ServerWorld world = player.getServerWorld();
        if (!(world.getEntity(id) instanceof DisplayEntity d)) {
            player.sendMessage(Text.literal("§cDisplay: that display is gone"), false);
            return;
        }
        NbtCompound before = snapshot(d);
        NbtCompound after = before.copy();
        String kind = d instanceof DisplayEntity.BlockDisplayEntity ? "block"
            : d instanceof DisplayEntity.ItemDisplayEntity ? "item" : "text";
        if (content != null && !content.isBlank()) {
            if (!fill(player, world, after, kind, content)) return;
        }
        after.put("transformation", transformation(scale, kind));
        NbtList rot = new NbtList();
        rot.add(NbtFloat.of(yaw));
        rot.add(NbtFloat.of(d.getPitch()));
        after.put("Rotation", rot);
        d.readNbt(after);
        record(player, new EntityChange(world, before, snapshot(d), id, player.getUuidAsString(), "Edit display"));
    }

    public static void delete(ServerPlayerEntity player, UUID id) {
        ServerWorld world = player.getServerWorld();
        if (!(world.getEntity(id) instanceof DisplayEntity d)) return;
        NbtCompound before = snapshot(d);
        d.discard();
        record(player, new EntityChange(world, before, null, id, player.getUuidAsString(), "Remove display"));
    }

    /** The entity's data with its type id, so it can be spawned back. */
    private static NbtCompound snapshot(Entity e) {
        NbtCompound nbt = new NbtCompound();
        e.saveSelfNbt(nbt);
        return nbt;
    }

    /** Writes the kind's content key; false (and a message) if the id is unknown. */
    private static boolean fill(ServerPlayerEntity player, ServerWorld world, NbtCompound nbt, String kind, String content) {
        String c = content == null ? "" : content.trim();
        switch (kind == null ? "block" : kind) {
            case "item" -> {
                Identifier item = Identifier.tryParse(c.contains(":") ? c : "minecraft:" + c);
                if (item == null || !Registries.ITEM.containsId(item)) {
                    player.sendMessage(Text.literal("§cDisplay: unknown item " + c), false);
                    return false;
                }
                nbt.putString("id", "minecraft:item_display");
                NbtCompound stack = new NbtCompound();
                stack.putString("id", item.toString());
                stack.putInt("count", 1);
                nbt.put("item", stack);
            }
            case "text" -> {
                nbt.putString("id", "minecraft:text_display");
                nbt.putString("text", Text.Serialization.toJsonString(Text.literal(c.isEmpty() ? " " : c), world.getRegistryManager()));
                nbt.putString("billboard", "center");
            }
            default -> {
                Identifier block = Identifier.tryParse(c.contains(":") ? c : "minecraft:" + c);
                if (block == null || !Registries.BLOCK.containsId(block)) {
                    player.sendMessage(Text.literal("§cDisplay: unknown block " + c), false);
                    return false;
                }
                BlockState state = Registries.BLOCK.get(block).getDefaultState();
                nbt.putString("id", "minecraft:block_display");
                nbt.put("block_state", NbtHelper.fromBlockState(state));
            }
        }
        return true;
    }

    /**
     * No turn in the transformation (the entity's yaw turns it) and a uniform {@code scale}.
     * A block display's model starts at its corner, so it is shifted to sit centred on its
     * block (and turn in place); an item sits half its size up; text stays at the point.
     */
    private static NbtCompound transformation(float scale, String kind) {
        float s = Math.max(0.05f, Math.min(16f, scale));
        NbtCompound t = new NbtCompound();
        t.put("left_rotation", floats(0f, 0f, 0f, 1f));
        t.put("right_rotation", floats(0f, 0f, 0f, 1f));
        t.put("translation", "block".equals(kind) ? floats(-s / 2f, 0f, -s / 2f)
            : "item".equals(kind) ? floats(0f, s / 2f, 0f) : floats(0f, 0f, 0f));
        t.put("scale", floats(s, s, s));
        return t;
    }

    private static NbtList floats(float... v) {
        NbtList l = new NbtList();
        for (float f : v) l.add(NbtFloat.of(f));
        return l;
    }

    private static void record(ServerPlayerEntity player, ChangeSet cs) {
        var history = CommandServices.getHistoryService();
        if (history != null) history.record(player.getUuidAsString(), cs);
    }

    /**
     * One display's data before and after (null = it didn't exist). Revert makes the world
     * hold "before", apply "after" — spawning, updating or removing the entity.
     */
    private static final class EntityChange implements ChangeSet {
        private final ServerWorld world;
        private final NbtCompound before, after;
        private final UUID id;
        private final String sourceId;
        private final String description;
        private final long time = System.currentTimeMillis();

        EntityChange(ServerWorld world, NbtCompound before, NbtCompound after, UUID id, String sourceId, String description) {
            this.world = world;
            this.before = before;
            this.after = after;
            this.id = id;
            this.sourceId = sourceId;
            this.description = description;
        }

        @Override public int size() { return 1; }
        @Override public void apply(WorldAccess ignored) { become(after); }
        @Override public void revert(WorldAccess ignored) { become(before); }
        @Override public long getTimestampMillis() { return time; }
        @Override public String getDescription() { return description; }
        @Override public String getSourceId() { return sourceId; }

        private void become(NbtCompound state) {
            Runnable run = () -> {
                Entity e = world.getEntity(id);
                if (state == null) {
                    if (e != null) e.discard();
                } else if (e != null) {
                    e.readNbt(state);
                } else {
                    Entity back = EntityType.loadEntityWithPassengers(state, world, ent -> ent);
                    if (back != null) world.spawnNewEntityAndPassengers(back);
                }
            };
            if (world.getServer().isOnThread()) run.run();
            else world.getServer().execute(run);
        }
    }
}
