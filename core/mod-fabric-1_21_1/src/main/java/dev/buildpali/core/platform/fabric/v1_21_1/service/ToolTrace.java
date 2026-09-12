package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WorldEdit's /range and /tracemask for BuildPali's long-range clicks — a tool or brush used
 * on nothing within arm's reach. {@code range} is how far the click traces (256 by default).
 * Without a trace mask the trace is vanilla's: the first block with a shape. With one it walks
 * the ray block by block and stops at the first block the mask matches, so
 * {@code tracemask !air,water} reaches the sea floor through the water.
 */
public final class ToolTrace {

    public static final int DEFAULT_RANGE = 256;
    public static final int MAX_RANGE = 1024;

    private record Settings(int range, String mask) {}

    private static final Map<String, Settings> SETTINGS = new ConcurrentHashMap<>();

    private ToolTrace() {}

    public static int range(ServerPlayerEntity player) {
        Settings s = SETTINGS.get(player.getUuidAsString());
        return s == null ? DEFAULT_RANGE : s.range();
    }

    /** The trace mask expression, or null (vanilla's trace). */
    public static String mask(ServerPlayerEntity player) {
        Settings s = SETTINGS.get(player.getUuidAsString());
        return s == null ? null : s.mask();
    }

    public static void setRange(ServerPlayerEntity player, int range) {
        SETTINGS.put(player.getUuidAsString(), new Settings(Math.clamp(range, 1, MAX_RANGE), mask(player)));
    }

    /** @param mask a mask expression (already parsed once by the caller), or null to clear */
    public static void setMask(ServerPlayerEntity player, String mask) {
        SETTINGS.put(player.getUuidAsString(), new Settings(range(player), mask == null || mask.isBlank() ? null : mask.trim()));
    }

    /** The block a long-range click from {@code player} lands on, or null. */
    public static BlockHitResult trace(ServerPlayerEntity player) {
        int range = range(player);
        String expr = mask(player);
        if (expr == null) {
            // the item-use packet has just set the rotation it was sent with; tick delta 1 is that one
            HitResult hit = player.raycast(range, 1f, false);
            return hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK ? bhr : null;
        }
        Mask mask;
        try {
            mask = MaskParser.parse(expr);
        } catch (RuntimeException e) {
            return null;   // checked when it was set
        }
        ServerWorld world = player.getServerWorld();
        Mask bound = MaskBinding.bind(mask, new FabricWorldAccess(world, false), null, null);
        return walk(world, player.getCameraPosVec(1f), player.getRotationVec(1f), range, bound);
    }

    /** Amanatides–Woo voxel walk from {@code eye} along {@code dir}: the first block {@code stop} matches. */
    static BlockHitResult walk(ServerWorld world, Vec3d eye, Vec3d dir, double range, Mask stop) {
        int x = (int) Math.floor(eye.x), y = (int) Math.floor(eye.y), z = (int) Math.floor(eye.z);
        int sx = (int) Math.signum(dir.x), sy = (int) Math.signum(dir.y), sz = (int) Math.signum(dir.z);
        double tdx = sx == 0 ? Double.MAX_VALUE : Math.abs(1 / dir.x);
        double tdy = sy == 0 ? Double.MAX_VALUE : Math.abs(1 / dir.y);
        double tdz = sz == 0 ? Double.MAX_VALUE : Math.abs(1 / dir.z);
        double tx = sx == 0 ? Double.MAX_VALUE : (sx > 0 ? (x + 1 - eye.x) : (eye.x - x)) * tdx;
        double ty = sy == 0 ? Double.MAX_VALUE : (sy > 0 ? (y + 1 - eye.y) : (eye.y - y)) * tdy;
        double tz = sz == 0 ? Double.MAX_VALUE : (sz > 0 ? (z + 1 - eye.z) : (eye.z - z)) * tdz;
        BlockPos.Mutable at = new BlockPos.Mutable();
        double t = 0;
        Direction face = null;
        while (t <= range) {
            if (face != null) {   // not the block the eye is in
                at.set(x, y, z);
                if (world.isOutOfHeightLimit(at)) {
                    if ((y < world.getBottomY() && sy <= 0) || (y >= world.getTopY() && sy >= 0)) return null;
                } else {
                    String id = Registries.BLOCK.getId(world.getBlockState(at).getBlock()).toString();
                    if (stop.test(BlockPos3i.of(x, y, z), id)) {
                        return new BlockHitResult(eye.add(dir.multiply(t)), face, at.toImmutable(), false);
                    }
                }
            }
            if (tx <= ty && tx <= tz) {
                x += sx; t = tx; tx += tdx; face = sx > 0 ? Direction.WEST : Direction.EAST;
            } else if (ty <= tz) {
                y += sy; t = ty; ty += tdy; face = sy > 0 ? Direction.DOWN : Direction.UP;
            } else {
                z += sz; t = tz; tz += tdz; face = sz > 0 ? Direction.NORTH : Direction.SOUTH;
            }
        }
        return null;
    }
}
