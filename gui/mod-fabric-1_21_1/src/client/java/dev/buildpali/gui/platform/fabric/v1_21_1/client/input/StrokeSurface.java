package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

/**
 * A brush (or shape) stroke paints the surface as it was when the stroke began, as Axiom's does. Aimed at the world as
 * it is, each dab of a drag landed on the blocks the dab before it had just placed - nearer the camera - so a stroke
 * climbed towards the player and never ran smoothly along the ground.
 * <p>
 * Before a dab is sent, the cells it can change are remembered as they still are ({@link #capture}); while the stroke
 * lasts, {@link #hit()} casts the cursor's ray through the world with those cells read from that memory, so it passes
 * through the stroke's own blocks (and still finds what the stroke removed). The rest of the world is read as it is.
 */
public final class StrokeSurface {

    /** The largest reach of a dab remembered around its centre (a bigger brush past this still climbs at its edge). */
    private static final int MAX_REACH = 32;
    private static final double MAX_DISTANCE = 160.0;

    private static final Long2ObjectOpenHashMap<BlockState> BEFORE = new Long2ObjectOpenHashMap<>();
    private static boolean active;

    private StrokeSurface() {
    }

    /** A stroke starts: nothing remembered yet. */
    public static void begin() {
        BEFORE.clear();
        active = true;
    }

    /** The stroke is over: the world is aimed at as it is again. */
    public static void end() {
        BEFORE.clear();
        active = false;
    }

    public static boolean active() {
        return active;
    }

    /**
     * Remembers the cells within {@code reach} of {@code center} as they are now (a cell already remembered keeps its
     * first state: an earlier dab may have changed it since). Call before sending the dab.
     */
    public static void capture(BlockPos center, int reach) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!active || mc.world == null || center == null) return;
        int r = Math.max(1, Math.min(MAX_REACH, reach));
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    p.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    long key = p.asLong();
                    if (!BEFORE.containsKey(key)) BEFORE.put(key, mc.world.getBlockState(p));
                }
            }
        }
    }

    /** How many cells are remembered (for the harness). */
    public static int remembered() {
        return BEFORE.size();
    }

    /**
     * The block under the cursor: during a stroke, in the world as the stroke found it; otherwise (or with no ray)
     * the viewport's hit as usual.
     */
    public static BlockHitResult hit() {
        BlockHitResult now = ViewportRaycastManager.getCurrentHit();
        MinecraftClient mc = MinecraftClient.getInstance();
        Vec3d[] ray = ViewportRaycastManager.effectiveRay();
        if (!active || BEFORE.isEmpty() || mc.world == null || mc.player == null || ray == null) return now;
        Vec3d from = ray[0], to = from.add(ray[1].normalize().multiply(MAX_DISTANCE));
        return new Before(mc).raycast(new RaycastContext(from, to, RaycastContext.ShapeType.OUTLINE,
            RaycastContext.FluidHandling.NONE, mc.player));
    }

    /**
     * The block the previews aim at: during a stroke, the one its next dab will take ({@link #hit()}); otherwise the
     * viewport's preview hit. Never a miss (null instead).
     */
    public static BlockHitResult previewHit() {
        if (active) {
            BlockHitResult h = hit();
            if (h != null && h.getType() != net.minecraft.util.hit.HitResult.Type.MISS) return h;
        }
        return ViewportRaycastManager.previewHit();
    }

    /** The world with the remembered cells as they were. */
    private record Before(MinecraftClient mc) implements BlockView {
        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
            return BEFORE.containsKey(pos.asLong()) ? null : mc.world.getBlockEntity(pos);
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockState was = BEFORE.get(pos.asLong());
            return was != null ? was : mc.world.getBlockState(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return mc.world.getHeight();
        }

        @Override
        public int getBottomY() {
            return mc.world.getBottomY();
        }
    }
}
