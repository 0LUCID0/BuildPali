package dev.buildpali.ai.logic.tools;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 선택된 월드 오브젝트를 지정한 위치나 오프셋으로 복제(Clone) 배치하는 도구.
 */
public class CloneObjectTool implements AgentTool {

    @Override
    public String name() {
        return "clone_object";
    }

    @Override
    public String description() {
        return "현재 선택된 오브젝트를 원본 보존 상태로 새로운 위치(오프셋 dx dy dz)에 복제 배치합니다.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{"
                + "\"type\":\"object\","
                + "\"properties\":{"
                + "  \"offset\":{\"type\":\"string\",\"description\":\"복제 배치할 상대 오프셋 (예: '10 0 0')\"}"
                + "},"
                + "\"required\":[\"offset\"]"
                + "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        String offset = "0 0 0";
        if (arguments != null && arguments.containsKey("offset")) {
            offset = String.valueOf(arguments.get("offset")).trim();
        }

        String cmd = "bp object move -copy " + offset;
        List<String> commands = Collections.singletonList(cmd);

        return new ToolExecutionResult(
                true,
                "오브젝트 복제 배치 명령을 생성했습니다: offset " + offset,
                commands
        );
    }
}
