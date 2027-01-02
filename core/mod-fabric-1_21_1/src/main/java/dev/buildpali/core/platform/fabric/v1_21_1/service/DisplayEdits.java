package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import dev.buildpali.core.logic.util.InputDepth;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.BlockState;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MarkerEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The edits of displays, armor stands and markers, for the editor's packets and {@code /bp entity} alike; each is one undo.
 *
 * <p>Parts:
 * <ul>
 *   <li>placing a display, and the selection turned as displays</li>
 *   <li>what the packets ask, naming entities by id ({@code also=} for further ones)</li>
 *   <li>the same edits on a list of entities: move and turn, content, options, copies, removal</li>
 *   <li>reading the {@code name=value;...} specs</li>
 * </ul>
 */
public final class DisplayEdits {

    private DisplayEdits() {}

    /**
     * @param kind    block, item or text
     * @param content a block id, an item id, or the text
     * @param options the display's options, as {@link #editDisplayAdvanced} takes them; may be empty
     * @return whether it was placed (the player is told why not)
     */
    public static boolean spawn(ServerPlayerEntity player, BlockPos at, String kind, String content, float scale, float yaw, String options) {
        if (!FabricLandProtectionService.mayPlace(player, at)) return false;
        ServerWorld world = player.getServerWorld();
        NbtCompound nbt = new NbtCompound();
        if (!fill(player, world, nbt, kind, content)) return false;
        if (options != null) look(nbt, parseKv(options), "text".equals(kind));
        DisplayPose.upright(scale, kind).writeTo(nbt);
        NbtList rot = new NbtList();
        rot.add(NbtFloat.of(yaw));
        rot.add(NbtFloat.of(0f));
        nbt.put("Rotation", rot);
        Entity e = EntityType.loadEntityWithPassengers(nbt, world, ent -> {
            double yOff = "block".equals(kind) ? 0.5 : 0.0;
            ent.refreshPositionAndAngles(at.getX() + 0.5, at.getY() + yOff, at.getZ() + 0.5, yaw, 0f);
            return ent;
        });
        if (e == null || !world.spawnNewEntityAndPassengers(e)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.display.place_failed"), false);
            return false;
        }
        record(player, "Place display", e.getUuid(), null, EntityHistory.snapshot(e));
        return true;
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
        var land = FabricLandProtectionService.checkerFor(world, player);
        for (BlockPos p : BlockPos.iterate(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ())) {
            BlockState s = world.getBlockState(p);
            // a block that stays (others' land) must not come a second time as a display
            if (s.isAir() || !land.canModify(p.getX(), p.getY(), p.getZ())) continue;
            if (cells.size() >= MAX_ROTATED_DISPLAYS) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.display.too_many", "max", MAX_ROTATED_DISPLAYS), false);
                return;
            }
            cells.add(p.toImmutable());
            states.add(s);
        }
        if (cells.isEmpty()) return;
        double cx = (min.getX() + max.getX() + 1) / 2.0, cy = (min.getY() + max.getY() + 1) / 2.0, cz = (min.getZ() + max.getZ() + 1) / 2.0;
        Quaternionf turn = DisplayPose.turn(axis, degrees);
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
                    if (done != null && done.isCompletedExceptionally()) return;   // cancelled: the blocks are back
                    for (int i = 0; i < cells.size(); i++) {
                        BlockPos p = cells.get(i);
                        Vector3f at = new Vector3f((float) (p.getX() - cx), (float) (p.getY() - cy), (float) (p.getZ() - cz));
                        turn.transform(at);
                        NbtCompound nbt = new NbtCompound();
                        nbt.putString("id", "minecraft:block_display");
                        nbt.put("block_state", NbtHelper.fromBlockState(states.get(i)));
                        NbtCompound t = new NbtCompound();
                        t.put("left_rotation", DisplayPose.floats(turn.x, turn.y, turn.z, turn.w));
                        t.put("right_rotation", DisplayPose.floats(0f, 0f, 0f, 1f));
                        t.put("translation", DisplayPose.floats(at.x, at.y, at.z));
                        t.put("scale", DisplayPose.floats(1f, 1f, 1f));
                        nbt.put("transformation", t);
                        Entity e = EntityType.loadEntityWithPassengers(nbt, world, ent -> {
                            ent.refreshPositionAndAngles(cx, cy, cz, 0f, 0f);
                            return ent;
                        });
                        if (e != null && world.spawnNewEntityAndPassengers(e)) {
                            record(player, "Place display", e.getUuid(), null, EntityHistory.snapshot(e));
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

    /** Changes a display's content (if given), size and turn. */
    public static void edit(ServerPlayerEntity player, UUID id, String content, float scale, float yaw) {
        ServerWorld world = player.getServerWorld();
        if (!(world.getEntity(id) instanceof DisplayEntity d)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.display.gone"), false);
            return;
        }
        if (FabricLandProtectionService.open(player, List.of(d)).isEmpty()) return;
        NbtCompound before = EntityHistory.snapshot(d);
        NbtCompound after = before.copy();
        String kind = displayKindOf(d);
        if (content != null && !content.isBlank()) {
            if (!fill(player, world, after, kind, content)) return;
        }
        DisplayPose pose = DisplayPose.of(before);
        // the window's size comes in hundredths; the same one leaves the gizmo's finer or uneven size alone
        if (Math.abs(scale - pose.size()) > 0.006f) {
            float factor = scale / pose.size();
            pose.sized(factor, factor, factor).writeTo(after);
        }
        NbtList rot = new NbtList();
        // the turn comes in whole degrees: the same one leaves a finer one alone
        boolean sameYaw = Math.floorMod(Math.round(d.getYaw()) - Math.round(yaw), 360) == 0;
        rot.add(NbtFloat.of(sameYaw ? d.getYaw() : yaw));
        rot.add(NbtFloat.of(d.getPitch()));
        after.put("Rotation", rot);
        d.readNbt(after);
        record(player, "Edit display", id, before, EntityHistory.snapshot(d));
    }

    public static boolean isManagedEntity(Entity e) {
        return e instanceof DisplayEntity || e instanceof ArmorStandEntity || e instanceof MarkerEntity;
    }

    /** {@code id} and the ones {@code also=} names in {@code spec}: the entities one request is about. */
    private static List<Entity> picked(ServerPlayerEntity player, UUID id, String spec) {
        Set<UUID> ids = new LinkedHashSet<>();
        ids.add(id);
        for (String other : parseKv(spec == null ? "" : spec).getOrDefault("also", "").split(",")) {
            try {
                ids.add(UUID.fromString(other.trim()));
            } catch (IllegalArgumentException ignored) {}
        }
        List<Entity> found = new ArrayList<>();
        for (UUID each : ids) {
            Entity e = player.getServerWorld().getEntity(each);
            if (isManagedEntity(e)) found.add(e);
        }
        return found;
    }

    /** Removes the entity and those {@code also=} names in {@code spec}, as one step to undo. */
    public static void delete(ServerPlayerEntity player, UUID id, String spec) {
        delete(player, picked(player, id, spec));
    }

    /** Removes {@code found} as one step to undo; how many went. */
    public static int delete(ServerPlayerEntity player, List<Entity> found) {
        found = FabricLandProtectionService.open(player, found);
        List<EntityHistory.Change> changes = new ArrayList<>();
        for (Entity e : found) {
            changes.add(new EntityHistory.Change(e.getUuid(), EntityHistory.snapshot(e), null));
            e.discard();
        }
        EntityHistory.record(player, "Remove entity", changes);
        return changes.size();
    }

    /** Copies the entity and those {@code also=} names in {@code spec} half a block along x, as one step to undo (§9.12). */
    public static void duplicate(ServerPlayerEntity player, UUID id, String spec) {
        copy(player, picked(player, id, spec), 0.5, 0, 0);
    }

    /** Places a copy of each of {@code found} that far away, as one step to undo; how many were placed. */
    public static int copy(ServerPlayerEntity player, List<Entity> found, double dx, double dy, double dz) {
        List<EntityHistory.Change> changes = new ArrayList<>();
        var land = FabricLandProtectionService.checkerFor(player.getServerWorld(), player);
        int skipped = 0;
        for (Entity src : found) {
            BlockPos to = BlockPos.ofFloored(src.getX() + dx, src.getY() + dy, src.getZ() + dz);
            if (!land.canModify(to.getX(), to.getY(), to.getZ())) {
                skipped++;
                continue;
            }
            Entity copy = copied(player.getServerWorld(), src, dx, dy, dz);
            if (copy != null) changes.add(new EntityHistory.Change(copy.getUuid(), null, EntityHistory.snapshot(copy)));
        }
        FabricLandProtectionService.tellSkipped(player, skipped);
        EntityHistory.record(player, "Duplicate entity", changes);
        return changes.size();
    }

    private static Entity copied(ServerWorld world, Entity src, double dx, double dy, double dz) {
        NbtCompound copyNbt = EntityHistory.snapshot(src);
        copyNbt.remove("UUID");
        Entity copy = EntityType.loadEntityWithPassengers(copyNbt, world, ent -> {
            ent.refreshPositionAndAngles(src.getX() + dx, src.getY() + dy, src.getZ() + dz, src.getYaw(), src.getPitch());
            return ent;
        });
        return copy != null && world.spawnNewEntityAndPassengers(copy) ? copy : null;
    }

    /**
     * Applies position delta/absolute, rotation delta/absolute, display scale multiplier, or transform reset (§9.12).
     * Spec pairs separated by {@code ;}: {@code pos=dx,dy,dz}, {@code abs=1}, {@code rot=rx,ry,rz},
     * {@code rot_abs=1}, {@code scale=sx,sy,sz}, {@code scale_abs=1}, {@code reset=1}, {@code also=} further entities
     * and {@code pivot=x,y,z}, the point a turn or a size change also moves them about. One step to undo.
     */
    public static void transform(ServerPlayerEntity player, UUID id, String spec) {
        if (spec == null || spec.isBlank()) return;
        transform(player, picked(player, id, spec), spec);
    }

    /** {@link #transform(ServerPlayerEntity, UUID, String)} on {@code found}; how many it reached. */
    public static int transform(ServerPlayerEntity player, List<Entity> found, String spec) {
        found = FabricLandProtectionService.open(player, found);
        Map<String, String> kv = parseKv(spec);
        List<EntityHistory.Change> changes = new ArrayList<>();
        var land = FabricLandProtectionService.checkerFor(player.getServerWorld(), player);
        int[] skipped = {0};
        for (Entity e : found) {
            EntityHistory.Change change = transformed(e, kv, to -> {
                boolean may = land.canModify(to.getX(), to.getY(), to.getZ());
                if (!may) skipped[0]++;
                return may;
            });
            if (change != null) changes.add(change);
        }
        FabricLandProtectionService.tellSkipped(player, skipped[0]);
        EntityHistory.record(player, "Transform entity", changes);
        return changes.size();
    }

    /** Gives the displays of {@code kind} among {@code found} new content, as one step to undo; how many, -1 if refused. */
    public static int fill(ServerPlayerEntity player, List<Entity> found, String kind, String content) {
        found = FabricLandProtectionService.open(player, found);
        List<EntityHistory.Change> changes = new ArrayList<>();
        for (Entity e : found) {
            if (!(e instanceof DisplayEntity d) || !kind.equals(displayKindOf(d))) continue;
            NbtCompound before = EntityHistory.snapshot(d);
            NbtCompound after = before.copy();
            if (!fill(player, player.getServerWorld(), after, kind, content)) return -1;
            d.readNbt(after);
            changes.add(new EntityHistory.Change(d.getUuid(), before, EntityHistory.snapshot(d)));
        }
        EntityHistory.record(player, "Edit display", changes);
        return changes.size();
    }

    /**
     * Sets options on {@code found} as one step to undo: {@code display} on displays, as {@link #editDisplayAdvanced}
     * takes them, {@code stand} on armor stands, as {@link #applyArmorStandPose} does (poses given leave the others).
     * How many it reached.
     */
    public static int options(ServerPlayerEntity player, List<Entity> found, String display, NbtCompound stand) {
        found = FabricLandProtectionService.open(player, found);
        Map<String, String> kv = parseKv(display);
        boolean textOnly = !kv.isEmpty() && TEXT_OPTIONS.containsAll(kv.keySet());
        List<EntityHistory.Change> changes = new ArrayList<>();
        for (Entity e : found) {
            NbtCompound before = EntityHistory.snapshot(e);
            NbtCompound after = before.copy();
            if (e instanceof DisplayEntity && !kv.isEmpty()) {
                boolean text = e instanceof DisplayEntity.TextDisplayEntity;
                if (textOnly && !text) continue;
                look(after, kv, text);
            } else if (e instanceof ArmorStandEntity && !stand.isEmpty()) {
                NbtCompound pose = before.getCompound("Pose").copy();
                pose.copyFrom(stand.getCompound("Pose"));
                NbtCompound patch = stand.copy();
                patch.put("Pose", pose);
                stand(after, patch);
            } else {
                continue;
            }
            e.readNbt(after);
            changes.add(new EntityHistory.Change(e.getUuid(), before, EntityHistory.snapshot(e)));
        }
        EntityHistory.record(player, "Edit entity options", changes);
        return changes.size();
    }

    /** Null when it cannot go there ({@code open} is asked about the block it would stand in). */
    private static EntityHistory.Change transformed(Entity e, Map<String, String> kv, Predicate<BlockPos> open) {
        NbtCompound before = EntityHistory.snapshot(e);
        NbtCompound after = before.copy();

        double nx = e.getX(), ny = e.getY(), nz = e.getZ();
        float nyaw = e.getYaw(), npitch = e.getPitch();

        if ("1".equals(kv.get("reset")) && e instanceof DisplayEntity d) {
            String kind = displayKindOf(d);
            DisplayPose.upright(1.0f, kind).writeTo(after);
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
            if (!Double.isFinite(nx) || !Double.isFinite(ny) || !Double.isFinite(nz)) return null;
        }

        double[] pivot = parseDoubles(kv.get("pivot"), 3);
        double[] rotVals = parseDoubles(kv.get("rot"), 3);
        if (pivot != null && rotVals != null) {
            Vector3f arm = worldTurn(rotVals).transform(
                new Vector3f((float) (nx - pivot[0]), (float) (ny - pivot[1]), (float) (nz - pivot[2])));
            nx = pivot[0] + arm.x;
            ny = pivot[1] + arm.y;
            nz = pivot[2] + arm.z;
        }
        if (rotVals != null) {
            boolean rotAbs = "1".equals(kv.get("rot_abs"));
            if (e instanceof DisplayEntity) {
                DisplayPose pose = DisplayPose.of(after);
                Quaternionf by = worldTurn(rotVals);
                // turns are about the world's axes; the model is drawn inside the entity's own yaw and pitch
                Quaternionf facing = DisplayPose.facing(nyaw, npitch);
                by = new Quaternionf(facing).conjugate().mul(by)
                    .mul(rotAbs ? new Quaternionf(pose.left()).conjugate() : facing);
                pose.turned(by).writeTo(after);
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
        if (pivot != null && scaleMul != null) {
            nx = pivot[0] + (nx - pivot[0]) * scaleMul[0];
            ny = pivot[1] + (ny - pivot[1]) * scaleMul[1];
            nz = pivot[2] + (nz - pivot[2]) * scaleMul[2];
        }
        if (scaleMul != null && e instanceof DisplayEntity) {
            DisplayPose pose = DisplayPose.of(after);
            Vector3f per = "1".equals(kv.get("scale_abs")) ? pose.scale() : new Vector3f(1f);
            int anchorAxis = -1, anchorSign = 0;
            String anchor = kv.get("scale_anchor");
            // how wide a text is only the client knows: it grows about its own point
            if (anchor != null && !(e instanceof DisplayEntity.TextDisplayEntity)) {
                String[] parts = anchor.split(":");
                if (parts.length == 2) {
                    try {
                        anchorAxis = Integer.parseInt(parts[0].trim());
                        anchorSign = Integer.parseInt(parts[1].trim());
                    } catch (NumberFormatException ignored) {
                        anchorAxis = -1;
                        anchorSign = 0;
                    }
                }
            }
            pose.sized((float) scaleMul[0] / per.x, (float) scaleMul[1] / per.y, (float) scaleMul[2] / per.z,
                anchorAxis, anchorSign, DisplayPose.modelStart(displayKindOf((DisplayEntity) e))).writeTo(after);
        }

        if (!open.test(BlockPos.ofFloored(nx, ny, nz))) return null;
        NbtList posList = new NbtList();
        posList.add(net.minecraft.nbt.NbtDouble.of(nx));
        posList.add(net.minecraft.nbt.NbtDouble.of(ny));
        posList.add(net.minecraft.nbt.NbtDouble.of(nz));
        after.put("Pos", posList);

        e.readNbt(after);
        e.refreshPositionAndAngles(nx, ny, nz, nyaw, npitch);
        e.setHeadYaw(nyaw);
        return new EntityHistory.Change(e.getUuid(), before, EntityHistory.snapshot(e));
    }

    private static Quaternionf worldTurn(double[] degrees) {
        return DisplayPose.turn("y", degrees[1]).mul(DisplayPose.turn("x", degrees[0])).mul(DisplayPose.turn("z", degrees[2]));
    }

    /** Applies pose & visibility flags from SNBT onto an existing {@link ArmorStandEntity} (§9.12). */
    public static void applyArmorStandPose(ServerPlayerEntity player, UUID id, String snbt) {
        ServerWorld world = player.getServerWorld();
        if (!(world.getEntity(id) instanceof ArmorStandEntity stand) || snbt == null || snbt.isBlank()) return;
        NbtCompound patch;
        try {
            patch = StringNbtReader.parse(InputDepth.checkNbt(snbt));
        } catch (Exception e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", e), false);
            return;
        }
        if (FabricLandProtectionService.open(player, List.of(stand)).isEmpty()) return;
        NbtCompound before = EntityHistory.snapshot(stand);
        NbtCompound after = before.copy();
        stand(after, patch);
        stand.readNbt(after);
        record(player, "Pose armor stand", id, before, EntityHistory.snapshot(stand));
    }

    /** Takes from {@code patch} only what the editor may change on an armor stand. */
    private static void stand(NbtCompound after, NbtCompound patch) {
        for (String key : new String[]{"ShowArms", "NoBasePlate", "Small", "Invisible", "NoGravity", "Pose"}) {
            if (patch.contains(key)) {
                after.put(key, patch.get(key).copy());
            }
        }
    }

    /** Edits common/type-specific advanced properties on a {@link DisplayEntity} (§9.12). */
    public static void editDisplayAdvanced(ServerPlayerEntity player, UUID id, String kindHint, String spec) {
        ServerWorld world = player.getServerWorld();
        if (!(world.getEntity(id) instanceof DisplayEntity d) || spec == null || spec.isBlank()) return;
        if (FabricLandProtectionService.open(player, List.of(d)).isEmpty()) return;
        Map<String, String> kv = parseKv(spec);
        NbtCompound before = EntityHistory.snapshot(d);
        NbtCompound after = before.copy();
        String kind = displayKindOf(d);

        String content = kv.get("content");
        if (content != null && !content.isBlank()) {
            if (!fill(player, world, after, kind, content)) return;
        }
        look(after, kv, d instanceof DisplayEntity.TextDisplayEntity);
        d.readNbt(after);
        record(player, "Edit display options", id, before, EntityHistory.snapshot(d));
    }

    /** The options only a text display has, as the specs name them. */
    private static final Set<String> TEXT_OPTIONS = Set.of("line_width", "shadow", "see_through", "align", "background");

    /** Writes the options {@code kv} gives; those of a text display only for one ({@code text}). */
    private static void look(NbtCompound after, Map<String, String> kv, boolean text) {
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
        if (text) textLook(after, kv);
    }

    /** Writes the given ones of a text display's options; {@code background} is "standard" or ARGB in hex (0: none). */
    private static void textLook(NbtCompound after, Map<String, String> kv) {
        if (kv.containsKey("line_width")) {
            try {
                after.putInt("line_width", MathHelper.clamp(Integer.parseInt(kv.get("line_width")), 20, 600));
            } catch (NumberFormatException ignored) {}
        }
        if (kv.containsKey("shadow")) after.putBoolean("shadow", "1".equals(kv.get("shadow")));
        if (kv.containsKey("see_through")) after.putBoolean("see_through", "1".equals(kv.get("see_through")));
        String align = kv.get("align");
        if ("left".equals(align) || "center".equals(align) || "right".equals(align)) after.putString("alignment", align);
        String background = kv.get("background");
        if ("standard".equals(background)) {
            after.putBoolean("default_background", true);
        } else if (background != null) {
            try {
                after.putInt("background", Integer.parseUnsignedInt(background, 16));
                after.putBoolean("default_background", false);
            } catch (NumberFormatException ignored) {}
        }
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
                if (!nbt.contains("billboard")) nbt.putString("billboard", "center");
            }
            default -> {
                BlockState state;
                try {
                    state = BlockArgumentParser.block(Registries.BLOCK.getReadOnlyWrapper(), c, false).blockState();
                } catch (CommandSyntaxException e) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.display.unknown_block", "block", c), false);
                    return false;
                }
                nbt.putString("id", "minecraft:block_display");
                nbt.put("block_state", NbtHelper.fromBlockState(state));
            }
        }
        return true;
    }

    private static void record(ServerPlayerEntity player, String description, UUID id, NbtCompound before, NbtCompound after) {
        EntityHistory.record(player, description, List.of(new EntityHistory.Change(id, before, after)));
    }
}
