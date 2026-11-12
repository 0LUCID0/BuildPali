package dev.buildpali.ai.logic.tools;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 도구 실행 결과 객체.
 *
 * <p>LLM에게 피드백으로 반환될 관찰 텍스트(Observation)와
 * 실제 월드에 반영할 BuildPali 명령 목록을 보관합니다.</p>
 */
public final class ToolExecutionResult {

    private final boolean success;
    private final String output;
    private final List<String> generatedCommands;

    public ToolExecutionResult(boolean success, String output, List<String> generatedCommands) {
        this.success = success;
        this.output = output == null ? "" : output;
        this.generatedCommands = generatedCommands == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(generatedCommands));
    }

    public static ToolExecutionResult success(String output) {
        return new ToolExecutionResult(true, output, Collections.<String>emptyList());
    }

    public static ToolExecutionResult success(String output, List<String> commands) {
        return new ToolExecutionResult(true, output, commands);
    }

    public static ToolExecutionResult failure(String errorMessage) {
        return new ToolExecutionResult(false, errorMessage, Collections.<String>emptyList());
    }

    public boolean isSuccess() {
        return success;
    }

    public String getOutput() {
        return output;
    }

    public List<String> getGeneratedCommands() {
        return generatedCommands;
    }
}
