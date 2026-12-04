package dev.buildpali.ai.logic.tools;

import dev.buildpali.api.world.TexturePaletteQuery;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Pins the gradient tool producing ordered block steps between two materials from the texture palette. */
public class TextureToolsTest {

    @Test
    public void testGradientTool() {
        ToolRegistry registry = ToolRegistry.createDefault();
        AgentTool gradientTool = registry.get("generate_gradient");

        assertNotNull(gradientTool, "generate_gradient must be registered");

        TexturePaletteQuery mockQuery = new TexturePaletteQuery() {
            @Override
            public List<String> findSimilarBlocks(String blockId, String mode, int limit) {
                return Collections.emptyList();
            }

            @Override
            public List<String> generateGradient(String fromBlock, String toBlock, int steps) {
                return Arrays.asList(
                        "minecraft:obsidian",
                        "minecraft:deepslate",
                        "minecraft:tuff",
                        "minecraft:stone",
                        "minecraft:calcite"
                );
            }
        };

        ToolContext context = new ToolContext(0, 64, 0, 64);
        context.setTextureQuery(mockQuery);

        // generate_gradient 도구 검증
        Map<String, Object> gradArgs = new HashMap<>();
        gradArgs.put("fromBlock", "minecraft:obsidian");
        gradArgs.put("toBlock", "minecraft:calcite");
        gradArgs.put("steps", 5);
        ToolExecutionResult gradResult = gradientTool.execute(gradArgs, context);
        assertTrue(gradResult.isSuccess());
        assertTrue(gradResult.getOutput().contains("Step 1: minecraft:obsidian"), "Must contain starting step");
        assertTrue(gradResult.getOutput().contains("Step 5: minecraft:calcite"), "Must contain ending step");
        assertTrue(gradResult.getOutput().contains("minecraft:deepslate"), "Must contain intermediate transition block");
    }
}
