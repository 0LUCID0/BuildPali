package dev.buildpali.ai.logic.pipeline;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 모듈 간 전달되는 산출물(예: RoadNetwork, PlotLayout).
 *
 * <p>현재 구현은 단순 키-값 맵으로 충분하며, 향후 강타입 서브클래스로 확장 가능하다.
 */
public class ModuleArtifact {
    private final String type;
    private final Map<String, Object> data;

    public ModuleArtifact(String type, Map<String, Object> data) {
        this.type = type == null ? "unknown" : type;
        this.data = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
    }

    public String type() { return type; }

    public Map<String, Object> data() { return Collections.unmodifiableMap(data); }

    /** LLM 컨텍스트에 주입하기 위한 짧은 요약. */
    public String summary() {
        StringBuilder sb = new StringBuilder(type).append("{");
        boolean first = true;
        for (Map.Entry<String, Object> e : data.entrySet()) {
            if (!first) sb.append(", ");
            sb.append(e.getKey()).append("=").append(String.valueOf(e.getValue()));
            first = false;
        }
        return sb.append("}").toString();
    }

    @Override
    public String toString() { return summary(); }
}

