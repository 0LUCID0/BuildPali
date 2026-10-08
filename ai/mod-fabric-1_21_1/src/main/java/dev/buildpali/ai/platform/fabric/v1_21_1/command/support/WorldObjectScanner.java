package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads a bounded region of the world and recognises connected clusters of player-placed (non-natural) blocks as
 * discrete <em>objects</em> (buildings, walls, towers…), rather than treating the world as loose blocks. The result
 * is a short, AI-usable object list so the agent can reason about "the brick building to the north" instead of
 * raw coordinates.
 *
 * <p>Scanning touches block states, so it must run on the server thread. The region is capped to keep the one-off
 * cost bounded.</p>
 */
public final class WorldObjectScanner {

    /** A recognised structure: its bounds, size, dominant material, material mix and a coarse shape kind. */
    public record DetectedObject(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                 int blockCount, String material, String composition, String kind) {
        public int sizeX() { return maxX - minX + 1; }
        public int sizeY() { return maxY - minY + 1; }
        public int sizeZ() { return maxZ - minZ + 1; }
        public int centerX() { return (minX + maxX) / 2; }
        public int centerZ() { return (minZ + maxZ) / 2; }

        /** True if {@code (x,y,z)} lies within this object's bounds expanded by {@code margin} on every axis. */
        public boolean touches(int x, int y, int z, int margin) {
            return x >= minX - margin && x <= maxX + margin
                    && y >= minY - margin && y <= maxY + margin
                    && z >= minZ - margin && z <= maxZ + margin;
        }

        /** A one-line description relative to the viewer, e.g. "stone_bricks building 12x8x10 ~14 blocks N". */
        public String describe(BlockPos from) {
            return String.format(Locale.ROOT, "%s %s %dx%dx%d (~%d blocks) %s at (%d,%d,%d)",
                    material, kind, sizeX(), sizeY(), sizeZ(), blockCount,
                    direction(from.getX(), from.getZ()), centerX(), minY, centerZ());
        }

        /** A compact line for an LLM classification prompt (dimensions, material mix, shape, position). */
        public String promptLine(int idx, BlockPos from) {
            return String.format(Locale.ROOT, "%d. %dx%dx%d, blocks: %s, shape=%s, %s at (%d,%d,%d)",
                    idx, sizeX(), sizeY(), sizeZ(), composition, kind,
                    direction(from.getX(), from.getZ()), centerX(), minY, centerZ());
        }

        private String direction(int fromX, int fromZ) {
            int dx = centerX() - fromX, dz = centerZ() - fromZ;
            if (Math.abs(dx) <= 2 && Math.abs(dz) <= 2) return "here";
            StringBuilder d = new StringBuilder();
            if (dz < -2) d.append("N"); else if (dz > 2) d.append("S");
            if (dx > 2) d.append("E"); else if (dx < -2) d.append("W");
            return d.length() == 0 ? "near" : d.toString();
        }
    }

    private static final int MAX_RADIUS = 24;
    private static final int Y_BELOW = 3;
    private static final int Y_ABOVE = 40;
    private static final int MIN_OBJECT_BLOCKS = 16;
    private static final int MAX_OBJECTS = 12;
    /** Upper bound on a manually-selected region's volume, to keep the one-off scan cost bounded. */
    private static final long MAX_REGION_VOLUME = 1_000_000L;

    /** Natural block registry paths not covered by the tag checks below. */
    private static final Set<String> NATURAL_PATHS = Set.of(
            "gravel", "clay", "bedrock", "obsidian", "crying_obsidian", "magma_block",
            "grass_block", "mycelium", "podzol", "dirt_path", "farmland", "mud", "packed_mud",
            "moss_block", "moss_carpet", "netherrack", "soul_sand", "soul_soil", "warped_nylium",
            "crimson_nylium", "end_stone", "sculk", "cobweb", "snow", "powder_snow", "sugar_cane",
            "bamboo", "cactus", "vine", "glow_lichen", "lily_pad", "seagrass", "kelp", "kelp_plant",
            "dead_bush", "fern", "large_fern", "short_grass", "tall_grass", "pointed_dripstone", "dripstone_block");

    private WorldObjectScanner() {}

