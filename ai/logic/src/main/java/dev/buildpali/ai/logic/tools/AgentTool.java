package dev.buildpali.ai.logic.tools;

import java.util.Map;

/**
 * LLM이 자율적으로 환경을 인지하고 조작하기 위해 호출하는 도구(Tool / Function) 인터페이스.
 *
 * <p>하드코딩된 규칙 없이, LLM이 스스로 판단하여 지형을 질의하고,
 * 대지를 조각하고, 원하는 양식의 건축물을 자유롭게 시공할 수 있도록 최소한의 프리미티브 도구를 제공합니다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public interface AgentTool {

    /**
     * 도구 고유 이름 (예: "query_heightmap", "sculpt_terrain", "fill_cuboid").
     */
    String name();

    /**
     * LLM이 이 도구의 용도와 언제 써야 하는지 이해하기 위한 상세 설명.
     */
    String description();

    /**
     * JSON Schema 규격의 파라미터 명세 문자열.
     */
    String parametersSchemaJson();

    /**
     * LLM이 전달한 인자(arguments)를 바탕으로 도구를 실행한다.
     *
     * @param arguments LLM이 넘겨준 파라미터 맵
     * @param context 도구 실행 환경 및 월드/지형 컨텍스트
     * @return 실행 결과 및 LLM에게 돌려줄 관찰 결과(Observation)
     */
    ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context);
}
