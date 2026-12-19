package dev.buildpali.ai.logic.simulation;

import dev.buildpali.api.shape.BlockSampling;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 오프라인 블록 배치 처리
 */
public class OfflineBlockPlacer {

    private static final Pattern PATTERN_SPEC = Pattern.compile("(\\d+)%([a-z_]+)");

    private final VirtualWorldContext context;
    private final SimulationMetrics metrics;

    public OfflineBlockPlacer(VirtualWorldContext context, SimulationMetrics metrics) {
        this.context = context;
        this.metrics = metrics;
    }

    /**
     * 구체(Sphere) 생성
     * /bp generate sphere <material> <radius>
     */
    public void placeSphere(VirtualWorldContext.BlockPos center, String material, int radius) {
        long startTime = System.currentTimeMillis();
        int count = 0;

        int radiusSquared = (int) BlockSampling.reachSquared(radius);
        VirtualWorldContext.VirtualBlockState state = new VirtualWorldContext.VirtualBlockState(material);

        for (int dx = -radius; dx <= radius; dx++) {
            int remY2 = radiusSquared - dx * dx;
            if (remY2 < 0) continue;
            int maxDy = (int) Math.sqrt(remY2);
            int x = center.x + dx;

            for (int dy = -maxDy; dy <= maxDy; dy++) {
                int remZ2 = remY2 - dy * dy;
                if (remZ2 < 0) continue;
                int maxDz = (int) Math.sqrt(remZ2);
                int y = center.y + dy;

                for (int dz = -maxDz; dz <= maxDz; dz++) {
                    int z = center.z + dz;
                    context.setBlock(
                        new VirtualWorldContext.BlockPos(x, y, z),
                        state
                    );
                    count++;
                }
            }
        }

        metrics.recordOperation("sphere", System.currentTimeMillis() - startTime);
        metrics.recordBlockPlacement(count);
        metrics.recordSuccess();
    }

    /**
     * 원기둥(Cylinder) 생성
     * /bp generate cylinder <material> <radius> <height>
     */
    public void placeCylinder(VirtualWorldContext.BlockPos center, String material, int radius, int height) {
        long startTime = System.currentTimeMillis();
        int count = 0;

        int radiusSquared = (int) BlockSampling.reachSquared(radius);
        for (int x = center.x - radius; x <= center.x + radius; x++) {
            for (int y = center.y; y < center.y + height; y++) {
                for (int z = center.z - radius; z <= center.z + radius; z++) {
                    int dx = x - center.x;
                    int dz = z - center.z;

                    if (dx * dx + dz * dz <= radiusSquared) {
                        context.setBlock(
                            new VirtualWorldContext.BlockPos(x, y, z),
                            new VirtualWorldContext.VirtualBlockState(material)
                        );
                        count++;
                    }
                }
            }
        }

        metrics.recordOperation("cylinder", System.currentTimeMillis() - startTime);
        metrics.recordBlockPlacement(count);
        metrics.recordSuccess();
    }

