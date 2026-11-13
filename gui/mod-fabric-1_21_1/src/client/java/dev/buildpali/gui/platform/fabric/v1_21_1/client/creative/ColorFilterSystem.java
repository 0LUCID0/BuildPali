package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import dev.buildpali.core.logic.edit.Oklab;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;

/**
 * 색상 및 재질 동적 필터링 시스템
 *
 * 기능 1: Color & Material Picker
 * - 스포이드로 색상 선택
 * - 유사도 순으로 블록 정렬 및 추천
 */
public class ColorFilterSystem {

    private static final Map<Block, BlockColorData> colorCache = new HashMap<>();

    public static class BlockColorData {
        public final int red;
        public final int green;
        public final int blue;
        public final MaterialType material;

        public BlockColorData(int red, int green, int blue, MaterialType material) {
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.material = material;
        }

        public int rgb() {
            return (red << 16) | (green << 8) | blue;
        }

        /**
         * 색상 유사도 (0.0 ~ 1.0, 1.0이 가장 유사). 서버가 블록을 고를 때와 같은 거리
         * (Oklab.pickDistanceSq)로 재며, 100 이상 떨어지면 0입니다.
         */
        public double getSimilarity(BlockColorData other) {
            if (other == null) return 0.0;
            double distance = Math.sqrt(Oklab.pickDistanceSq(Oklab.fromRgbCached(rgb()), Oklab.fromRgbCached(other.rgb())));
            return Math.max(0.0, 1.0 - distance / 100.0);
        }
    }

    public enum MaterialType {
        WOOD, STONE, METAL, GLASS, WOOL, CONCRETE, TERRACOTTA,
        DIRT, SAND, ORGANIC, OTHER
    }

    /**
     * 블록의 색상 데이터 가져오기 (캐시 사용)
     */
    public static BlockColorData getBlockColor(Block block) {
        return colorCache.computeIfAbsent(block, ColorFilterSystem::analyzeBlockColor);
    }

    /**
     * 블록 색상 분석 (휴리스틱 기반)
     */
    private static BlockColorData analyzeBlockColor(Block block) {
        String id = Registries.BLOCK.getId(block).getPath();

        // 재질 판단
        MaterialType material = determineMaterial(id);

        // the texture's own colour when the resource pack has one; the name only as a fallback
        int tex = BlockTextureColors.color(block);
        int[] rgb = tex >= 0 ? new int[]{(tex >> 16) & 0xFF, (tex >> 8) & 0xFF, tex & 0xFF} : determineColorFromName(id);

        return new BlockColorData(rgb[0], rgb[1], rgb[2], material);
    }

    /**
     * 재질 판단
     */
    private static MaterialType determineMaterial(String id) {
        if (id.contains("wood") || id.contains("log") || id.contains("planks")) return MaterialType.WOOD;
        if (id.contains("stone") || id.contains("brick") || id.contains("cobble")) return MaterialType.STONE;
        if (id.contains("iron") || id.contains("gold") || id.contains("copper")) return MaterialType.METAL;
        if (id.contains("glass")) return MaterialType.GLASS;
        if (id.contains("wool")) return MaterialType.WOOL;
        if (id.contains("concrete")) return MaterialType.CONCRETE;
        if (id.contains("terracotta")) return MaterialType.TERRACOTTA;
        if (id.contains("dirt") || id.contains("grass")) return MaterialType.DIRT;
        if (id.contains("sand") || id.contains("gravel")) return MaterialType.SAND;
        if (id.contains("leaves") || id.contains("plant")) return MaterialType.ORGANIC;
        return MaterialType.OTHER;
    }

    /**
     * 이름으로부터 색상 추정
     */
    private static int[] determineColorFromName(String id) {
        // 색상 키워드 맵핑
        if (id.contains("white")) return new int[]{240, 240, 240};
        if (id.contains("orange")) return new int[]{240, 140, 70};
        if (id.contains("magenta")) return new int[]{190, 80, 190};
        if (id.contains("light_blue")) return new int[]{100, 180, 240};
        if (id.contains("yellow")) return new int[]{240, 220, 50};
        if (id.contains("lime")) return new int[]{120, 220, 50};
        if (id.contains("pink")) return new int[]{240, 160, 180};
        if (id.contains("gray")) return new int[]{80, 80, 80};
        if (id.contains("light_gray")) return new int[]{160, 160, 160};
        if (id.contains("cyan")) return new int[]{50, 160, 180};
        if (id.contains("purple")) return new int[]{130, 60, 200};
        if (id.contains("blue")) return new int[]{50, 80, 200};
        if (id.contains("brown")) return new int[]{130, 80, 50};
        if (id.contains("green")) return new int[]{90, 120, 40};
        if (id.contains("red")) return new int[]{180, 50, 50};
        if (id.contains("black")) return new int[]{30, 30, 30};

        // 재질별 기본 색상
        if (id.contains("stone")) return new int[]{128, 128, 128};
        if (id.contains("wood") || id.contains("oak")) return new int[]{160, 130, 90};
        if (id.contains("spruce")) return new int[]{100, 70, 40};
        if (id.contains("birch")) return new int[]{210, 200, 160};
        if (id.contains("jungle")) return new int[]{150, 110, 70};
        if (id.contains("acacia")) return new int[]{170, 90, 50};
        if (id.contains("dark_oak")) return new int[]{70, 50, 30};
        if (id.contains("grass")) return new int[]{100, 160, 70};
        if (id.contains("dirt")) return new int[]{130, 90, 60};
        if (id.contains("sand")) return new int[]{220, 210, 160};

        // 기본값 (중립 회색)
        return new int[]{128, 128, 128};
    }

    /**
     * 특정 색상과 유사한 블록들을 정렬하여 반환
     */
    public static List<Block> getSortedBlocksByColor(int red, int green, int blue, MaterialType filterMaterial) {
        BlockColorData targetColor = new BlockColorData(red, green, blue, filterMaterial);

        return Registries.BLOCK.stream()
            .filter(block -> {
                // 공기, 기술 블록 제외
                String id = Registries.BLOCK.getId(block).getPath();
                if (id.equals("air") || id.equals("cave_air") || id.equals("void_air")) return false;

                // 재질 필터링
                if (filterMaterial != null) {
                    BlockColorData data = getBlockColor(block);
                    if (data.material != filterMaterial) return false;
                }

                return true;
            })
            .sorted((b1, b2) -> {
                BlockColorData c1 = getBlockColor(b1);
                BlockColorData c2 = getBlockColor(b2);

                double sim1 = targetColor.getSimilarity(c1);
                double sim2 = targetColor.getSimilarity(c2);

                return Double.compare(sim2, sim1); // 내림차순
            })
            .limit(100) // 상위 100개만
            .collect(Collectors.toList());
    }

    /**
     * 캐시 초기화
     */
    public static void clearCache() {
        colorCache.clear();
    }
}

