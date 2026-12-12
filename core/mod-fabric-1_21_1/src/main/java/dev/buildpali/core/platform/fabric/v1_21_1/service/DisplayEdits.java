package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditIds;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MarkerEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import org.joml.Quaternionf;
import org.joml.Vector3f;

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
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.display.place_failed"), false);
            return;
        }
        record(player, new EntityChange(world, null, snapshot(e), e.getUuid(), player.getUuidAsString(), "Place display"));
    }

    /** The most blocks one "rotate as displays" turns into displays (each block is an entity). */
    public static final int MAX_ROTATED_DISPLAYS = 4096;

    /**
     * The selection turned by any angle about {@code axis} as block displays: each block becomes a display at the
     * selection's centre whose transformation turns it to its exact place - no resampling, nothing on a grid, as a
     * decoration (displays are entities: not solid, not breakable). The blocks are removed; the removal and the
     * displays are one undo. The turn's sense is the block rotation's: about Y east towards south, about X up
     * towards south, about Z east towards up.
     */
    public static void rotateSelectionAsDisplays(ServerPlayerEntity player, double degrees, String axis) {
        ServerWorld world = player.getServerWorld();
        String id = player.getUuidAsString();
        var sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
        if (sel == null || !sel.isComplete()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.display.need_selection"), false);
            return;
        }
        var min = sel.getMin();
        var max = sel.getMax();
        List<BlockPos> cells = new ArrayList<>();
        List<BlockState> states = new ArrayList<>();
        for (BlockPos p : BlockPos.iterate(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ())) {
            BlockState s = world.getBlockState(p);
            if (s.isAir()) continue;
            if (cells.size() >= MAX_ROTATED_DISPLAYS) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.display.too_many", "max", MAX_ROTATED_DISPLAYS), false);
                return;
            }
            cells.add(p.toImmutable());
            states.add(s);
        }
        if (cells.isEmpty()) return;
        double cx = (min.getX() + max.getX() + 1) / 2.0, cy = (min.getY() + max.getY() + 1) / 2.0, cz = (min.getZ() + max.getZ() + 1) / 2.0;
        Quaternionf turn = turn(axis, degrees);
        var history = CommandServices.getHistoryService();
        if (history != null) history.startCompound(id, "Rotate as displays");
        // the blocks go through the edit queue (so undo has them); the displays come once they're gone
        SessionEditRunner.inOrder(player, () -> {
            var session = SessionEditRunner.newSession(player);
            for (BlockPos p : cells) {
                session.setBlock(BlockPos3i.of(p.getX(), p.getY(), p.getZ()),
                    new FabricBlockImpl("minecraft:air"));
            }
            CompletableFuture<?> done = session.commit();
            Runnable spawn = () -> {
                try {
                    for (int i = 0; i < cells.size(); i++) {
                        BlockPos p = cells.get(i);
                        Vector3f at = new Vector3f((float) (p.getX() - cx), (float) (p.getY() - cy), (float) (p.getZ() - cz));
                        turn.transform(at);
                        NbtCompound nbt = new NbtCompound();
                        nbt.putString("id", "minecraft:block_display");
                        nbt.put("block_state", NbtHelper.fromBlockState(states.get(i)));
                        NbtCompound t = new NbtCompound();
                        t.put("left_rotation", floats(turn.x, turn.y, turn.z, turn.w));
                        t.put("right_rotation", floats(0f, 0f, 0f, 1f));
                        t.put("translation", floats(at.x, at.y, at.z));
                        t.put("scale", floats(1f, 1f, 1f));
                        nbt.put("transformation", t);
                        Entity e = EntityType.loadEntityWithPassengers(nbt, world, ent -> {
                            ent.refreshPositionAndAngles(cx, cy, cz, 0f, 0f);
                            return ent;
                        });
                        if (e != null && world.spawnNewEntityAndPassengers(e)) {
                            record(player, new EntityChange(world, null, snapshot(e), e.getUuid(), id, "Place display"));
                        }
                    }
                } finally {
                    if (history != null && history.isCompoundActive(id)) history.endCompound(id);
                }
            };
            if (done == null) world.getServer().execute(spawn);
            else done.whenComplete((r, err) -> world.getServer().execute(spawn));
            return done;
        });
    }

    /** The display turn for {@code degrees} about {@code axis}, in the block rotation's sense. */
    public static Quaternionf turn(String axis, double degrees) {
        float r = (float) Math.toRadians(degrees);
        String a = axis == null ? "y" : axis.trim().toLowerCase(Locale.ROOT);
        return switch (a) {
            case "x" -> new Quaternionf().rotateX(r);
            case "z" -> new Quaternionf().rotateZ(r);
            default -> new Quaternionf().rotateY(-r);   // JOML turns east towards north about +Y
        };
    }

    /** Changes a display's content (if given), size and turn. */
    public static void edit(ServerPlayerEntity player, UUID id, String content, float scale, float yaw) {
        ServerWorld world = player.getServerWorld();
        if (!(world.getEntity(id) instanceof DisplayEntity d)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.display.gone"), false);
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

    public static boolean isManagedEntity(Entity e) {
        return e instanceof DisplayEntity || e instanceof ArmorStandEntity || e instanceof MarkerEntity;
    }

    public static void delete(ServerPlayerEntity player, UUID id) {
        ServerWorld world = player.getServerWorld();
        Entity e = world.getEntity(id);
        if (!isManagedEntity(e)) return;
        NbtCompound before = snapshot(e);
        e.discard();
        record(player, new EntityChange(world, before, null, id, player.getUuidAsString(), "Remove entity"));
    }

    /** Duplicates a Display, ArmorStand, or Marker entity with a fresh UUID and undo entry (§9.12). */
    public static void duplicate(ServerPlayerEntity player, UUID id) {
        ServerWorld world = player.getServerWorld();
        Entity src = world.getEntity(id);
        if (!isManagedEntity(src)) return;
        NbtCompound copyNbt = snapshot(src);
        copyNbt.remove("UUID");
        Entity copy = EntityType.loadEntityWithPassengers(copyNbt, world, ent -> {
            ent.refreshPositionAndAngles(src.getX() + 0.5, src.getY(), src.getZ(), src.getYaw(), src.getPitch());
            return ent;
        });
        if (copy == null || !world.spawnNewEntityAndPassengers(copy)) return;
        record(player, new EntityChange(world, null, snapshot(copy), copy.getUuid(),
            player.getUuidAsString(), "Duplicate entity"));
    }

    /**
     * Applies position delta/absolute, rotation delta/absolute, display scale multiplier, or transform reset (§9.12).
     * Spec pairs separated by {@code ;}: {@code pos=dx,dy,dz}, {@code abs=1}, {@code rot=rx,ry,rz},
     * {@code rot_abs=1}, {@code scale=sx,sy,sz}, {@code reset=1}.
     */
    public static void transform(ServerPlayerEntity player, UUID id, String spec) {
        ServerWorld world = player.getServerWorld();
        Entity e = world.getEntity(id);
        if (!isManagedEntity(e) || spec == null || spec.isBlank()) return;

        Map<String, String> kv = parseKv(spec);
        NbtCompound before = snapshot(e);
        NbtCompound after = before.copy();

        double nx = e.getX(), ny = e.getY(), nz = e.getZ();
        float nyaw = e.getYaw(), npitch = e.getPitch();

        if ("1".equals(kv.get("reset")) && e instanceof DisplayEntity d) {
            String kind = displayKindOf(d);
            after.put("transformation", transformation(1.0f, kind));
            nyaw = 0f;
            npitch = 0f;
            NbtList rot = new NbtList();
            rot.add(NbtFloat.of(0f));
            rot.add(NbtFloat.of(0f));
            after.put("Rotation", rot);
        }

        double[] posVals = parseDoubles(kv.get("pos"), 3);
        if (posVals != null) {
            boolean abs = "1".equals(kv.get("abs"));
            nx = abs ? posVals[0] : nx + posVals[0];
            ny = abs ? posVals[1] : ny + posVals[1];
            nz = abs ? posVals[2] : nz + posVals[2];
            if (!Double.isFinite(nx) || !Double.isFinite(ny) || !Double.isFinite(nz)) return;
        }

        double[] rotVals = parseDoubles(kv.get("rot"), 3);
        if (rotVals != null) {
            boolean rotAbs = "1".equals(kv.get("rot_abs"));
            if (e instanceof DisplayEntity d) {
                NbtCompound tr = ensureTransformation(after, displayKindOf(d));
                Quaternionf q = rotAbs ? new Quaternionf() : readQuat(tr, "left_rotation");
                if (rotVals[1] != 0.0) q.mul(turn("y", rotVals[1]));
                if (rotVals[0] != 0.0) q.mul(turn("x", rotVals[0]));
                if (rotVals[2] != 0.0) q.mul(turn("z", rotVals[2]));
                q.normalize();
                tr.put("left_rotation", floats(q.x, q.y, q.z, q.w));
            } else {
                nyaw = rotAbs ? (float) rotVals[1] : nyaw + (float) rotVals[1];
                npitch = MathHelper.clamp(rotAbs ? (float) rotVals[0] : npitch + (float) rotVals[0], -90f, 90f);
                nyaw = MathHelper.wrapDegrees(nyaw);
                NbtList rot = new NbtList();
                rot.add(NbtFloat.of(nyaw));
                rot.add(NbtFloat.of(npitch));
                after.put("Rotation", rot);
            }
        }

        double[] scaleMul = parseDoubles(kv.get("scale"), 3);
        if (scaleMul != null && e instanceof DisplayEntity d) {
            NbtCompound tr = ensureTransformation(after, displayKindOf(d));
            float[] cur = readVec3(tr, "scale", 1f);
            float sx = MathHelper.clamp(cur[0] * (float) scaleMul[0], 0.05f, 16.0f);
            float sy = MathHelper.clamp(cur[1] * (float) scaleMul[1], 0.05f, 16.0f);
            float sz = MathHelper.clamp(cur[2] * (float) scaleMul[2], 0.05f, 16.0f);
            tr.put("scale", floats(sx, sy, sz));
        }

        NbtList posList = new NbtList();
        posList.add(net.minecraft.nbt.NbtDouble.of(nx));
        posList.add(net.minecraft.nbt.NbtDouble.of(ny));
        posList.add(net.minecraft.nbt.NbtDouble.of(nz));
        after.put("Pos", posList);

        e.readNbt(after);
        e.refreshPositionAndAngles(nx, ny, nz, nyaw, npitch);
        e.setHeadYaw(nyaw);
        record(player, new EntityChange(world, before, snapshot(e), id, player.getUuidAsString(), "Transform entity"));
    }

    /** Applies pose & visibility flags from SNBT onto an existing {@link ArmorStandEntity} (§9.12). */
    public static void applyArmorStandPose(ServerPlayerEntity player, UUID id, String snbt) {
        ServerWorld world = player.getServerWorld();
        if (!(world.getEntity(id) instanceof ArmorStandEntity stand) || snbt == null || snbt.isBlank()) return;
        NbtCompound patch;
        try {
            patch = StringNbtReader.parse(snbt);
        } catch (Exception e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", e), false);
            return;
        }
        NbtCompound before = snapshot(stand);
        NbtCompound after = before.copy();
        for (String key : new String[]{"ShowArms", "NoBasePlate", "Small", "Invisible", "NoGravity", "Pose"}) {
            if (patch.contains(key)) {
                after.put(key, patch.get(key).copy());
            }
        }
        stand.readNbt(after);
        record(player, new EntityChange(world, before, snapshot(stand), id, player.getUuidAsString(), "Pose armor stand"));
    }

    /** Edits common/type-specific advanced properties on a {@link DisplayEntity} (§9.12). */
    public static void editDisplayAdvanced(ServerPlayerEntity player, UUID id, String kindHint, String spec) {
        ServerWorld world = player.getServerWorld();
        if (!(world.getEntity(id) instanceof DisplayEntity d) || spec == null || spec.isBlank()) return;
        Map<String, String> kv = parseKv(spec);
        NbtCompound before = snapshot(d);
        NbtCompound after = before.copy();
        String kind = displayKindOf(d);

        String content = kv.get("content");
        if (content != null && !content.isBlank()) {
            if (!fill(player, world, after, kind, content)) return;
        }
        String bb = kv.get("billboard");
        if (bb != null && ("fixed".equals(bb) || "vertical".equals(bb) || "horizontal".equals(bb) || "center".equals(bb))) {
            after.putString("billboard", bb);
        }
        if (kv.containsKey("view_range")) {
            try {
                after.putFloat("view_range", MathHelper.clamp(Float.parseFloat(kv.get("view_range")), 0.05f, 16.0f));
            } catch (NumberFormatException ignored) {}
        }
        if (kv.containsKey("interp")) {
            try {
                after.putInt("interpolation_duration", MathHelper.clamp(Integer.parseInt(kv.get("interp")), 0, 100));
            } catch (NumberFormatException ignored) {}
        }
        if (kv.containsKey("bright_b") && kv.containsKey("bright_s")) {
            try {
                int b = Integer.parseInt(kv.get("bright_b"));
                int s = Integer.parseInt(kv.get("bright_s"));
                if (b < 0 || s < 0) {
                    after.remove("brightness");
                } else {
                    NbtCompound bright = new NbtCompound();
                    bright.putInt("block", MathHelper.clamp(b, 0, 15));
                    bright.putInt("sky", MathHelper.clamp(s, 0, 15));
                    after.put("brightness", bright);
                }
            } catch (NumberFormatException ignored) {}
        }
        if (d instanceof DisplayEntity.TextDisplayEntity) {
            if (kv.containsKey("line_width")) {
                try {
                    after.putInt("line_width", MathHelper.clamp(Integer.parseInt(kv.get("line_width")), 20, 600));
                } catch (NumberFormatException ignored) {}
            }
            if (kv.containsKey("shadow")) after.putBoolean("shadow", "1".equals(kv.get("shadow")));
            if (kv.containsKey("see_through")) after.putBoolean("see_through", "1".equals(kv.get("see_through")));
        }
        d.readNbt(after);
        record(player, new EntityChange(world, before, snapshot(d), id, player.getUuidAsString(), "Edit display options"));
    }

    private static String displayKindOf(DisplayEntity d) {
        if (d instanceof DisplayEntity.BlockDisplayEntity) return "block";
        if (d instanceof DisplayEntity.ItemDisplayEntity) return "item";
        return "text";
    }

    private static Map<String, String> parseKv(String spec) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String part : spec.split("[;\n]")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            map.put(part.substring(0, eq).trim().toLowerCase(Locale.ROOT), part.substring(eq + 1).trim());
        }
        return map;
    }

    private static double[] parseDoubles(String csv, int count) {
        if (csv == null || csv.isBlank()) return null;
        String[] parts = csv.split(",");
        if (parts.length < count) return null;
        double[] out = new double[count];
        for (int i = 0; i < count; i++) {
            try {
                out[i] = Double.parseDouble(parts[i].trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return out;
    }

    private static NbtCompound ensureTransformation(NbtCompound entityNbt, String kind) {
        if (entityNbt.contains("transformation", NbtElement.COMPOUND_TYPE)) {
            return entityNbt.getCompound("transformation").copy();
        }
        NbtCompound fresh = transformation(1.0f, kind);
        entityNbt.put("transformation", fresh);
        return fresh;
    }

    private static Quaternionf readQuat(NbtCompound tr, String key) {
        if (tr.contains(key, NbtElement.LIST_TYPE)) {
            NbtList list = tr.getList(key, NbtElement.FLOAT_TYPE);
            if (list.size() >= 4) {
                return new Quaternionf(list.getFloat(0), list.getFloat(1), list.getFloat(2), list.getFloat(3));
            }
        }
        return new Quaternionf();
    }

    private static float[] readVec3(NbtCompound tr, String key, float def) {
        if (tr.contains(key, NbtElement.LIST_TYPE)) {
            NbtList list = tr.getList(key, NbtElement.FLOAT_TYPE);
            if (list.size() >= 3) {
                return new float[]{list.getFloat(0), list.getFloat(1), list.getFloat(2)};
            }
        }
        return new float[]{def, def, def};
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
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.display.unknown_item", "item", c), false);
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
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.display.unknown_block", "block", c), false);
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
        private final String editId = EditIds.next();

        @Override public String getId() { return editId; }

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
