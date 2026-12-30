package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.platform.fabric.v1_21_1.io.BlockEntityWriteGate;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.logic.clipboard.EntityFilter;
import dev.buildpali.core.logic.clipboard.ClipboardEntity;
import dev.buildpali.core.logic.clipboard.EntityFilter;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.FlipAxis;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.RotationAxis;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.io.BlockEntityWriteGate;
import dev.buildpali.core.platform.fabric.v1_21_1.service.DisplayPose;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EntityHistory;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.BlockAttachedEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtDouble;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/**
 * The entities of a clipboard: read with the selection, turned with its blocks and spawned with a paste.
 *
 * <p>A display's model turns, mirrors and scales whole. Any other entity turns about the vertical only (as the game's
 * structure blocks turn it); on its side or upside down it keeps its pose and only its place moves.</p>
 */
public final class EntityCopies {

    private EntityCopies() {}

    /** The entities standing in a cell of min..max (of {@code shape} when there is one), players excepted. */
    static List<Entity> find(ServerWorld world, BlockPos3i min, BlockPos3i max, Region shape) {
        return find(world, min, max, shape, EntityFilter.ALL);
    }

    /** The entities matching {@code filter} standing in min..max (of {@code shape} when there is one), players excepted. */
    static List<Entity> find(ServerWorld world, BlockPos3i min, BlockPos3i max, Region shape, EntityFilter filter) {
        if (filter == null || filter == EntityFilter.OFF) return List.of();
        // the box a block wider: a display has no size of its own, and one on the box's face is not found by it
        Box box = new Box(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1);
        return world.getOtherEntities(null, box.expand(1), e -> {
            if (e instanceof PlayerEntity || !box.contains(e.getPos())) return false;
            if (!filter.matches(Registries.ENTITY_TYPE.getId(e.getType()).toString())) return false;
            BlockPos cell = e.getBlockPos();
            return shape == null || shape.contains(BlockPos3i.of(cell.getX(), cell.getY(), cell.getZ()));
        });
    }

    /** The data of {@link #find}'s entities, each as a new one with its place counted from {@code min}. */
    static List<ClipboardEntity> read(ServerWorld world, BlockPos3i min, BlockPos3i max, Region shape) {
        return read(world, min, max, shape, EntityFilter.ALL);
    }

    /** The data of {@link #find}'s entities matching {@code filter}, each counted from {@code min}. */
    public static List<ClipboardEntity> read(ServerWorld world, BlockPos3i min, BlockPos3i max, Region shape, EntityFilter filter) {
        List<Entity> found = find(world, min, max, shape, filter);
        Set<Entity> all = new HashSet<>(found);
        List<ClipboardEntity> out = new ArrayList<>();
        for (Entity e : found) {
            if (e.hasVehicle() && all.contains(e.getVehicle())) continue;   // in its mount's data
            NbtCompound nbt = EntityHistory.snapshot(e);
            if (nbt == null) continue;
            asNew(nbt);
            out.add(new ClipboardEntity(e.getX() - min.getX(), e.getY() - min.getY(), e.getZ() - min.getZ(), nbt));
        }
        return out;
    }

    /**
     * Removes {@link #find}'s entities from the world, as one step to undo, and gives their data; they stay the same ones.
     * Those {@code player} may not place stay where they are: taken, they could not be put down again.
     */
    static List<ClipboardEntity> take(ServerPlayerEntity player, BlockPos3i min, BlockPos3i max, Region shape, String description) {
        return take(player, min, max, shape, description, EntityFilter.ALL);
    }

    static List<ClipboardEntity> take(ServerPlayerEntity player, BlockPos3i min, BlockPos3i max, Region shape, String description, EntityFilter filter) {
        List<Entity> found = find(player.getServerWorld(), min, max, shape, filter);
        BlockEntityActor actor = BlockEntityWriteGate.actorOf(player);
        List<Entity> may = found.stream().filter(e -> BlockEntityWriteGate.mayWrite(e.getRootVehicle(), actor)).toList();
        if (may.size() < found.size()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.entity.blocked", "count", found.size() - may.size()));
        }
        List<ClipboardEntity> out = new ArrayList<>();
        for (EntityHistory.Change went : EntityHistory.take(player, may, description)) {
            NbtList pos = went.before().getList("Pos", NbtElement.DOUBLE_TYPE);
            out.add(new ClipboardEntity(pos.getDouble(0) - min.getX(), pos.getDouble(1) - min.getY(), pos.getDouble(2) - min.getZ(),
                went.before()));
        }
        return out;
    }

    /** {@code taken} as a clipboard holds them. */
    static List<ClipboardEntity> asNew(List<ClipboardEntity> taken) {
        return each(taken, e -> new double[]{e.x, e.y, e.z}, EntityCopies::forgetSelf);
    }

    private static void asNew(NbtCompound nbt) {
        withRiders(nbt, EntityCopies::forgetSelf);
    }

