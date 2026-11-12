package dev.buildpali.ai.logic.simulation;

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

        if (idx < tokens.length && "bp".equalsIgnoreCase(tokens[idx])) {
            idx++;
            if (idx < tokens.length && "edit".equalsIgnoreCase(tokens[idx])) {
                idx++;
            }
        }

        if (idx >= tokens.length) return;
        String verb = tokens[idx].toLowerCase(Locale.ROOT);

        if ("setblock".equals(verb)) {
            // setblock <x> <y> <z> <block>
            if (idx + 4 <= tokens.length) {
                try {
                    int x = Integer.parseInt(tokens[idx + 1]);
                    int y = Integer.parseInt(tokens[idx + 2]);
                    int z = Integer.parseInt(tokens[idx + 3]);
                    String block = idx + 4 < tokens.length ? tokens[idx + 4] : "minecraft:stone";
                    setBlock(x, y, z, block);
                } catch (NumberFormatException ignored) {}
            }
        } else if ("fill".equals(verb)) {
            // fill <x1> <y1> <z1> <x2> <y2> <z2> <block> [hollow|outline|replace|keep|destroy]
            if (idx + 7 <= tokens.length) {
                try {
                    int x1 = Integer.parseInt(tokens[idx + 1]);
                    int y1 = Integer.parseInt(tokens[idx + 2]);
                    int z1 = Integer.parseInt(tokens[idx + 3]);
                    int x2 = Integer.parseInt(tokens[idx + 4]);
                    int y2 = Integer.parseInt(tokens[idx + 5]);
                    int z2 = Integer.parseInt(tokens[idx + 6]);
                    String block = idx + 7 < tokens.length ? tokens[idx + 7] : "minecraft:stone";

                    boolean hollow = false;
                    for (int i = idx + 7; i < tokens.length; i++) {
                        if ("hollow".equalsIgnoreCase(tokens[i])) {
                            hollow = true;
                            break;
                        }
                    }

                    int minX = Math.min(x1, x2);
                    int maxX = Math.max(x1, x2);
                    int minY = Math.min(y1, y2);
                    int maxY = Math.max(y1, y2);
                    int minZ = Math.min(z1, z2);
                    int maxZ = Math.max(z1, z2);

                    for (int x = minX; x <= maxX; x++) {
                        for (int y = minY; y <= maxY; y++) {
                            for (int z = minZ; z <= maxZ; z++) {
                                boolean border = (x == minX || x == maxX || y == minY || y == maxY || z == minZ || z == maxZ);
                                if (hollow) {
                                    if (border) {
                                        setBlock(x, y, z, block);
                                    } else {
                                        setBlock(x, y, z, "minecraft:air");
                                    }
                                } else {
                                    setBlock(x, y, z, block);
                                }
                            }
                        }
                    }
                } catch (NumberFormatException ignored) {}
            }
        } else if ("shape".equals(verb)) {
            executeShapeCommand(tokens, idx);
        }
    }

    private void executeShapeCommand(String[] tokens, int idx) {
        if (idx + 1 >= tokens.length) return;
        String sub = tokens[idx + 1].toLowerCase(Locale.ROOT);
        boolean hollow = "hollow".equalsIgnoreCase(tokens[tokens.length - 1]);
        try {
            if ("cylinder".equals(sub) && idx + 8 <= tokens.length) {
                String block = tokens[idx + 2];
                int r = Math.max(1, Integer.parseInt(tokens[idx + 3]));
                int h = Math.max(1, Integer.parseInt(tokens[idx + 4]));
                int cx = Integer.parseInt(tokens[idx + 5]);
                int cy = Integer.parseInt(tokens[idx + 6]);
                int cz = Integer.parseInt(tokens[idx + 7]);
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
            } else if ("cone".equals(sub) && idx + 8 <= tokens.length) {
                String block = tokens[idx + 2];
                int r = Math.max(1, Integer.parseInt(tokens[idx + 3]));
                int h = Math.max(1, Integer.parseInt(tokens[idx + 4]));
                int cx = Integer.parseInt(tokens[idx + 5]);
                int cy = Integer.parseInt(tokens[idx + 6]);
                int cz = Integer.parseInt(tokens[idx + 7]);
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
            } else if (("sphere".equals(sub) || "dome".equals(sub)) && idx + 7 <= tokens.length) {
                String block = tokens[idx + 2];
                int r = Math.max(1, Integer.parseInt(tokens[idx + 3]));
                int cx = Integer.parseInt(tokens[idx + 4]);
                int cy = Integer.parseInt(tokens[idx + 5]);
                int cz = Integer.parseInt(tokens[idx + 6]);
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
            } else if ("pyramid".equals(sub) && idx + 7 <= tokens.length) {
                String block = tokens[idx + 2];
                int size = Math.max(1, Integer.parseInt(tokens[idx + 3]));
                int cx = Integer.parseInt(tokens[idx + 4]);
                int cy = Integer.parseInt(tokens[idx + 5]);
                int cz = Integer.parseInt(tokens[idx + 6]);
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
            } else if ("cuboid".equals(sub) && idx + 9 <= tokens.length) {
                String block = tokens[idx + 2];
                int w = Math.max(1, Integer.parseInt(tokens[idx + 3]));
                int h = Math.max(1, Integer.parseInt(tokens[idx + 4]));
                int l = Math.max(1, Integer.parseInt(tokens[idx + 5]));
                int cx = Integer.parseInt(tokens[idx + 6]);
                int cy = Integer.parseInt(tokens[idx + 7]);
                int cz = Integer.parseInt(tokens[idx + 8]);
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
            }
        } catch (NumberFormatException ignored) {}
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
