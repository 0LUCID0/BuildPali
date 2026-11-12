package dev.buildpali.api.world;

import java.util.List;

/**
 * 블록의 Oklab 색상 및 표면 질감(Texture Similarity, Gradient Ladder) 질의 인터페이스.
 *
 * <p>LLM이 텍스트로 보지 못하는 실제 마인크래프트 텍스처 픽셀의 색상과 질감(거칠기, 대비, 반복 패턴)을
 * 수학적으로 분석하여 최적의 블록 추천 및 자연스러운 그라디언트 사다리를 산출합니다.</p>
 */
public interface TexturePaletteQuery {

    /**
     * 기준 블록과 색상(LOOK) 또는 표면 질감(TEXTURE)이 가장 유사한 블록 ID 목록 검색.
     *
     * @param blockId 기준 블록 ID (예: "minecraft:spruce_planks", "minecraft:stone_bricks")
     * @param mode "look" (색상+질감 일치) 또는 "texture" (질감 패턴만 일치, 색상 무관)
     * @param limit 최대 추천 개수
     * @return 추천 블록 ID 목록
     */
    List<String> findSimilarBlocks(String blockId, String mode, int limit);

    /**
     * 두 블록 사이를 자연스럽게 이어주는 수학적 최적 그라디언트 블록 사다리(Gradient Ladder) 생성.
     *
     * @param fromBlock 시작 블록 ID (예: "minecraft:obsidian")
     * @param toBlock 끝 블록 ID (예: "minecraft:calcite")
     * @param steps 단계 수
     * @return 그라디언트 순서대로 정렬된 블록 ID 목록
     */
    List<String> generateGradient(String fromBlock, String toBlock, int steps);
}