    private static void forgetSelf(NbtCompound one) {
        one.remove("UUID");    // a paste is a new entity
        one.remove("leash");   // tied to a place in the old spot
    }

    /** Their places counted from {@code corner} instead of cell 0, 0, 0 (a copy of a shape can start past it). */
    static List<ClipboardEntity> from(BlockPos3i corner, List<ClipboardEntity> entities) {
        if (corner.equals(BlockPos3i.ORIGIN)) return entities;
        return entities.stream()
            .map(e -> e.with(e.x - corner.getX(), e.y - corner.getY(), e.z - corner.getZ(), e.data)).toList();
    }

    /** Turned with a clipboard of {@code size} that becomes {@code turnedSize}. */
    static List<ClipboardEntity> turned(ServerWorld world, List<ClipboardEntity> entities, int[] size, int[] turnedSize,
                                        RotationAxis axis, double degrees) {
        Quaternionf turn = DisplayPose.turn(axis.name(), degrees);
        return each(entities, e -> ClipboardTransform.turnedPoint(new double[]{e.x, e.y, e.z}, size, turnedSize, axis, degrees), one -> {
            float yaw = yaw(one), pitch = pitch(one);
            if (isDisplay(one)) {
                if (axis == RotationAxis.Y) {
                    face(one, yaw + (float) degrees, pitch);
                } else {
                    // an entity's own yaw and pitch can't hold a roll: the whole turn goes into the model
                    DisplayPose.of(one).turned(turn.mul(DisplayPose.facing(yaw, pitch), new Quaternionf())).writeTo(one);
                    face(one, 0f, 0f);
                }
            } else if (axis == RotationAxis.Y) {
                BlockRotation quarter = MinecraftStateTransformer.toMinecraft(ClipboardTransform.nearestQuarter(degrees));
                boolean exact = ClipboardTransform.isQuarterTurn(degrees);
                refacing(world, one, e -> exact || e instanceof BlockAttachedEntity ? e.applyRotation(quarter) : yaw + degrees);
            }
        });
    }

    /** Mirrored with a clipboard of {@code size}. */
    static List<ClipboardEntity> flipped(ServerWorld world, List<ClipboardEntity> entities, int[] size, FlipAxis axis) {
        return each(entities, e -> new double[]{
            axis == FlipAxis.X ? size[0] - e.x : e.x,
            axis == FlipAxis.Y ? size[1] - e.y : e.y,
            axis == FlipAxis.Z ? size[2] - e.z : e.z}, one -> {
            if (isDisplay(one)) {
                boolean block = one.contains("block_state", NbtElement.COMPOUND_TYPE);
                DisplayPose.of(one).mirrored(axis, block).writeTo(one);
                face(one, axis == FlipAxis.Y ? yaw(one) : 0f - yaw(one), axis == FlipAxis.X ? pitch(one) : 0f - pitch(one));
                if (block) one.put("block_state", flippedState(one.getCompound("block_state"), axis));
            } else if (axis != FlipAxis.Y) {
                BlockMirror mirror = axis == FlipAxis.X ? BlockMirror.FRONT_BACK : BlockMirror.LEFT_RIGHT;
                refacing(world, one, e -> e.applyMirror(mirror));
            }
        });
    }

    /** Moved apart or together with a clipboard scaled by {@code factor}; displays grow or shrink with it. */
    static List<ClipboardEntity> scaled(List<ClipboardEntity> entities, double factor) {
        float f = (float) factor;
        return each(entities, e -> new double[]{e.x * factor, e.y * factor, e.z * factor}, one -> {
            if (isDisplay(one)) DisplayPose.of(one).sized(f, f, f).writeTo(one);
        });
    }

    /** Those of {@code entities} that {@code player} may place, without what only an operator may; says how many stay out. */
    static List<ClipboardEntity> allowed(ServerPlayerEntity player, List<ClipboardEntity> entities) {
        BlockEntityActor actor = BlockEntityWriteGate.actorOf(player);
        List<ClipboardEntity> out = new ArrayList<>(entities.size());
        for (ClipboardEntity e : entities) {
            NbtCompound nbt = BlockEntityWriteGate.admitEntity((NbtCompound) e.data, actor, e.fromFile).nbt();
            if (nbt != null) out.add(e.with(e.x, e.y, e.z, nbt));
        }
        if (out.size() < entities.size()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.entity.blocked", "count", entities.size() - out.size()));
        }
        return out;
    }

    /** How many entities these are, riders included. */
    static int count(List<ClipboardEntity> entities) {
        int[] n = {0};
        for (ClipboardEntity e : entities) withRiders((NbtCompound) e.data, one -> n[0]++);
        return n[0];
    }

