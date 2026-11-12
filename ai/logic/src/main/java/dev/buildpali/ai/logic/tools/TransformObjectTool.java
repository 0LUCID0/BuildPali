package dev.buildpali.ai.logic.tools;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 선택된 월드 오브젝트의 변형(이동, 회전, 뒤집기)을 수행하는 도구.
 */
public class TransformObjectTool implements AgentTool {

    @Override
    public String name() {
        return "transform_object";
    }

    @Override
    public String description() {
        return "선택된 오브젝트를 특정 축/오프셋으로 이동(move), 회전(rotate: 90, 180, 270), 또는 뒤집기(flip: x, y, z) 변형합니다.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{"
                + "\"type\":\"object\","
                + "\"properties\":{"
                + "  \"action\":{\"type\":\"string\",\"enum\":[\"move\",\"rotate\",\"flip\"],\"description\":\"변형 유형\"},"
                + "  \"value\":{\"type\":\"string\",\"description\":\"변형 매개변수 (move: dx dy dz, rotate: 90/180/270, flip: x/y/z)\"}"
                + "},"
                + "\"required\":[\"action\",\"value\"]"
                + "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        if (arguments == null || !arguments.containsKey("action") || !arguments.containsKey("value")) {
            return new ToolExecutionResult(false, "action과 value 파라미터가 필수입니다.", Collections.emptyList());
        }

        String action = String.valueOf(arguments.get("action")).toLowerCase().trim();
        String val = String.valueOf(arguments.get("value")).trim();

        String cmd = "bp object " + action + " " + val;
        List<String> commands = Collections.singletonList(cmd);

        return new ToolExecutionResult(
                true,
                "오브젝트 변형 명령을 실행했습니다: " + action + " " + val,
                commands
        );
    }
}
