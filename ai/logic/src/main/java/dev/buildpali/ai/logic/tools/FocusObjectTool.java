package dev.buildpali.ai.logic.tools;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 특정 월드 오브젝트를 타겟팅하여 현재 작업 컨텍스트(BBox/피벗)로 바인딩하는 도구.
 */
public class FocusObjectTool implements AgentTool {

    @Override
    public String name() {
        return "focus_object";
    }

    @Override
    public String description() {
        return "스캔된 특정 오브젝트 ID를 선택하여 활성 작업 대상으로 지정합니다.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{"
                + "\"type\":\"object\","
                + "\"properties\":{"
                + "  \"objectId\":{\"type\":\"string\",\"description\":\"선택할 오브젝트의 ID (예: '1', 'obj_tower')\"}"
                + "},"
                + "\"required\":[\"objectId\"]"
                + "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        if (arguments == null || !arguments.containsKey("objectId")) {
            return new ToolExecutionResult(false, "선택할 objectId가 누락되었습니다.", Collections.emptyList());
        }

        String objectId = String.valueOf(arguments.get("objectId")).trim();
        String cmd = "bp object select " + objectId;
        List<String> commands = Collections.singletonList(cmd);

        return new ToolExecutionResult(
                true,
                "오브젝트 '" + objectId + "'을(를) 활성 작업 대상으로 선택했습니다.",
                commands
        );
    }
}
