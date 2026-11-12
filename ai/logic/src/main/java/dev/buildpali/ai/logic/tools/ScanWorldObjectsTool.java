package dev.buildpali.ai.logic.tools;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 주변 월드의 복셀 클러스터를 3D 물리/의미론적 오브젝트로 스캔 및 인지하는 도구 (L5 객체 엔티티 계층).
 */
public class ScanWorldObjectsTool implements AgentTool {

    @Override
    public String name() {
        return "scan_world_objects";
    }

    @Override
    public String description() {
        return "주변 반경 내의 물리적/의미론적 복셀 오브젝트들을 스캔하여 ID, 유형, 크기 및 바운딩 박스를 반환합니다.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{"
                + "\"type\":\"object\","
                + "\"properties\":{"
                + "  \"radius\":{\"type\":\"integer\",\"description\":\"스캔 반경 (기본값: 32)\",\"default\":32}"
                + "},"
                + "\"required\":[]"
                + "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        int radius = 32;
        if (arguments != null && arguments.containsKey("radius")) {
            Object r = arguments.get("radius");
            if (r instanceof Number) {
                radius = ((Number) r).intValue();
            }
        }

        // bp object scan 커맨드 생성
        String cmd = "bp object scan " + radius;
        List<String> commands = Collections.singletonList(cmd);

        return new ToolExecutionResult(
                true,
                "주변 " + radius + "블록 반경 내 오브젝트 스캔을 요청했습니다. 스캔 완료 후 오브젝트 목록이 갱신됩니다.",
                commands
        );
    }
}
