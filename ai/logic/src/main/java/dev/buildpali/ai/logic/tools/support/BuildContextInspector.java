package dev.buildpali.ai.logic.tools.support;

import dev.buildpali.ai.logic.analysis.BlockVariantDeriver;
import dev.buildpali.ai.logic.simulation.VirtualVoxelWorld;
import dev.buildpali.ai.logic.tools.ToolContext;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 도구 실행 컨텍스트에 누적된 실제 빌드 명령을 시뮬레이션하여 재질·경계를 추론하는 헬퍼.
 * <p>
 * 하드코딩 0 원칙: 호출자가 재질이나 범위를 생략했을 때 고정 기본값(예: stone_bricks, 8x8)을 쓰지 않고,
 * 지금까지 실제로 생성된 구조물에서만 값을 유도합니다. 유도할 근거가 없으면 {@code null}을 반환하여
 * 도구가 명확한 실패 메시지를 LLM에 돌려주도록 합니다.
 * </p>
 */
public final class BuildContextInspector {

    private BuildContextInspector() {}

    /** 컨텍스트 누적 명령을 가상 복셀 월드에 재생합니다. 명령이 없으면 빈 월드를 반환합니다. */
    public static VirtualVoxelWorld simulate(ToolContext context) {
        VirtualVoxelWorld world = new VirtualVoxelWorld();
        if (context == null) return world;
        List<String> commands = context.getCommands();
        if (commands != null && !commands.isEmpty()) {
            world.executeCommands(commands);
        }
        return world;
    }

    /**
     * 현재 구조물에서 가장 많이 쓰인 완전 블록(형태 변형·투명 개구부 제외) 재질을 반환합니다.
     */
    public static String dominantStructuralMaterial(ToolContext context) {
        VirtualVoxelWorld world = simulate(context);
        Map<String, Integer> counts = new HashMap<String, Integer>();
        for (String id : world.getRawVoxels().values()) {
            if (id == null || BlockVariantDeriver.isShapedVariant(id) || isTransparent(id)) continue;
            String base = BlockVariantDeriver.baseId(id);
            if (base == null) continue;
            Integer c = counts.get(base);
            counts.put(base, c == null ? 1 : c + 1);
        }
        String best = null;
        int bestCount = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > bestCount || (e.getValue() == bestCount && best != null && e.getKey().compareTo(best) < 0)) {
                best = e.getKey();
                bestCount = e.getValue();
            }
        }
        return best;
    }

    /**
     * 명시 인자 → 현재 구조물 주재료에서 형태 유도 순으로 재질을 결정합니다.
     *
     * @return 결정된 블록 ID 또는 근거가 없으면 {@code null}
     */
    public static String resolveMaterial(Map<String, Object> arguments, String key,
                                         BlockVariantDeriver.Shape shape, ToolContext context) {
        String explicit = explicitString(arguments, key);
        if (explicit != null) {
            return explicit.contains(":") ? explicit : "minecraft:" + explicit;
        }
        String dominant = dominantStructuralMaterial(context);
        if (dominant == null) return null;
        String derived = BlockVariantDeriver.derive(dominant, shape);
        return verifyAgainstRegistry(derived, context);
    }

    /** 기록된 구조물 경계 → 누적 명령의 실제 AABB 순으로 경계를 추론합니다. */
    public static ToolContext.StructureBounds inferBounds(ToolContext context) {
        if (context == null) return null;
        ToolContext.StructureBounds recorded = context.getStructureBounds();
        if (recorded != null) return recorded;
        VirtualVoxelWorld world = simulate(context);
        if (world.countNonAir() == 0) return null;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (String key : world.getRawVoxels().keySet()) {
            String[] p = key.split(",");
            int x = Integer.parseInt(p[0]);
            int y = Integer.parseInt(p[1]);
            int z = Integer.parseInt(p[2]);
            minX = Math.min(minX, x); minY = Math.min(minY, y); minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x); maxY = Math.max(maxY, y); maxZ = Math.max(maxZ, z);
        }
        return new ToolContext.StructureBounds(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static String explicitString(Map<String, Object> arguments, String key) {
        if (arguments == null || key == null) return null;
        Object v = arguments.get(key);
        if (v == null) return null;
        String s = v.toString().trim();
        return s.isEmpty() ? null : s;
    }

    /** 런타임 레지스트리가 연결되어 있으면 유도된 ID의 실제 존재 여부를 확인합니다. */
    private static String verifyAgainstRegistry(String blockId, ToolContext context) {
        if (blockId == null) return null;
        if (context == null || context.getRegistryQuery() == null) return blockId;
        try {
            String ns = BlockVariantDeriver.namespace(blockId);
            List<String> found = context.getRegistryQuery().searchBlocks(BlockVariantDeriver.path(blockId), ns, null);
            if (found == null) return blockId;
            for (String f : found) {
                if (blockId.equalsIgnoreCase(BlockVariantDeriver.baseId(f))) return blockId;
            }
            return null;
        } catch (RuntimeException e) {
            return blockId;
        }
    }

    static boolean isTransparent(String blockId) {
        String p = BlockVariantDeriver.path(blockId).toLowerCase(Locale.ROOT);
        return p.contains("glass") || p.endsWith("_bars") || "air".equals(p);
    }
}
