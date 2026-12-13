package dev.buildpali.ai.logic.simulation;

import dev.buildpali.api.command.syntax.BlockBoxArgument;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.WorldVoxelReader;

import java.util.*;
import java.util.regex.Pattern;

/**
 * 테스트 및 벤치마크 검증용 인메모리 가상 복셀 월드 시뮬레이터.
 * <p>
 * 도구와 오케스트레이터 및 LLM이 생성한 실제 텍스트 명령(fill, setblock, bp shape, @offset 등)을
 * 파싱하여 메모리 맵에 직접 적용하고, 블록 좌표와 물리적 상태를 정밀 검증할 수 있습니다.
 * </p>
 */
public class VirtualVoxelWorld implements WorldVoxelReader {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private final Map<String, String> voxels = new HashMap<String, String>();

    private static final Pattern BLOCK = Pattern.compile("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+(?:\\[[a-z0-9_=,.-]+\\])?");
    private int skippedCommands;

    public int skippedCommandCount() { return skippedCommands; }

    public VirtualVoxelWorld() {}

    private String key(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    public void setBlock(int x, int y, int z, String blockId) {
        if (blockId == null || "minecraft:air".equals(blockId) || "air".equals(blockId)) {
            voxels.remove(key(x, y, z));
        } else {
            voxels.put(key(x, y, z), blockId);
        }
    }

    @Override
    public String getBlockId(int x, int y, int z) {
        String b = voxels.get(key(x, y, z));
        return b != null ? b : "minecraft:air";
    }

    @Override
    public boolean isAir(int x, int y, int z) {
        String id = getBlockId(x, y, z);
        return "minecraft:air".equals(id) || "air".equals(id);
    }

    public int countNonAir() {
        return voxels.size();
    }

    public Map<String, String> getRawVoxels() {
        return Collections.unmodifiableMap(voxels);
    }

    public void clear() {
        voxels.clear();
        skippedCommands = 0;
    }

    /**
     * 명령 목록을 순차 시뮬레이션하여 월드에 블록을 배치합니다.
     */
    public void executeCommands(List<String> commands) {
        if (commands == null) return;
        for (String raw : commands) {
            executeSingleCommand(raw);
        }
    }

    public void executeSingleCommand(String raw) {
        if (raw == null) return;
        String cmd = raw.trim();
        if (cmd.startsWith("/")) cmd = cmd.substring(1).trim();

        String[] tokens = WHITESPACE.split(cmd);
        if (tokens.length == 0) return;

        int idx = 0;
        // Skip @offset and modifier tokens like '+' or '@x y z'
        while (idx < tokens.length && (tokens[idx].startsWith("@") || "+".equals(tokens[idx]))) {
            if (tokens[idx].equalsIgnoreCase("@offset") && idx + 3 < tokens.length) {
                idx += 4; // skip @offset x y z
            } else {
                idx++;
            }
        }

        if (idx < tokens.length && tokens[idx].startsWith("/")) {
            tokens[idx] = tokens[idx].substring(1);
        }

        boolean bpEdit = false;
        if (idx < tokens.length && "bp".equalsIgnoreCase(tokens[idx])) {
            idx++;
            if (idx < tokens.length && "edit".equalsIgnoreCase(tokens[idx])) {
                bpEdit = true;
                idx++;
            }
        }

        if (idx >= tokens.length) {
            if (!cmd.isEmpty()) skippedCommands++;
            return;
        }
        String verb = tokens[idx].toLowerCase(Locale.ROOT);

        boolean applied;
        try {
            if (bpEdit && "set".equals(verb)) applied = applyBoxSet(tokens, idx);
            else if ("setblock".equals(verb)) applied = applyVanillaBlocks(tokens, idx, false);
            else if ("fill".equals(verb)) applied = applyVanillaBlocks(tokens, idx, true);
            else applied = "generate".equals(verb) && idx + 1 < tokens.length
                && java.util.Arrays.asList("sphere", "cuboid", "cylinder", "pyramid", "cone", "torus", "dome", "ellipsoid", "circle").contains(tokens[idx + 1].toLowerCase(Locale.ROOT)) && executeShapeCommand(tokens, idx);
        } catch (IllegalArgumentException invalid) {
            applied = false;
        }
        if (!applied) skippedCommands++;
    }

    private boolean applyVanillaBlocks(String[] tokens, int idx, boolean fill) {
        int blockIndex = idx + (fill ? 7 : 4);
        if (blockIndex >= tokens.length || tokens.length > blockIndex + 2) return false;
        String mode = tokens.length > blockIndex + 1 ? tokens[blockIndex + 1] : "replace";
        if (!("replace".equals(mode) || "destroy".equals(mode) || "keep".equals(mode)
                || fill && ("hollow".equals(mode) || "outline".equals(mode)))) return false;
        BlockPos3i from = BlockPos3i.of(Integer.parseInt(tokens[idx + 1]), Integer.parseInt(tokens[idx + 2]),
                Integer.parseInt(tokens[idx + 3]));
        BlockPos3i to = fill ? BlockPos3i.of(Integer.parseInt(tokens[idx + 4]), Integer.parseInt(tokens[idx + 5]),
                Integer.parseInt(tokens[idx + 6])) : from;
        return fillBox(from, to, tokens[blockIndex], mode);
    }

    private boolean applyBoxSet(String[] tokens, int idx) {
        if (tokens.length != idx + 3 || !tokens[idx + 2].startsWith("box=")
                || !BLOCK.matcher(tokens[idx + 1]).matches()) return false;
        BlockPos3i[] box = BlockBoxArgument.parse(tokens[idx + 2].substring(4));
        return fillBox(box[0], box[1], tokens[idx + 1], "replace");
    }

    private boolean fillBox(BlockPos3i from, BlockPos3i to, String material, String mode) {
        long minX = Math.min(from.getX(), to.getX()), maxX = Math.max(from.getX(), to.getX());
        long minY = Math.min(from.getY(), to.getY()), maxY = Math.max(from.getY(), to.getY());
        long minZ = Math.min(from.getZ(), to.getZ()), maxZ = Math.max(from.getZ(), to.getZ());
        // Match the AI build tool's preview budget, including for boxes at integer coordinate limits.
        if (maxX - minX + 1 > 500_000L / (maxY - minY + 1) / (maxZ - minZ + 1)) return false;
        for (long x = minX; x <= maxX; x++) {
            for (long y = minY; y <= maxY; y++) {
                for (long z = minZ; z <= maxZ; z++) {
                    boolean inside = x != minX && x != maxX && y != minY && y != maxY && z != minZ && z != maxZ;
                    if (inside && "outline".equals(mode)) continue;
                    if ("keep".equals(mode) && !isAir((int) x, (int) y, (int) z)) continue;
                    setBlock((int) x, (int) y, (int) z, inside && "hollow".equals(mode) ? "minecraft:air" : material);
                }
            }
        }
        return true;
    }

    private boolean executeShapeCommand(String[] tokens, int idx) {
        if (idx + 1 >= tokens.length) return false;
        String sub = tokens[idx + 1].toLowerCase(Locale.ROOT);
        int centerIndex = idx + 5;
        if ("sphere".equals(sub) || "dome".equals(sub) || "pyramid".equals(sub)) centerIndex = idx + 4;
        if ("cuboid".equals(sub)) centerIndex = idx + 6;
        boolean hollow = false;
        String[] center = null;
        for (int i = centerIndex; i < tokens.length; i++) {
            String token = tokens[i];
            if (token.startsWith("at=")) center = token.substring(3).split(",", -1);
            else if ("hollow".equalsIgnoreCase(token) || "hollow=true".equalsIgnoreCase(token) || "-h".equals(token)) hollow = true;
            else if ("hollow=false".equalsIgnoreCase(token)) hollow = false;
            else if (i >= centerIndex + 3 || token.indexOf('=') >= 0) return false;
        }
        try {
            if (center == null && centerIndex + 3 <= tokens.length)
                center = Arrays.copyOfRange(tokens, centerIndex, centerIndex + 3);
            if (center == null || center.length != 3) return false;
            int cx = Integer.parseInt(center[0]);
            int cy = Integer.parseInt(center[1]);
            int cz = Integer.parseInt(center[2]);
            if ("cylinder".equals(sub)) {
                String block = tokens[idx + 2];
                int r = Math.max(1, Integer.parseInt(tokens[idx + 3]));
                int h = Math.max(1, Integer.parseInt(tokens[idx + 4]));
                for (int y = cy; y < cy + h; y++) {
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            double d = Math.hypot(dx, dz);
                            if (d <= r + 0.5) {
                                boolean onWall = d >= r - 0.8;
                                if (!hollow || onWall) {
                                    setBlock(cx + dx, y, cz + dz, block);
                                }
                            }
                        }
                    }
                }
            } else if ("cone".equals(sub)) {
                String block = tokens[idx + 2];
                int r = Math.max(1, Integer.parseInt(tokens[idx + 3]));
                int h = Math.max(1, Integer.parseInt(tokens[idx + 4]));
                for (int dy = 0; dy < h; dy++) {
                    double frac = 1.0 - (double) dy / Math.max(1, h);
                    double curR = r * frac;
                    int bound = (int) Math.ceil(curR);
                    for (int dx = -bound; dx <= bound; dx++) {
                        for (int dz = -bound; dz <= bound; dz++) {
                            double d = Math.hypot(dx, dz);
                            if (d <= curR + 0.5 && (!hollow || d >= Math.max(0.0, curR - 0.8))) {
                                setBlock(cx + dx, cy + dy, cz + dz, block);
                            }
                        }
                    }
                }
            } else if (("sphere".equals(sub) || "dome".equals(sub))) {
                String block = tokens[idx + 2];
                int r = Math.max(1, Integer.parseInt(tokens[idx + 3]));
                int minDy = "dome".equals(sub) ? 0 : -r;
                for (int dy = minDy; dy <= r; dy++) {
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                            if (d <= r + 0.5 && (!hollow || d >= r - 0.9)) {
                                setBlock(cx + dx, cy + dy, cz + dz, block);
                            }
                        }
                    }
                }
            } else if ("pyramid".equals(sub)) {
                String block = tokens[idx + 2];
                int size = Math.max(1, Integer.parseInt(tokens[idx + 3]));
                int half = size / 2;
                for (int dy = 0; dy <= half; dy++) {
                    int r = half - dy;
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            boolean border = (Math.abs(dx) == r || Math.abs(dz) == r);
                            if (!hollow || border) {
                                setBlock(cx + dx, cy + dy, cz + dz, block);
                            }
                        }
                    }
                }
            } else if ("cuboid".equals(sub)) {
                String block = tokens[idx + 2];
                int w = Math.max(1, Integer.parseInt(tokens[idx + 3]));
                int h = Math.max(1, Integer.parseInt(tokens[idx + 4]));
                int l = Math.max(1, Integer.parseInt(tokens[idx + 5]));
                int minX = cx - w / 2, maxX = minX + w - 1;
                int minY = cy, maxY = cy + h - 1;
                int minZ = cz - l / 2, maxZ = minZ + l - 1;
                for (int x = minX; x <= maxX; x++) {
                    for (int y = minY; y <= maxY; y++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            boolean border = (x == minX || x == maxX || y == minY || y == maxY || z == minZ || z == maxZ);
                            if (!hollow || border) {
                                setBlock(x, y, z, block);
                            }
                        }
                    }
                }
            } else if (idx + 7 < tokens.length) {
                // Fallback shape <sx> <sy> <sz> <block> <x> <y> <z>
                int sx = Integer.parseInt(tokens[idx + 1]);
                int sy = Integer.parseInt(tokens[idx + 2]);
                int sz = Integer.parseInt(tokens[idx + 3]);
                String block = tokens[idx + 4];
                int ox = Integer.parseInt(tokens[idx + 5]);
                int oy = Integer.parseInt(tokens[idx + 6]);
                int oz = Integer.parseInt(tokens[idx + 7]);

                for (int x = ox; x < ox + sx; x++) {
                    for (int y = oy; y < oy + sy; y++) {
                        for (int z = oz; z < oz + sz; z++) {
                            setBlock(x, y, z, block);
                        }
                    }
                }
            } else {
                return false;
            }
            return true;
        } catch (NumberFormatException invalid) { return false; }
    }

    public int countBlocksAtY(int targetY) {
        int count = 0;
        for (Map.Entry<String, String> e : voxels.entrySet()) {
            String[] parts = e.getKey().split(",");
            if (parts.length == 3) {
                try {
                    int y = Integer.parseInt(parts[1]);
                    if (y == targetY) count++;
                } catch (NumberFormatException ignored) {}
            }
        }
        return count;
    }

    public int countGroundTouching(int groundY) {
        return countBlocksAtY(groundY);
    }
}
