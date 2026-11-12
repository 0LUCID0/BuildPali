package dev.buildpali.ai.logic.agent;

import dev.buildpali.ai.logic.tools.AgentTool;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolExecutionResult;
import dev.buildpali.ai.logic.tools.ToolRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 에이전트 도구 반복 실행 루프.
 * <p>
 * LLM 호출과 도구 실행 간의 다회차 반복(ReAct/Tool Use Loop)을 조율하거나,
 * 도구 호출 목록을 직접 실행하여 생성된 명령과 실행 이력을 수집합니다.
 * </p>
 */
public class AgentToolLoop {

    /**
     * LLM 호출 인터페이스 (람다 또는 세션 서비스 주입).
     */
    public interface LlmInvoker {
        String callLlm(String prompt, List<ToolExecutionRecord> history) throws Exception;
    }

    /**
     * 개별 도구 호출 및 실행 결과 레코드.
     */
    public static final class ToolExecutionRecord {
        private final String toolName;
        private final Map<String, Object> parameters;
        private final ToolExecutionResult result;

        public ToolExecutionRecord(String toolName, Map<String, Object> parameters, ToolExecutionResult result) {
            this.toolName = toolName;
            this.parameters = parameters;
            this.result = result;
        }

        public String toolName() { return toolName; }
        public Map<String, Object> parameters() { return parameters; }
        public ToolExecutionResult result() { return result; }
    }

    /**
     * 도구 루프 실행 최종 결과.
     */
    public static final class LoopResult {
        private final List<String> commands;
        private final List<ToolExecutionRecord> history;
        private final String finalMessage;
        private final boolean completed;

        public LoopResult(List<String> commands, List<ToolExecutionRecord> history, String finalMessage, boolean completed) {
            this.commands = commands != null ? commands : Collections.<String>emptyList();
            this.history = history != null ? history : Collections.<ToolExecutionRecord>emptyList();
            this.finalMessage = finalMessage != null ? finalMessage : "";
            this.completed = completed;
        }

        public List<String> commands() { return commands; }
        public List<ToolExecutionRecord> history() { return history; }
        public String finalMessage() { return finalMessage; }
        public boolean isCompleted() { return completed; }
    }

    private static final int DEFAULT_MAX_TURNS = 8;

    private final ToolRegistry registry;
    private final int maxTurns;

    public AgentToolLoop(ToolRegistry registry) {
        this(registry, DEFAULT_MAX_TURNS);
    }

    public AgentToolLoop(ToolRegistry registry, int maxTurns) {
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
        this.maxTurns = maxTurns > 0 ? maxTurns : DEFAULT_MAX_TURNS;
    }

    public ToolRegistry getRegistry() {
        return registry;
    }

    public int getMaxTurns() {
        return maxTurns;
    }

    /**
     * 파싱된 도구 호출 목록을 즉시 순차 실행합니다.
     */
    public LoopResult executeDirect(List<ToolCallParser.ParsedToolCall> toolCalls, ToolContext context) {
        List<String> commands = new ArrayList<String>();
        List<ToolExecutionRecord> history = new ArrayList<ToolExecutionRecord>();

        if (toolCalls == null || toolCalls.isEmpty()) {
            return new LoopResult(commands, history, "No tool calls to execute", true);
        }

        for (ToolCallParser.ParsedToolCall call : toolCalls) {
            AgentTool tool = registry.get(call.toolName);
            if (tool == null) {
                ToolExecutionResult err = ToolExecutionResult.failure("Unknown tool: " + call.toolName);
                history.add(new ToolExecutionRecord(call.toolName, call.parameters, err));
                continue;
            }
            ToolExecutionResult res = tool.execute(call.parameters, context);
            history.add(new ToolExecutionRecord(call.toolName, call.parameters, res));
            if (res.isSuccess()) {
                commands.addAll(res.getGeneratedCommands());
                syncCommandsToContext(context, commands);
            }
        }
        return new LoopResult(commands, history, "Executed " + history.size() + " tool calls", true);
    }

    /**
     * LLM과의 대화형 도구 루프를 실행합니다.
     */
    public LoopResult run(String userPrompt, ToolContext context, LlmInvoker invoker) throws Exception {
        Objects.requireNonNull(invoker, "invoker must not be null");
        List<String> allCommands = new ArrayList<String>();
        List<ToolExecutionRecord> allHistory = new ArrayList<ToolExecutionRecord>();
        String currentPrompt = userPrompt;
        String lastMessage = "";

        for (int turn = 0; turn < maxTurns; turn++) {
            String llmResponse = invoker.callLlm(currentPrompt, allHistory);
            lastMessage = llmResponse;
            List<ToolCallParser.ParsedToolCall> calls = ToolCallParser.parseToolCalls(llmResponse);
            if (calls.isEmpty()) {
                return new LoopResult(allCommands, allHistory, lastMessage, true);
            }

            StringBuilder observationBuilder = new StringBuilder();
            observationBuilder.append("Tool Execution Results:\n");
            for (ToolCallParser.ParsedToolCall call : calls) {
                AgentTool tool = registry.get(call.toolName);
                if (tool == null) {
                    ToolExecutionResult err = ToolExecutionResult.failure("Unknown tool: " + call.toolName);
                    allHistory.add(new ToolExecutionRecord(call.toolName, call.parameters, err));
                    observationBuilder.append("- ").append(call.toolName).append(": FAILED (Unknown tool)\n");
                    continue;
                }
                ToolExecutionResult res = tool.execute(call.parameters, context);
                allHistory.add(new ToolExecutionRecord(call.toolName, call.parameters, res));
                if (res.isSuccess()) {
                    allCommands.addAll(res.getGeneratedCommands());
                    syncCommandsToContext(context, allCommands);
                    observationBuilder.append("- ").append(call.toolName).append(": SUCCESS. Output: ")
                            .append(res.getOutput()).append("\n");
                } else {
                    observationBuilder.append("- ").append(call.toolName).append(": FAILED. Error: ")
                            .append(res.getOutput()).append("\n");
                }
            }
            currentPrompt = observationBuilder.toString();
        }

        return new LoopResult(allCommands, allHistory, lastMessage, false);
    }

    private static void syncCommandsToContext(ToolContext context, List<String> commands) {
        if (context != null) {
            context.setProperty("commands", new ArrayList<String>(commands));
        }
    }
}
