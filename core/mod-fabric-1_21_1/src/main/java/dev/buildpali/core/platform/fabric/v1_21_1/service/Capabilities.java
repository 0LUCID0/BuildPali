package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.BlockStateEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditorCameraChunks;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Axiom's building capabilities that need the server: Infinite Reach (a reach attribute),
 * Replace Mode, Force Place and Angel Placement (the held block written where you click,
 * against any face, or in mid-air)
 * and Tinker (turning a block's state with an empty hand). Block changes go through an edit
 * session, so they undo; placing the held block without using it up needs creative mode.
 * No Clip, Phantom and No Updates are per-player flags read by mixins.
 */
public final class Capabilities {

    private static final Identifier REACH_ID = Identifier.of("buildpali", "infinite_reach");
    /** Blocks the reach grows by. */
    public static final double EXTRA_REACH = 64;
    /** How far in front of the eye an angel block may be placed. */
    public static final double ANGEL_RANGE = 8;

    /** Players with No Clip, Phantom, No Updates or Infinite Reach on. */
    private static final Set<UUID> NO_CLIP = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> PHANTOM = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> NO_UPDATES = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> INFINITE_REACH = ConcurrentHashMap.newKeySet();
    /** Players whose game mode has none of the capabilities (PermissionService.modeAllowsTools); their choices are kept. */
    private static final Set<UUID> SUSPENDED = ConcurrentHashMap.newKeySet();
    /** Depth of the player placements/breaks running under No Updates, on this thread. */
    private static final ThreadLocal<int[]> QUIET = ThreadLocal.withInitial(() -> new int[1]);

    private Capabilities() {}

    public static void register() {
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUuid();
            NO_CLIP.remove(id);
            PHANTOM.remove(id);
            NO_UPDATES.remove(id);
            INFINITE_REACH.remove(id);
            SUSPENDED.remove(id);
            EditorCameraChunks.forget(handler.getPlayer());
        });
        // another dimension, or a respawn: the camera recorded was in the world left (its chunks were sent there, and
        // the client, its camera off, said nothing to change it); the client tells the new world's state
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(
            (player, from, to) -> EditorCameraChunks.forget(player));
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register(
            (oldPlayer, newPlayer, alive) -> {
                EditorCameraChunks.forget(oldPlayer);
                newPlayer.getAbilities().setFlySpeed(oldPlayer.getAbilities().getFlySpeed());
                newPlayer.getAbilities().setWalkSpeed(oldPlayer.getAbilities().getWalkSpeed());
                newPlayer.sendAbilitiesUpdate();
                if (INFINITE_REACH.contains(newPlayer.getUuid())) {
                    setInfiniteReach(newPlayer, true);
                }
            });
        // the player's own chunk kept loaded where the player is, while their camera is away
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(EditorCameraChunks::followPlayers);
        // a scope an exception left open ends with the tick
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(server -> {
            if (QUIET.get()[0] != 0) {
                QUIET.get()[0] = 0;
                PlacementPhysics.resetThread();
            }
        });
    }

    /** No Clip (fly through blocks), Phantom (no pressure plates, tripwires, trampling) or No Updates. */
    public static void setFlag(ServerPlayerEntity player, String flag, boolean on) {
        Set<UUID> set = switch (flag == null ? "" : flag) {
            case "no_clip" -> NO_CLIP;
            case "phantom" -> PHANTOM;
            case "no_updates" -> NO_UPDATES;
            default -> null;
        };
        if (set == null) return;
        if (on) set.add(player.getUuid());
        else set.remove(player.getUuid());
    }

    private static boolean on(Set<UUID> flag, Entity e) {
        return flag.contains(e.getUuid()) && !SUSPENDED.contains(e.getUuid());
    }

    /** Turns the player's capabilities off while their game mode doesn't allow them, and back as they were after. */
    public static void suspend(ServerPlayerEntity player, boolean off) {
        if (off) SUSPENDED.add(player.getUuid());
        else SUSPENDED.remove(player.getUuid());
        applyReach(player);
    }

    public static boolean noClip(Entity e) {
        return e instanceof PlayerEntity && on(NO_CLIP, e);
    }

    public static boolean phantom(Entity e) {
        return e instanceof PlayerEntity && on(PHANTOM, e);
    }

    public static boolean noUpdates(Entity e) {
        return e instanceof ServerPlayerEntity && on(NO_UPDATES, e);
    }

    /** Opens a No Updates scope: no neighbour updates, shape updates or scheduled ticks until {@link #endQuiet()}. */
    public static void beginQuiet() {
        QUIET.get()[0]++;
        PlacementPhysics.enter();
    }

    public static void endQuiet() {
        int[] d = QUIET.get();
        if (d[0] <= 0) return;
        d[0]--;
        PlacementPhysics.exit();
    }

    /** Inside a player's No Updates placement or break, on this thread. */
    public static boolean quiet() {
        return QUIET.get()[0] > 0;
    }

    public static void setInfiniteReach(ServerPlayerEntity player, boolean on) {
        if (on) INFINITE_REACH.add(player.getUuid());
        else INFINITE_REACH.remove(player.getUuid());
        applyReach(player);
    }

    private static void applyReach(ServerPlayerEntity player) {
        boolean on = on(INFINITE_REACH, player);
        for (var attr : List.of(EntityAttributes.PLAYER_BLOCK_INTERACTION_RANGE, EntityAttributes.PLAYER_ENTITY_INTERACTION_RANGE)) {
            EntityAttributeInstance inst = player.getAttributeInstance(attr);
            if (inst == null) continue;
            inst.removeModifier(REACH_ID);
            if (on) inst.addPersistentModifier(new EntityAttributeModifier(REACH_ID, EXTRA_REACH, EntityAttributeModifier.Operation.ADD_VALUE));
        }
    }

    /** Replace Mode: the clicked block becomes the held block. */
    public static void replaceAt(ServerPlayerEntity player, BlockPos pos, Direction side) {
        BlockState state = heldPlacement(player, pos, side);
        if (state == null) return;
        write(player, pos, state);
    }

    /**
     * Force Place: the held block against {@code side} of the clicked block, whatever the
     * placement rules say (a torch on nothing, a flower on stone). The block goes where vanilla
     * would put it; nothing is placed into a solid block.
     */
    public static void forceAt(ServerPlayerEntity player, BlockPos clicked, Direction side) {
        Direction face = side == null ? Direction.UP : side;
        BlockPos target = player.getServerWorld().getBlockState(clicked).isReplaceable() ? clicked : clicked.offset(face);
        if (!player.getServerWorld().getBlockState(target).isReplaceable()) return;
        BlockState state = heldPlacement(player, clicked, face);
        if (state == null) return;
        write(player, target, state);
    }

    /** Angel Placement: the held block in mid-air, where the player points (within reach). */
    public static void angelAt(ServerPlayerEntity player, BlockPos pos) {
        if (!player.getServerWorld().getBlockState(pos).isReplaceable()) return;
        if (player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos)) > (ANGEL_RANGE + 2) * (ANGEL_RANGE + 2)) return;
        BlockState state = heldPlacement(player, pos, Direction.UP);
        if (state == null) return;
        write(player, pos, state);
    }

    /**
     * Tinker: an empty-hand right-click turns the block — its facing (or axis, or sign
     * rotation); sneaking flips its half, slab type, or opens/closes it.
     */
    public static void tinker(ServerPlayerEntity player, BlockPos pos, boolean sneaking) {
        BlockState st = player.getServerWorld().getBlockState(pos);
        String[] order = sneaking
            ? new String[]{"half", "type", "open", "hinge", "attachment", "face"}
            : new String[]{"facing", "axis", "rotation", "horizontal_facing", "shape"};
        for (String name : order) {
            Property<?> prop = st.getBlock().getStateManager().getProperty(name);
            if (prop != null && prop != Properties.DOUBLE_BLOCK_HALF) {
                BlockStateEdits.flip(player, pos, name);
                return;
            }
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.cap.tinker.nothing"), true);
    }

    /** What the held block would place as against {@code side} of {@code pos}; null (and a message) if nothing can. */
    private static BlockState heldPlacement(ServerPlayerEntity player, BlockPos pos, Direction side) {
        if (!player.isCreative()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.cap.creative_only"), true);
            return null;
        }
        ItemStack stack = player.getStackInHand(Hand.MAIN_HAND);
        if (!(stack.getItem() instanceof BlockItem bi)) return null;
        BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(pos), side == null ? Direction.UP : side, pos, false);
        BlockState state = null;
        try {
            state = bi.getBlock().getPlacementState(new ItemPlacementContext(player, Hand.MAIN_HAND, stack, hit));
        } catch (RuntimeException ignored) { }
        return state != null ? state : bi.getBlock().getDefaultState();
    }

    private static void write(ServerPlayerEntity player, BlockPos pos, BlockState state) {
        PlatformBlock block = new PlatformBlock(Registries.BLOCK.getId(state.getBlock()).toString(),
            FabricBlockStates.propertiesOf(state), null);
        BlockPos3i at = BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ());
        SessionEditRunner.click(() -> SessionEditRunner.apply(player, session -> session.setBlock(at, block)));
    }
}
