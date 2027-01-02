package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.api.msg.InputException;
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

    /** Where a brush lands on a long-range or near click (FastAsyncWorldEdit's //target). */
    public enum Target { BLOCK, FACE, POINT }

    /** Immutable trace/target settings for a player, used for history snapshots. */
    public record Settings(int range, String mask, Target target, int offset) {}

    private static final Settings DEFAULTS = new Settings(DEFAULT_RANGE, null, Target.BLOCK, 0);

    private static final Map<String, Settings> SETTINGS = new ConcurrentHashMap<>();

    private ToolTrace() {}

    private static Settings settings(ServerPlayerEntity player) {
        return SETTINGS.getOrDefault(player.getUuidAsString(), DEFAULTS);
    }

    /** Returns the player's current trace/target settings snapshot (or defaults when unset). */
    public static Settings snapshot(String playerId) {
        return SETTINGS.getOrDefault(playerId, DEFAULTS);
    }

    /** Restores a previously captured trace/target settings snapshot. */
    public static void restore(String playerId, Settings settings) {
        if (settings == null || settings.equals(DEFAULTS)) {
            SETTINGS.remove(playerId);
        } else {
            SETTINGS.put(playerId, settings);
        }
    }

    public static int range(ServerPlayerEntity player) {
        return settings(player).range();
    }

    /** The trace mask expression, or null (vanilla's trace). */
    public static String mask(ServerPlayerEntity player) {
        return settings(player).mask();
    }

    public static Target target(ServerPlayerEntity player) {
        return settings(player).target();
    }

    public static int offset(ServerPlayerEntity player) {
        return settings(player).offset();
    }

    public static void setRange(ServerPlayerEntity player, int range) {
        Settings s = settings(player);
        SETTINGS.put(player.getUuidAsString(), new Settings(Math.clamp(range, 1, MAX_RANGE), s.mask(), s.target(), s.offset()));
    }

    /** @param mask a mask expression (already parsed once by the caller), or null to clear */
    public static void setMask(ServerPlayerEntity player, String mask) {
        Settings s = settings(player);
        SETTINGS.put(player.getUuidAsString(), new Settings(s.range(), mask == null || mask.isBlank() ? null : mask.trim(), s.target(), s.offset()));
    }

    public static void setTarget(ServerPlayerEntity player, Target target, int offset) {
        Settings s = settings(player);
        SETTINGS.put(player.getUuidAsString(), new Settings(s.range(), s.mask(), target, Math.clamp(offset, -64, 64)));
    }

    /**
     * Where a brush used on {@code hit} lands: the block (default), the block in front of the
     * hit face, or — POINT — the point {@code range} blocks along the look even in the air;
     * then moved {@code offset} blocks along the look (negative: toward the player).
     */
    public static BlockPos brushTarget(ServerPlayerEntity player, BlockHitResult hit) {
        Settings s = settings(player);
        Vec3d eye = player.getCameraPosVec(1f), dir = player.getRotationVec(1f);
        BlockPos at;
        if (s.target() == Target.POINT) {
            double d = hit != null ? Math.min(s.range(), Math.sqrt(hit.getPos().squaredDistanceTo(eye))) : s.range();
            at = BlockPos.ofFloored(eye.add(dir.multiply(d)));
        } else if (hit == null) {
            return null;
        } else {
            at = s.target() == Target.FACE ? hit.getBlockPos().offset(hit.getSide()) : hit.getBlockPos();
        }
        if (s.offset() != 0) at = BlockPos.ofFloored(Vec3d.ofCenter(at).add(dir.multiply(s.offset())));
        return at;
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
        var sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        boolean hasSel = sel != null && sel.isComplete();
        Mask bound;
        try {
            bound = MaskBinding.bind(mask, new FabricWorldAccess(world, false),
                hasSel ? sel.getMin() : null, hasSel ? sel.getMax() : null, null, player.getUuidAsString());
        } catch (InputException e) {   // region() without a selection: the click lands nowhere, and says why
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
                BuildPaliCoreFabricMod.getLocalizedString(e.getKey(), e.getArgs())), true);
            return null;
        }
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
