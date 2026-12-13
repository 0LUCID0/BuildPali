package dev.buildpali.core.platform.fabric.v1_21_1.util;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BrushableBlockEntity;
import net.minecraft.inventory.LootableInventory;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Clearable;
import net.minecraft.util.math.BlockPos;

/**
 * Whether a player's edits set off physics — gravity (sand, gravel, anvils), fluid flow,
 * and block updates (a torch popping off when its wall goes, fences reconnecting).
 *
 * <p>Off by default, like Axiom: every block keeps exactly the state it was placed with,
 * pasted water stays put and floating sand stays floating. It also keeps edits
 * reversible — an update ripples into cells the edit never wrote, so history can't put
 * them back, and a popped block leaves its item on the ground. {@code /bp system physics on}
 * restores WorldEdit-style placement. "Physics" is three of the player's
 * {@link SideEffects} at once (neighbors, update, validation); {@code /bp system performance} sets
 * them one by one.</p>
 *
 * <p>Suppression is scoped to one placement call on the calling thread (see
 * {@code ScheduledTickSuppressionMixin}, {@code NeighborUpdateSuppressionMixin} and
 * {@code LightingSideEffectMixin}), never global across ticks, so other players' physics
 * are unaffected.</p>
 */
public final class PlacementPhysics {

    /** setBlockState flags with physics off: sync to clients, no neighbor or shape updates. */
    public static final int QUIET_FLAGS = Block.NOTIFY_LISTENERS
            | Block.FORCE_STATE;

    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    /**
     * One placement under a side-effect set: the cell it writes, and what it drops — ticks the
     * block schedules for its own cell (update off), ticks for other cells (neighbors and
     * validation both off: no other cell may react), neighbor updates, and the light check.
     */
    private record Scope(Scope outer, BlockPos pos, boolean ownTicks, boolean otherTicks,
                         boolean neighbors, boolean light) {}

    private static final ThreadLocal<Scope> SCOPE = new ThreadLocal<>();

    private PlacementPhysics() {}

    public static boolean isEnabled(String playerId) {
        return playerId != null && SideEffects.of(playerId).physics();
    }

    public static void setEnabled(String playerId, boolean enabled) {
        SideEffects.setPhysics(playerId, enabled);
    }

    /** Runs {@code placement} with scheduled ticks and neighbor updates suppressed on this thread. */
    public static void withoutPhysics(Runnable placement) {
        int[] depth = DEPTH.get();
        depth[0]++;
        try {
            placement.run();
        } finally {
            depth[0]--;
        }
    }

    /** Runs the placement of {@code pos} with what {@code effects} turns off dropped, on this thread. */
    public static void placing(BlockPos pos, SideEffects.Settings effects, Runnable placement) {
        boolean neighbors = !effects.on(SideEffects.Effect.NEIGHBORS);
        Scope s = new Scope(SCOPE.get(), pos.toImmutable(),
            !effects.on(SideEffects.Effect.UPDATE),
            neighbors && !effects.on(SideEffects.Effect.VALIDATION),
            neighbors,
            effects.get(SideEffects.Effect.LIGHTING) != SideEffects.State.ON);
        SCOPE.set(s);
        try {
            placement.run();
        } finally {
            if (s.outer() == null) SCOPE.remove();
            else SCOPE.set(s.outer());
        }
    }

    /** Opens a suppression scope that {@link #exit()} closes — for mixins, which can't wrap a call. */
    public static void enter() {
        DEPTH.get()[0]++;
    }

    public static void exit() {
        int[] depth = DEPTH.get();
        if (depth[0] > 0) depth[0]--;
    }

    /** Closes scopes left open on this thread (an exception between enter and exit). */
    public static void resetThread() {
        DEPTH.get()[0] = 0;
    }

    /** True inside {@link #withoutPhysics} on the current thread. */
    public static boolean suppressing() {
        return DEPTH.get()[0] > 0;
    }

    /** A tick scheduled for {@code at} now is dropped. */
    public static boolean dropTick(BlockPos at) {
        if (suppressing()) return true;
        Scope s = SCOPE.get();
        return s != null && (at.equals(s.pos()) ? s.ownTicks() : s.otherTicks());
    }

    /** A neighbor update raised now is dropped. */
    public static boolean dropNeighborUpdates() {
        if (suppressing()) return true;
        Scope s = SCOPE.get();
        return s != null && s.neighbors();
    }

    /** A light check queued now is dropped (lighting off, or delayed to {@link DeferredLighting}). */
    public static boolean dropLighting() {
        Scope s = SCOPE.get();
        return s != null && s.light();
    }

    /** Empties any container contents and clears ungenerated loot tables without dropping items. */
    public static void clearBlockEntity(BlockEntity existing) {
        clearContainerData(existing);
    }

    static void clearContainerData(Object existing) {
        if (existing == null) return;
        if (existing instanceof LootableInventory lootable) {
            lootable.setLootTable(null);
            lootable.setLootTableSeed(0L);
        }
        if (existing instanceof BrushableBlockEntity brushable) {
            brushable.setLootTable(null, 0L);
        }
        Clearable.clear(existing);
    }

    /**
     * Silently clears (and when the block type changes, removes) any block entity at {@code bp}
     * before {@code setBlockState} so {@code Block.onStateReplaced} cannot generate loot or drop items.
     */
    public static void clearBlockEntityForReplace(ServerWorld world, BlockPos bp, BlockState newState) {
        if (world == null || bp == null) return;
        BlockEntity existing = world.getBlockEntity(bp);
        if (existing == null) return;
        clearBlockEntity(existing);
        if (newState == null || !world.getBlockState(bp).isOf(newState.getBlock())) {
            world.removeBlockEntity(bp);
        }
    }
}
