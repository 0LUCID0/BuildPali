package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.Queue;
import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Vec3d;


import dev.buildpali.api.world.BlockPos3i;
import java.util.Locale;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.Block;

/**
 * SelectionOperations contains the mathematical and algorithmic logic
 * for selection manipulation (expand, contract, shift, inset, outset, smart face, grow).
 */
public final class SelectionOperations {

    private SelectionOperations() {}

    // ========== Direction Helpers ==========

    /** A direction word as given, a relative one read from the player's look; none is {@code me} ({@link dev.buildpali.core.logic.type.Direction#resolve}). */
    public static String resolveDirection(String direction, ServerPlayerEntity player) {
        String word = direction == null ? "me" : direction.toLowerCase(Locale.ROOT);
        var set = dev.buildpali.core.logic.type.Direction.SET;
        return set.accepts(word) ? set.parse(word).resolve(player.getYaw(), player.getPitch()).word() : word;
    }

    /** {@code amount} blocks along a direction word ({@link dev.buildpali.core.logic.type.Direction#block}); null when it is not one of the six. */
    public static int[] getDirectionDelta(String direction, int amount) {
        dev.buildpali.core.logic.type.Direction d = dev.buildpali.core.logic.type.Direction.block(direction);
        return d == null ? null : d.times(amount);
    }

    // ========== Bounds Modifiers ==========

    public static BlockPos3i[] expand(BlockPos3i p1, BlockPos3i p2, int amount, String direction, ServerPlayerEntity player) {
        String dir = resolveDirection(direction, player);
        int[] delta = getDirectionDelta(dir, amount);
        if (delta == null) return null;
        return expandBox(p1, p2, delta);
    }

    /**
     * {@code delta}'s face moved out by its amount (east +x moves the high x face). On the box's low and high corners,
     * not pos1 and pos2 as set: a selection made from its high corner to its low one (pos1 east of pos2) took the
     * low face for the high one - a viewport face drag east moved the west face, and the selection shrank.
     */
    static BlockPos3i[] expandBox(BlockPos3i p1, BlockPos3i p2, int[] delta) {
        int[] lo = lo(p1, p2), hi = hi(p1, p2);
        for (int a = 0; a < 3; a++) {
            if (delta[a] < 0) lo[a] += delta[a];
            if (delta[a] > 0) hi[a] += delta[a];
        }
        return new BlockPos3i[]{ new BlockPos3i(lo[0], lo[1], lo[2]), new BlockPos3i(hi[0], hi[1], hi[2]) };
    }

    public static BlockPos3i[] contract(BlockPos3i p1, BlockPos3i p2, int amount, String direction, ServerPlayerEntity player) {
        String dir = resolveDirection(direction, player);
        int[] delta = getDirectionDelta(dir, amount);
        if (delta == null) return null;
        return contractBox(p1, p2, delta);
    }

    /**
     * {@code delta}'s face moved in by its amount (east +x moves the high x face west), on the low and high corners
     * (see {@link #expandBox}), never past the opposite face: the box keeps at least one block (a face dragged through
     * the other turned the selection inside out).
     */
    static BlockPos3i[] contractBox(BlockPos3i p1, BlockPos3i p2, int[] delta) {
        int[] lo = lo(p1, p2), hi = hi(p1, p2);
        for (int a = 0; a < 3; a++) {
            if (delta[a] < 0) lo[a] = Math.min(hi[a], lo[a] - delta[a]);
            if (delta[a] > 0) hi[a] = Math.max(lo[a], hi[a] - delta[a]);
        }
        return new BlockPos3i[]{ new BlockPos3i(lo[0], lo[1], lo[2]), new BlockPos3i(hi[0], hi[1], hi[2]) };
    }