    /**
     * Builds a single object from an explicit, player-chosen region (e.g. a selection), scanning the exact box for
     * its material mix and block count. Bounds come straight from the selection so edit-invalidation stays precise.
     * Returns {@code null} if the world is missing, the region is empty of blocks, or it exceeds the volume cap.
     */
    public static DetectedObject fromRegion(ServerWorld world, int ax, int ay, int az, int bx, int by, int bz) {
        if (world == null) return null;
        int minX = Math.min(ax, bx), minY = Math.min(ay, by), minZ = Math.min(az, bz);
        int maxX = Math.max(ax, bx), maxY = Math.max(ay, by), maxZ = Math.max(az, bz);
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume <= 0 || volume > MAX_REGION_VOLUME) return null;
        try {
            Map<String, Integer> materials = new HashMap<>();
            int count = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        BlockState s = world.getBlockState(p.set(x, y, z));
                        if (s.isAir()) continue;
                        count++;
                        materials.merge(Registries.BLOCK.getId(s.getBlock()).getPath(), 1, Integer::sum);
                    }
                }
            }
            if (count == 0) return null;
            String material = materials.entrySet().stream()
                    .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("mixed");
            String composition = materials.entrySet().stream()
                    .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                    .limit(3)
                    .map(e -> e.getKey() + " x" + e.getValue())
                    .collect(Collectors.joining(", "));
            String kind = classifyKind(maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1);
            return new DetectedObject(minX, minY, minZ, maxX, maxY, maxZ, count, material, composition, kind);
        } catch (Exception e) {
            return null;
        }
    }

    /** Recognises structures around {@code center}; returns the largest objects first, empty if none/failure. */
    public static List<DetectedObject> scan(ServerWorld world, BlockPos center) {
        List<DetectedObject> out = new ArrayList<>();
        if (world == null || center == null) return out;
        try {
            final int cx = center.getX(), cy = center.getY(), cz = center.getZ();
            final int r = MAX_RADIUS;
            final int yMin = world.getBottomY() > (cy - Y_BELOW) ? world.getBottomY() : (cy - Y_BELOW);
            final int yMax = cy + Y_ABOVE;
            final int ySpan = yMax - yMin + 1;
            final int span = 2 * r + 1;
            if (ySpan <= 0) return out;

            boolean[][][] visited = new boolean[span][ySpan][span];
            BlockPos.Mutable p = new BlockPos.Mutable();

            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    for (int y = yMin; y <= yMax; y++) {
                        int ix = dx + r, iy = y - yMin, iz = dz + r;
                        if (visited[ix][iy][iz]) continue;
                        p.set(cx + dx, y, cz + dz);
                        if (isNatural(world.getBlockState(p))) {
                            visited[ix][iy][iz] = true;
                            continue;
                        }
                        DetectedObject obj = floodFill(world, cx, cz, r, yMin, yMax, ix, iy, iz, visited);
                        if (obj != null && obj.blockCount() >= MIN_OBJECT_BLOCKS) {
                            out.add(obj);
                        }
                    }
                }
            }
            out.sort((a, b) -> Integer.compare(b.blockCount(), a.blockCount()));
            if (out.size() > MAX_OBJECTS) return new ArrayList<>(out.subList(0, MAX_OBJECTS));
            return out;
        } catch (Exception e) {
            return out;
        }
    }

    private static DetectedObject floodFill(ServerWorld world, int cx, int cz, int r, int yMin, int yMax,
                                            int startIx, int startIy, int startIz, boolean[][][] visited) {
        int span = 2 * r + 1;
        int ySpan = yMax - yMin + 1;
        Deque<int[]> stack = new ArrayDeque<>();
        stack.push(new int[]{startIx, startIy, startIz});
        visited[startIx][startIy][startIz] = true;

        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        int count = 0;
        Map<String, Integer> materials = new HashMap<>();
        BlockPos.Mutable p = new BlockPos.Mutable();

        while (!stack.isEmpty()) {
            int[] c = stack.pop();
            int ix = c[0], iy = c[1], iz = c[2];
            int wx = cx + (ix - r), wy = yMin + iy, wz = cz + (iz - r);
            count++;
            minX = Math.min(minX, wx); minY = Math.min(minY, wy); minZ = Math.min(minZ, wz);
            maxX = Math.max(maxX, wx); maxY = Math.max(maxY, wy); maxZ = Math.max(maxZ, wz);

            p.set(wx, wy, wz);
            String path = Registries.BLOCK.getId(world.getBlockState(p).getBlock()).getPath();
            materials.merge(path, 1, Integer::sum);

            for (int ox = -1; ox <= 1; ox++) {
                for (int oy = -1; oy <= 1; oy++) {
                    for (int oz = -1; oz <= 1; oz++) {
                        if (ox == 0 && oy == 0 && oz == 0) continue;
                        int nx = ix + ox, ny = iy + oy, nz = iz + oz;
                        if (nx < 0 || nx >= span || ny < 0 || ny >= ySpan || nz < 0 || nz >= span) continue;
                        if (visited[nx][ny][nz]) continue;
                        p.set(cx + (nx - r), yMin + ny, cz + (nz - r));
                        if (isNatural(world.getBlockState(p))) {
                            visited[nx][ny][nz] = true;
                            continue;
                        }
                        visited[nx][ny][nz] = true;
                        stack.push(new int[]{nx, ny, nz});
                    }
                }
            }
        }

        String material = materials.entrySet().stream()
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("mixed");
        String composition = materials.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(3)
                .map(e -> e.getKey() + " x" + e.getValue())
                .collect(Collectors.joining(", "));
        String kind = classifyKind(maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1);
        return new DetectedObject(minX, minY, minZ, maxX, maxY, maxZ, count, material, composition, kind);
    }

    private static String classifyKind(int sx, int sy, int sz) {
        int footprint = Math.max(sx, sz);
        if (sy >= 2 * footprint && footprint <= 4) return "pillar";
        if ((sx <= 2 || sz <= 2) && sy >= 3) return "wall";
        if (sy <= 2 && footprint >= 4) return "platform";
        if (sy >= 4 && footprint >= 4) return "building";
        return "structure";
    }

    private static boolean isNatural(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty()) return true;
        if (s.isIn(BlockTags.DIRT) || s.isIn(BlockTags.SAND)
                || s.isIn(BlockTags.BASE_STONE_OVERWORLD) || s.isIn(BlockTags.BASE_STONE_NETHER)
                || s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.LEAVES)
                || s.isIn(BlockTags.ICE) || s.isIn(BlockTags.FLOWERS) || s.isIn(BlockTags.SAPLINGS)) {
            return true;
        }
        String path = Registries.BLOCK.getId(s.getBlock()).getPath();
        return NATURAL_PATHS.contains(path) || path.endsWith("_ore") || path.contains("coral");
    }
}
