package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A shaped selection (sphere, cylinder, ellipsoid, their unions and differences...) drawn as Minecraft draws blocks: its
 * outer block faces, see-through, worked out on a thread of its own (a sphere of radius 120 takes a moment) and kept on
 * the GPU until the shape changes. One for the selection, one for the box select's live preview of a shape.
 */
final class SelectionSkin {

    /** Past this box volume the shape is not worked out (it would take seconds): its box shows. */
    static final long MAX_VOLUME = 30_000_000L;
    /** Past this many faces it is not drawn (the mesh would be too big). */
    static final int MAX_FACES = 600_000;

    private static final ExecutorService BUILDER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "buildpali-selection-skin");
        t.setDaemon(true);
        return t;
    });

    static final SelectionSkin SELECTION = new SelectionSkin();
    static final SelectionSkin PREVIEW = new SelectionSkin();
    /** A selection tool's preview drawn from the ghost pass (the magic select's blocks under the cursor). */
    static final SelectionSkin TOOL = new SelectionSkin();

    private final GhostMesh mesh = GhostMesh.outlines();
    private Object key;
    private BlockPos origin;
    private volatile Object[] ready;
    private volatile boolean building;
    private Object asked;

    private SelectionSkin() {}

    /** One more, for a drawing of its own (an extra selection each). */
    static SelectionSkin create() {
        return new SelectionSkin();
    }

    /**
     * Draws {@code region} (by {@code k}, its identity: the same key, the same mesh). False while there is nothing to
     * show for it (being worked out, too big, empty): the caller shows the box instead.
     */
    boolean draw(MatrixStack matrices, Vec3d cam, Region region, Object k, int argb) {
        Object[] done = ready;
        if (done != null) {
            ready = null;
            GhostMesh.Prepared p = (GhostMesh.Prepared) done[2];
            if (p != null) {
                mesh.upload(done[0], p);
                key = done[0];
                origin = (BlockPos) done[1];
            } else {
                mesh.close();
                key = done[0];
                origin = null;
            }
        }
        if (!Objects.equals(k, key) && !building && !Objects.equals(k, asked)) {
            BlockPos3i lo = region.getMinimumPoint(), hi = region.getMaximumPoint();
            long volume = (long) (hi.getX() - lo.getX() + 1) * (hi.getY() - lo.getY() + 1) * (hi.getZ() - lo.getZ() + 1);
            asked = k;
            if (volume <= MAX_VOLUME) {
                building = true;
                BlockPos o = new BlockPos(lo.getX(), lo.getY(), lo.getZ());
                BUILDER.execute(() -> {
                    try {
                        ready = new Object[]{ k, o, GhostMesh.prepareRegionSkin(region, o, argb, MAX_FACES) };
                    } catch (RuntimeException e) {
                        ready = new Object[]{ k, o, null };
                    } finally {
                        building = false;
                    }
                });
            }
        }
        // while the next one is worked out the last stays drawn (a drag's preview would flash its box between steps)
        boolean fresh = Objects.equals(k, key);
        if (origin == null || mesh.isEmpty() || (!fresh && !building)) return false;
        mesh.draw(matrices, cam, origin);
        return true;
    }

    /** Whether {@code region} is small enough to be worked out (else its box stands for it). */
    static boolean drawable(Region region) {
        BlockPos3i lo = region.getMinimumPoint(), hi = region.getMaximumPoint();
        return (long) (hi.getX() - lo.getX() + 1) * (hi.getY() - lo.getY() + 1) * (hi.getZ() - lo.getZ() + 1) <= MAX_VOLUME;
    }

    /**
     * Whether {@code region} is a plain box (a box, a box fitted to a new box, boxes intersected): drawn as the box
     * lines, not as blocks. A box select or a set operation that comes out a box stays a box.
     */
    static boolean isBox(Region region) {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.isBox(region);
    }

    /** Nothing to show any more (no shaped selection, the drag ended). */
    void clear() {
        mesh.close();
        key = null;
        asked = null;
        origin = null;
    }
}