    private static int[] lo(BlockPos3i a, BlockPos3i b) {
        return new int[]{ Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()) };
    }

    private static int[] hi(BlockPos3i a, BlockPos3i b) {
        return new int[]{ Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()) };
    }

    public static BlockPos3i[] shift(BlockPos3i p1, BlockPos3i p2, int amount, String direction, ServerPlayerEntity player) {
        String dir = resolveDirection(direction, player);
        int[] delta = getDirectionDelta(dir, amount);
        if (delta == null) return null;

        BlockPos3i newP1 = new BlockPos3i(p1.getX() + delta[0], p1.getY() + delta[1], p1.getZ() + delta[2]);
        BlockPos3i newP2 = new BlockPos3i(p2.getX() + delta[0], p2.getY() + delta[1], p2.getZ() + delta[2]);

        return new BlockPos3i[]{newP1, newP2};
    }

    public static BlockPos3i[] inset(BlockPos3i p1, BlockPos3i p2, int amount) {
        int minX = Math.min(p1.getX(), p2.getX()) + amount;
        int minY = Math.min(p1.getY(), p2.getY()) + amount;
        int minZ = Math.min(p1.getZ(), p2.getZ()) + amount;
        int maxX = Math.max(p1.getX(), p2.getX()) - amount;
        int maxY = Math.max(p1.getY(), p2.getY()) - amount;
        int maxZ = Math.max(p1.getZ(), p2.getZ()) - amount;

        return new BlockPos3i[]{new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ)};
    }

    public static BlockPos3i[] outset(BlockPos3i p1, BlockPos3i p2, int amount) {
        int minX = Math.min(p1.getX(), p2.getX()) - amount;
        int minY = Math.min(p1.getY(), p2.getY()) - amount;
        int minZ = Math.min(p1.getZ(), p2.getZ()) - amount;
        int maxX = Math.max(p1.getX(), p2.getX()) + amount;
        int maxY = Math.max(p1.getY(), p2.getY()) + amount;
        int maxZ = Math.max(p1.getZ(), p2.getZ()) + amount;

        return new BlockPos3i[]{new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ)};
    }

    // ========== Smart Face ==========

    public static class FaceResult {
        public final BlockPos3i p1;
        public final BlockPos3i p2;
        public final int count;
        public final String targetBlockId;

        public FaceResult(BlockPos3i p1, BlockPos3i p2, int count, String targetBlockId) {
            this.p1 = p1;
            this.p2 = p2;
            this.count = count;
            this.targetBlockId = targetBlockId;
        }
    }

    private static final int[][] DIRS_Y = {{1,0,0},{-1,0,0},{0,0,1},{0,0,-1}};
    private static final int[][] DIRS_X = {{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
    private static final int[][] DIRS_Z = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0}};

    private static final int[] FACE_DX = {1,-1,0,0,0,0};
    private static final int[] FACE_DY = {0,0,1,-1,0,0};
    private static final int[] FACE_DZ = {0,0,0,0,1,-1};

    public static FaceResult computeSmartFace(ServerWorld world, BlockPos3i target, ServerPlayerEntity player, int maxBlocks) {
        BlockPos tpos = new BlockPos(target.getX(), target.getY(), target.getZ());
        BlockState targetState = world.getBlockState(tpos);
        if (targetState.isAir()) {
            return null;
        }

        // Determine face axis from view direction
        Vec3d look = player.getRotationVec(1.0f);
        double ax = Math.abs(look.x), ay = Math.abs(look.y), az = Math.abs(look.z);
        int axis = (ax >= ay && ax >= az) ? 0 : (ay >= az) ? 1 : 2;

        int[][] dirs = axis == 1 ? DIRS_Y : axis == 0 ? DIRS_X : DIRS_Z;

        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new LinkedList<>();
        queue.add(tpos); visited.add(tpos);
        Block targetBlock = targetState.getBlock();
        int minX = tpos.getX(), minY = tpos.getY(), minZ = tpos.getZ();
        int maxX = minX, maxY = minY, maxZ = minZ;

        while (!queue.isEmpty() && visited.size() < maxBlocks) {
            BlockPos cur = queue.poll();
            minX = Math.min(minX, cur.getX()); maxX = Math.max(maxX, cur.getX());
            minY = Math.min(minY, cur.getY()); maxY = Math.max(maxY, cur.getY());
            minZ = Math.min(minZ, cur.getZ()); maxZ = Math.max(maxZ, cur.getZ());
            for (int[] d : dirs) {
                BlockPos next = cur.add(d[0], d[1], d[2]);
                if (visited.contains(next)) continue;
                BlockState ns = world.getBlockState(next);
                if (ns.getBlock() != targetBlock) continue;
                visited.add(next); queue.add(next);
            }
        }

        String targetId = Registries.BLOCK.getId(targetBlock).toString();
        BlockPos3i p1 = new BlockPos3i(minX, minY, minZ);
        BlockPos3i p2 = new BlockPos3i(maxX, maxY, maxZ);
        return new FaceResult(p1, p2, visited.size(), targetId);
    }

    // ========== Grow Selection ==========

    public static BlockPos3i[] growSelection(ServerWorld world, BlockPos3i min, BlockPos3i max, int amount) {
        int bottomY = world.getBottomY();
        int topYExclusive = world.getTopY();
        BlockPos.Mutable p = new BlockPos.Mutable();
        return growSelection(min, max, amount, bottomY, topYExclusive, (x, y, z) -> {
            if (!world.isChunkLoaded(x >> 4, z >> 4)) return false;
            p.set(x, y, z);
            return !world.getBlockState(p).isAir();
        });
    }

    @FunctionalInterface
    interface NonAirPredicate {
        boolean isNonAir(int x, int y, int z);
    }

    /**
     * Expands the selection box by at most one block per step into adjacent non-air blocks.
     * Snapshots each step's bounds before iterating so mutating the next bounds cannot run away to world border.
     */
    static BlockPos3i[] growSelection(BlockPos3i min, BlockPos3i max, int amount,
                                      int bottomY, int topYExclusive, NonAirPredicate nonAir) {
        int newMinX = min.getX(), newMinY = min.getY(), newMinZ = min.getZ();
        int newMaxX = max.getX(), newMaxY = max.getY(), newMaxZ = max.getZ();

        for (int step = 0; step < amount; step++) {
            int curMinX = newMinX, curMinY = newMinY, curMinZ = newMinZ;
            int curMaxX = newMaxX, curMaxY = newMaxY, curMaxZ = newMaxZ;
            int nextMinX = curMinX, nextMinY = curMinY, nextMinZ = curMinZ;
            int nextMaxX = curMaxX, nextMaxY = curMaxY, nextMaxZ = curMaxZ;

            for (int x = curMinX; x <= curMaxX; x++) {
                for (int y = curMinY; y <= curMaxY; y++) {
                    for (int z = curMinZ; z <= curMaxZ; z++) {
                        if (x > curMinX && x < curMaxX && y > curMinY && y < curMaxY && z > curMinZ && z < curMaxZ) continue;
                        if (!nonAir.isNonAir(x, y, z)) continue;
                        for (int i = 0; i < 6; i++) {
                            int nx = x + FACE_DX[i], ny = y + FACE_DY[i], nz = z + FACE_DZ[i];
                            if (ny < bottomY || ny >= topYExclusive) continue;
                            if (nx >= nextMinX && nx <= nextMaxX && ny >= nextMinY && ny <= nextMaxY && nz >= nextMinZ && nz <= nextMaxZ) continue;
                            if (nonAir.isNonAir(nx, ny, nz)) {
                                if (nx < nextMinX) nextMinX = nx;
                                if (ny < nextMinY) nextMinY = ny;
                                if (nz < nextMinZ) nextMinZ = nz;
                                if (nx > nextMaxX) nextMaxX = nx;
                                if (ny > nextMaxY) nextMaxY = ny;
                                if (nz > nextMaxZ) nextMaxZ = nz;
                            }
                        }
                    }
                }
            }

            if (nextMinX == curMinX && nextMinY == curMinY && nextMinZ == curMinZ
                    && nextMaxX == curMaxX && nextMaxY == curMaxY && nextMaxZ == curMaxZ) {
                break;
            }
            newMinX = nextMinX; newMinY = nextMinY; newMinZ = nextMinZ;
            newMaxX = nextMaxX; newMaxY = nextMaxY; newMaxZ = nextMaxZ;
        }

        return new BlockPos3i[]{new BlockPos3i(newMinX, newMinY, newMinZ), new BlockPos3i(newMaxX, newMaxY, newMaxZ)};
    }

    // ========== Shape Bounds Helpers ==========

    public static BlockPos3i[] getSphereBounds(int cx, int cy, int cz, int radius) {
        BlockPos3i p1 = new BlockPos3i(cx - radius, cy - radius, cz - radius);
        BlockPos3i p2 = new BlockPos3i(cx + radius, cy + radius, cz + radius);
        return new BlockPos3i[]{p1, p2};
    }

    public static BlockPos3i[] getCylinderBounds(int cx, int cy, int cz, int radius, int height) {
        BlockPos3i p1 = new BlockPos3i(cx - radius, cy, cz - radius);
        BlockPos3i p2 = new BlockPos3i(cx + radius, cy + height - 1, cz + radius);
        return new BlockPos3i[]{p1, p2};
    }

    public static BlockPos3i[] getEllipsoidBounds(int cx, int cy, int cz, int rx, int ry, int rz) {
        BlockPos3i p1 = new BlockPos3i(cx - rx, cy - ry, cz - rz);
        BlockPos3i p2 = new BlockPos3i(cx + rx, cy + ry, cz + rz);
        return new BlockPos3i[]{p1, p2};
    }

    /** Expands the vertical bounds to the world top ({@code up}), bottom ({@code down}), or both ({@code vertical}). */
    public static BlockPos3i[] expandMax(ServerWorld world, BlockPos3i p1, BlockPos3i p2, String mode) {
        int bottom = world.getBottomY();
        int top = world.getTopY() - 1;
        int curMinY = Math.min(p1.getY(), p2.getY());
        int curMaxY = Math.max(p1.getY(), p2.getY());
        int minY = "up".equalsIgnoreCase(mode) ? curMinY : bottom;
        int maxY = "down".equalsIgnoreCase(mode) ? curMaxY : top;
        return new BlockPos3i[]{
            new BlockPos3i(p1.getX(), minY, p1.getZ()),
            new BlockPos3i(p2.getX(), maxY, p2.getZ())
        };
    }
}
