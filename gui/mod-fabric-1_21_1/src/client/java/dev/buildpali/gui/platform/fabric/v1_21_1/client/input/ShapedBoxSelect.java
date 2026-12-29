package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.api.region.CylinderRegion;
import dev.buildpali.api.region.EllipsoidRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.region.SphereRegion;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * The box select in a shape mode (sphere, cylinder, ellipsoid), as the wand makes the shape: the block pressed is the
 * centre, the block under the cursor gives its size. One place for the drag's live preview and the command sent on
 * release, so the preview is the selection made.
 */
public final class ShapedBoxSelect {

    /** The shapes the box select can make, in the order they are offered. */
    public static final List<String> MODES = List.of("cuboid", "sphere", "cylinder", "ellipsoid", "chunk");

    private ShapedBoxSelect() {}

    private static int dist(double a, double b) {
        return Math.max(1, (int) Math.round(Math.sqrt(a * a + b * b)));
    }

    /**
     * The box the box select makes between {@code c} and {@code e}: in chunk mode the whole chunk columns they cover
     * (bottom of the world to the top, as {@code sel chunk} selects), else the two blocks as they are.
     */
    public static BlockPos[] corners(String mode, BlockPos c, BlockPos e) {
        if (!"chunk".equals(mode) || c == null || e == null) return new BlockPos[]{ c, e };
        var world = net.minecraft.client.MinecraftClient.getInstance().world;
        int bottom = world != null ? world.getBottomY() : -64, top = world != null ? world.getTopY() - 1 : 319;
        int x0 = (Math.min(c.getX(), e.getX()) >> 4) << 4, z0 = (Math.min(c.getZ(), e.getZ()) >> 4) << 4;
        int x1 = ((Math.max(c.getX(), e.getX()) >> 4) << 4) + 15, z1 = ((Math.max(c.getZ(), e.getZ()) >> 4) << 4) + 15;
        return new BlockPos[]{ new BlockPos(x0, bottom, z0), new BlockPos(x1, top, z1) };
    }

    /** The shape for {@code mode} from centre {@code c} to {@code e}; null for a box ("cuboid", "chunk") or no mode. */
    public static Region region(String mode, BlockPos c, BlockPos e) {
        if (mode == null || c == null || e == null) return null;
        int dx = Math.abs(e.getX() - c.getX()), dy = Math.abs(e.getY() - c.getY()), dz = Math.abs(e.getZ() - c.getZ());
        BlockPos3i centre = BlockPos3i.of(c.getX(), c.getY(), c.getZ());
        switch (mode) {
            case "sphere":
                return new SphereRegion(centre, Math.max(1, (int) Math.round(Math.sqrt((double) dx * dx + (double) dy * dy + (double) dz * dz))));
            case "cylinder":
                return new CylinderRegion(BlockPos3i.of(c.getX(), Math.min(c.getY(), e.getY()), c.getZ()), dist(dx, dz), dy + 1);
            case "ellipsoid":
                return new EllipsoidRegion(centre, Math.max(1, dx), Math.max(1, dy), Math.max(1, dz));
            default:
                return null;
        }
    }

    /** The selection command for that shape; null for the box. */
    public static String command(String mode, BlockPos c, BlockPos e) {
        Region r = region(mode, c, e);
        if (r instanceof SphereRegion s) {
            BlockPos3i m = s.getCenter();
            return "selection sphere " + s.getRadius() + " at=" + m.getX() + "," + m.getY() + "," + m.getZ();
        }
        if (r instanceof CylinderRegion cy) {
            BlockPos3i b = cy.getBottomCenter();
            return "selection cylinder " + cy.getRadius() + " " + cy.getHeight() + " at=" + b.getX() + "," + b.getY() + "," + b.getZ();
        }
        if (r instanceof EllipsoidRegion el) {
            BlockPos3i m = el.getCenter();
            return "selection ellipsoid " + el.getRx() + " " + el.getRy() + " " + el.getRz() + " at=" + m.getX() + "," + m.getY() + "," + m.getZ();
        }
        return null;
    }
}
