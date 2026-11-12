package dev.buildpali.api.world;

import java.util.List;

/**
 * 실행 중인 마인크래프트 게임 환경 및 런타임 블록 레지스트리 질의 인터페이스.
 *
 * <p>LLM이 자신의 학습 시점(Cutoff)을 넘어 현재 게임 버전(예: 1.21.4, 1.22+ 등)과
 * 신규 추가된 블록 및 모드팩의 블록들을 실시간으로 역조사하여 활용할 수 있도록 지원합니다.</p>
 */
public interface BlockRegistryQuery {

    /**
     * 현재 실행 중인 마인크래프트 버전 (예: "1.21.4", "1.22", "1.21.1").
     */
    String getGameVersion();

    /**
     * 작업 위치의 현재 바이옴 (예: "minecraft:pale_garden", "minecraft:plains").
     */
    String getCurrentBiome();

    /**
     * 활성화된 모드 목록 (예: ["minecraft", "create", "chipped"]).
     */
    List<String> getActiveMods();

    /**
     * 런타임에 등록된 블록 중 키워드/모드/카테고리 조건에 부합하는 블록 ID 목록 검색.
     *
     * @param query 검색 키워드 (예: "pale", "resin", "copper", "wood")
     * @param modNamespace 특정 모드 네임스페이스 필터 (선택, 예: "minecraft", "create")
     * @param category 세부 카테고리 필터 (선택, 예: "stairs", "slab", "wall", "door")
     * @return 일치하는 전체 블록 ID 목록 (예: ["minecraft:pale_oak_log", "minecraft:pale_oak_planks"])
     */
    List<String> searchBlocks(String query, String modNamespace, String category);
}
