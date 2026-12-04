package dev.buildpali.ai.logic.agent;

import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Pins the agent tool loop: direct tool calls emit commands with an honest audit, multi-turn loops stop, doors place in pairs. */
@DisplayName("AgentToolLoop Execution Tests")
class AgentToolLoopTest {

    @Test
    @DisplayName("Direct tool call execution generates commands and records honest audit")
    void testDirectExecution() {
        ToolRegistry registry = ToolRegistry.createDefault();
        AgentToolLoop loop = new AgentToolLoop(registry);
        ToolContext ctx = new ToolContext(100, 64, 200, 64);

        Map<String, Object> fillParams = new HashMap<>();
        fillParams.put("x1", 100);
        fillParams.put("y1", 64);
        fillParams.put("z1", 200);
        fillParams.put("x2", 105);
        fillParams.put("y2", 70);
        fillParams.put("z2", 205);
        fillParams.put("block", "stone_bricks");

        List<ToolCallParser.ParsedToolCall> calls = Collections.singletonList(
                new ToolCallParser.ParsedToolCall("fill_cuboid", fillParams)
        );

        AgentToolLoop.LoopResult result = loop.executeDirect(calls, ctx);

        assertTrue(result.isCompleted());
        assertFalse(result.commands().isEmpty());
        assertTrue(result.commands().get(0).contains("fill"));
        assertEquals(1, result.history().size());
        assertTrue(result.history().get(0).result().isSuccess());
    }

    @Test
    @DisplayName("Multi-turn ReAct loop calls LLM and iterates until termination")
    void testMultiTurnLoop() throws Exception {
        ToolRegistry registry = ToolRegistry.createDefault();
        AgentToolLoop loop = new AgentToolLoop(registry, 3);
        ToolContext ctx = new ToolContext(0, 64, 0, 64);

        final int[] turnCount = new int[]{0};
        AgentToolLoop.LlmInvoker invoker = (prompt, history) -> {
            turnCount[0]++;
            if (turnCount[0] == 1) {
                return "```json\n" +
                        "{\n" +
                        "  \"tool\": \"query_environment\",\n" +
                        "  \"parameters\": { \"radius\": 10 }\n" +
                        "}\n" +
                        "```";
            } else {
                return "Environment inspected. Finished.";
            }
        };

        AgentToolLoop.LoopResult result = loop.run("Inspect surroundings", ctx, invoker);

        assertTrue(result.isCompleted());
        assertEquals(2, turnCount[0]);
        assertEquals(1, result.history().size());
        assertEquals("query_environment", result.history().get(0).toolName());
        assertTrue(result.finalMessage().contains("Finished"));
    }

    @Test
    @DisplayName("PlaceBlocksTool generates valid setblock commands with door pairing")
    void testPlaceBlocksDoorPairing() {
        ToolRegistry registry = ToolRegistry.createDefault();
        AgentToolLoop loop = new AgentToolLoop(registry);
        ToolContext ctx = new ToolContext(100, 64, 200, 64);

        Map<String, Object> doorBlock = new HashMap<>();
        doorBlock.put("x", 100);
        doorBlock.put("y", 64);
        doorBlock.put("z", 200);
        doorBlock.put("blockId", "minecraft:oak_door");

        Map<String, Object> lanternBlock = new HashMap<>();
        lanternBlock.put("x", 102);
        lanternBlock.put("y", 66);
        lanternBlock.put("z", 200);
        lanternBlock.put("blockId", "minecraft:lantern");
        lanternBlock.put("state", "hanging=true");

        Map<String, Object> params = new HashMap<>();
        params.put("blocks", Arrays.asList(doorBlock, lanternBlock));

        List<ToolCallParser.ParsedToolCall> calls = Collections.singletonList(
                new ToolCallParser.ParsedToolCall("place_blocks", params)
        );

        AgentToolLoop.LoopResult result = loop.executeDirect(calls, ctx);
        assertTrue(result.isCompleted());
        assertEquals(3, result.commands().size());
        assertEquals("setblock 100 64 200 minecraft:oak_door[half=lower]", result.commands().get(0));
        assertEquals("setblock 100 65 200 minecraft:oak_door[half=upper]", result.commands().get(1));
        assertEquals("setblock 102 66 200 minecraft:lantern[hanging=true]", result.commands().get(2));
    }
}