    /** Spawns them with the clipboard's cell 0, 0, 0 at each of {@code targets}, as one step to undo; how many came. */
    public static int place(ServerPlayerEntity player, List<ClipboardEntity> entities, List<BlockPos3i> targets, String description) {
        ServerWorld world = player.getServerWorld();
        List<EntityHistory.Change> placed = new ArrayList<>();
        BlockEntityActor actor = BlockEntityWriteGate.actorOf(player);
        var land = FabricLandProtectionService.checkerFor(world, player);
        int skipped = 0;
        for (BlockPos3i target : targets) for (ClipboardEntity c : entities) {
            BlockPos to = BlockPos.ofFloored(target.getX() + c.x, target.getY() + c.y, target.getZ() + c.z);
            if (!land.canModify(to.getX(), to.getY(), to.getZ())) {
                skipped++;
                continue;
            }
            Entity e = load(world, (NbtCompound) c.data, new Vec3d(target.getX() + c.x, target.getY() + c.y, target.getZ() + c.z));
            if (e == null || !BlockEntityWriteGate.mayWrite(e, actor) || !world.spawnNewEntityAndPassengers(e)) continue;
            placed.add(new EntityHistory.Change(e.getUuid(), null, EntityHistory.snapshot(e)));
        }
        FabricLandProtectionService.tellSkipped(player, skipped);
        EntityHistory.record(player, description, placed);
        return placed.size();
    }

    private static Entity load(ServerWorld world, NbtCompound data, Vec3d at) {
        NbtCompound nbt = data.copy();
        withRiders(nbt, one -> moveTo(one, at));
        Entity e = EntityType.loadEntityWithPassengers(nbt, world, one -> one);
        if (e instanceof BlockAttachedEntity hung) {
            // it stands where its block and size put it: a painting an even number of blocks wide sits between two
            // cells, and which of them holds it depends on the way it faces
            Vec3d off = at.subtract(hung.getPos());
            BlockPos cell = hung.getAttachedBlockPos().add((int) Math.round(off.x), (int) Math.round(off.y), (int) Math.round(off.z));
            hung.setPosition(cell.getX(), cell.getY(), cell.getZ());
        }
        return e;
    }

    private static void moveTo(NbtCompound one, Vec3d at) {
        NbtList pos = new NbtList();
        pos.add(NbtDouble.of(at.x));
        pos.add(NbtDouble.of(at.y));
        pos.add(NbtDouble.of(at.z));
        one.put("Pos", pos);
        if (!one.contains("TileX")) return;
        BlockPos cell = BlockPos.ofFloored(at);
        one.putInt("TileX", cell.getX());
        one.putInt("TileY", cell.getY());
        one.putInt("TileZ", cell.getZ());
    }

    private static List<ClipboardEntity> each(List<ClipboardEntity> entities, Function<ClipboardEntity, double[]> place,
                                              Consumer<NbtCompound> pose) {
        List<ClipboardEntity> out = new ArrayList<>(entities.size());
        for (ClipboardEntity e : entities) {
            double[] p = place.apply(e);
            NbtCompound nbt = ((NbtCompound) e.data).copy();
            withRiders(nbt, pose);
            out.add(e.with(p[0], p[1], p[2], nbt));
        }
        return out;
    }

    private static void withRiders(NbtCompound nbt, Consumer<NbtCompound> change) {
        change.accept(nbt);
        NbtList riders = nbt.getList("Passengers", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < riders.size(); i++) withRiders(riders.getCompound(i), change);
    }

    /** The game's own rule for the entity's kind ({@code yaw}: it answers the new yaw), kept in {@code one}. */
    private static void refacing(ServerWorld world, NbtCompound one, ToDoubleFunction<Entity> yaw) {
        Entity e = EntityType.getEntityFromNbt(one, world).orElse(null);
        if (e == null) return;
        face(one, (float) yaw.applyAsDouble(e), pitch(one));
        if (!(e instanceof BlockAttachedEntity)) return;
        NbtCompound now = e.writeNbt(new NbtCompound());
        for (String key : new String[]{"Facing", "facing"}) {
            if (now.contains(key)) one.put(key, now.get(key));
        }
    }

    private static boolean isDisplay(NbtCompound one) {
        return one.contains("transformation");
    }

    private static NbtCompound flippedState(NbtCompound state, FlipAxis axis) {
        var was = NbtHelper.toBlockState(Registries.BLOCK.getReadOnlyWrapper(), state);
        String now = MinecraftStateTransformer.INSTANCE.flip(FabricBlockStates.toStateString(was), axis);
        return NbtHelper.fromBlockState(MinecraftStateTransformer.parse(now));
    }

    private static float yaw(NbtCompound one) {
        return one.getList("Rotation", NbtElement.FLOAT_TYPE).getFloat(0);
    }

    private static float pitch(NbtCompound one) {
        return one.getList("Rotation", NbtElement.FLOAT_TYPE).getFloat(1);
    }

    private static void face(NbtCompound one, float yaw, float pitch) {
        NbtList rotation = new NbtList();
        rotation.add(NbtFloat.of(yaw));
        rotation.add(NbtFloat.of(pitch));
        one.put("Rotation", rotation);
    }
}
