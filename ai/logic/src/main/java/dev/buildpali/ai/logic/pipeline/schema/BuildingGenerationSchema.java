package dev.buildpali.ai.logic.pipeline.schema;

import java.util.Set;

/**
 * 현재 모드/월드 컨텍스트를 바탕으로 거대 건축물을 생성하는 모델 계약.
 *
 * <p>이 인터페이스는 occupancy-first, hierarchy-aware 생성 흐름을 전제로 한다.</p>
 */
public interface BuildingGenerationSchema {

    /** 고유 ID (CLI/등록 키). 예: "building-generation". */
    String id();

    /** 사람이 읽는 이름. */
    String displayName();

    /** 스키마/모델 버전. */
    String version();

    /** 모델 메타데이터. */
    BuildingGenerationModel model();

    /** 이 스키마가 지원하는 상위 역할(role) 집합. */
    Set<String> supportedRoles();

    /** 이 스키마가 지원하는 재질군(material family) 집합. */
    Set<String> supportedFamilies();

    /** 이 스키마가 지원하는 세부 유형(subtype) 집합. */
    Set<String> supportedSubtypes();

    /**
     * 입력 요청을 바탕으로 건축 생성 결과를 산출한다.
     */
    BuildingGenerationResponse generate(BuildingGenerationRequest request);
}