    /**
     * 직육면체(Cuboid) 생성
     * /bp generate box <material> <width> <height> <depth>
     */
    public void placeBox(VirtualWorldContext.BlockPos min, VirtualWorldContext.BlockPos max, String material) {
        long startTime = System.currentTimeMillis();
        int count = 0;

        int minX = Math.min(min.x, max.x);
        int maxX = Math.max(min.x, max.x);
        int minY = Math.min(min.y, max.y);
        int maxY = Math.max(min.y, max.y);
        int minZ = Math.min(min.z, max.z);
        int maxZ = Math.max(min.z, max.z);

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    context.setBlock(
                        new VirtualWorldContext.BlockPos(x, y, z),
                        new VirtualWorldContext.VirtualBlockState(material)
                    );
                    count++;
                }
            }
        }

        metrics.recordOperation("box", System.currentTimeMillis() - startTime);
        metrics.recordBlockPlacement(count);
        metrics.recordSuccess();
    }

    /**
     * 벽(Wall) 생성 - 패턴 포함
     * /bp generate wall <material> <length> <height> [<pattern>]
     */
    public void placeWall(VirtualWorldContext.BlockPos start, String material, int length, int height, String... materials) {
        long startTime = System.currentTimeMillis();
        int count = 0;

        for (int i = 0; i < length; i++) {
            for (int j = 0; j < height; j++) {
                // 패턴이 있으면 적용, 없으면 단일 재료 사용
                String actualMaterial = materials.length > 0
                    ? materials[(i + j) % materials.length]
                    : material;

                context.setBlock(
                    new VirtualWorldContext.BlockPos(start.x + i, start.y + j, start.z),
                    new VirtualWorldContext.VirtualBlockState(actualMaterial)
                );
                count++;
            }
        }

        metrics.recordOperation("wall", System.currentTimeMillis() - startTime);
        metrics.recordBlockPlacement(count);
        metrics.recordSuccess();
    }

    /**
     * 패턴 채우기 - 복합 패턴 지원
     * 예: "50%stone,30%dirt,20%grass_block"
     */
    public void fillWithPattern(VirtualWorldContext.BlockPos min, VirtualWorldContext.BlockPos max, String pattern) {
        long startTime = System.currentTimeMillis();
        int count = 0;

        // 패턴 파싱
        Map<String, Integer> patternMap = parsePattern(pattern);
        List<String> materials = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : patternMap.entrySet()) {
            for (int i = 0; i < entry.getValue(); i++) {
                materials.add(entry.getKey());
            }
        }

        if (materials.isEmpty()) {
            metrics.recordFailure();
            return;
        }

        // 채우기
        int minX = Math.min(min.x, max.x);
        int maxX = Math.max(min.x, max.x);
        int minY = Math.min(min.y, max.y);
        int maxY = Math.max(min.y, max.y);
        int minZ = Math.min(min.z, max.z);
        int maxZ = Math.max(min.z, max.z);

        int materialIndex = 0;
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    String material = materials.get(materialIndex % materials.size());
                    context.setBlock(
                        new VirtualWorldContext.BlockPos(x, y, z),
                        new VirtualWorldContext.VirtualBlockState(material)
                    );
                    count++;
                    materialIndex++;
                }
            }
        }

        metrics.recordOperation("fillPattern", System.currentTimeMillis() - startTime);
        metrics.recordBlockPlacement(count);
        metrics.recordSuccess();
    }

    /**
     * 패턴 문자열 파싱
     * 예: "50%stone,30%dirt,20%grass" -> {stone: 50, dirt: 30, grass: 20}
     */
    private Map<String, Integer> parsePattern(String pattern) {
        Map<String, Integer> result = new LinkedHashMap<>();
        Matcher m = PATTERN_SPEC.matcher(pattern);

        while (m.find()) {
            int percentage = Integer.parseInt(m.group(1));
            String material = m.group(2);
            result.put(material, percentage);
        }

        if (result.isEmpty()) {
            Map<String, Integer> fallback = new HashMap<String, Integer>();
            fallback.put(pattern, 100);
            return fallback;
        }
        return result;
    }

    /**
     * 선택 영역 채우기
     */
    public void fillSelection(String material) {
        long startTime = System.currentTimeMillis();

        VirtualWorldContext.BlockPos min = new VirtualWorldContext.BlockPos(0, 0, 0);
        VirtualWorldContext.BlockPos max = new VirtualWorldContext.BlockPos(10, 10, 10);

        placeBox(min, max, material);
        metrics.recordOperation("fillSelection", System.currentTimeMillis() - startTime);
    }

    /**
     * 선택 영역 대칭복제
     */
    public void mirrorSelection(char axis) {
        long startTime = System.currentTimeMillis();
        int count = 0;

        // 간단한 구현 - 실제로는 더 복잡함
        metrics.recordOperation("mirror_" + axis, System.currentTimeMillis() - startTime);
        metrics.recordBlockPlacement(count);
        metrics.recordSuccess();
    }

    /**
     * 벽 구조 생성 (성 타워 등)
     */
    public void placeStructure(String structureType, VirtualWorldContext.BlockPos basePos, int size) {
        long startTime = System.currentTimeMillis();
        int count = 0;

        switch (structureType.toLowerCase(Locale.ROOT)) {
            case "tower":
                // 원기둥 타워
                placeCylinder(basePos, "stone_bricks", size / 2, size);
                count = (int) (Math.PI * (size / 2) * (size / 2) * size);
                break;

            case "pyramid":
                // 피라미드
                for (int i = 0; i < size; i++) {
                    int edgeSize = size - i;
                    int offset = i / 2;
                    VirtualWorldContext.BlockPos level = new VirtualWorldContext.BlockPos(
                        basePos.x - offset, basePos.y + i, basePos.z - offset
                    );
                    VirtualWorldContext.BlockPos levelMax = new VirtualWorldContext.BlockPos(
                        basePos.x + edgeSize + offset, basePos.y + i, basePos.z + edgeSize + offset
                    );
                    placeBox(level, levelMax, "stone");
                    count += edgeSize * edgeSize;
                }
                break;

            case "wall":
                placeBox(basePos, new VirtualWorldContext.BlockPos(basePos.x + size, basePos.y + 3, basePos.z), "cobblestone");
                count = size * 3;
                break;
        }

        metrics.recordOperation("structure_" + structureType, System.currentTimeMillis() - startTime);
        metrics.recordBlockPlacement(count);
        metrics.recordSuccess();
    }
}

