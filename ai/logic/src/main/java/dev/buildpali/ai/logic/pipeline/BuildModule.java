package dev.buildpali.ai.logic.pipeline;
import java.util.List;


import java.util.Collections;
import java.util.Set;

/**
 * 한 가지 건축 작업(예: 도로 배치, 건물 외벽)을 담당하는 모듈.
 */
public interface BuildModule {

    /** 고유 ID (CLI/등록 키). 예: "road", "building". */
    String id();

    /** 사람이 읽는 이름. */
    String displayName();

    /** 짧은 한국어 설명. */
    default String description() { return ""; }

    /** 이 모듈이 입력으로 기대하는 아티팩트 키 집합. */
    default Set<String> requiredArtifacts() { return Collections.emptySet(); }

    /** 이 모듈이 산출하는 아티팩트 키 집합. */
    default Set<String> producedArtifacts() { return Collections.emptySet(); }

    /** LLM에 전달할 system 프롬프트. */
    String buildSystemPrompt(BuildContext ctx);

    /** LLM에 전달할 user 프롬프트(목표 + 현재 컨텍스트 요약). */
    String buildUserPrompt(BuildContext ctx);

    /**
     * LLM 응답을 파싱해 모듈 결과 생성.
     * @param rawResponse        LLM 원문
     * @param extractedCommands  플랫폼 어댑터가 사전 추출한 /bp 명령(없으면 빈 리스트)
     * @param ctx                실행 컨텍스트
     */
    ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx);
}

