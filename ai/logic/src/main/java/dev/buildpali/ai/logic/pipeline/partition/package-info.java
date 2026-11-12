/**
 * 대형 공간에 대한 계층적 공간 분할 및 구역별 독립 에이전트 파이프라인.
 *
 * <p>대규모 정착지/도시 공간을 수학적으로 독립된 섹터(SpatialSector)로 분할하고,
 * 각 섹터마다 컨텍스트가 격리된 LLM 에이전트 루프를 실행하여 토큰 한계와 환각 없이
 * 무한한 크기의 건축 공간을 계층적으로 시공합니다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
package dev.buildpali.ai.logic.pipeline.partition;
