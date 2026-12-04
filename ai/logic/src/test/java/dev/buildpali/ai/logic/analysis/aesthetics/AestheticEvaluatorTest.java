package dev.buildpali.ai.logic.analysis.aesthetics;

import dev.buildpali.ai.logic.agent.AgentToolLoop;
import dev.buildpali.ai.logic.agent.ToolCallParser;
import dev.buildpali.ai.logic.tools.AgentTool;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolExecutionResult;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;

/** Pins aesthetic scores: tiny builds not rated, flat boxes low, articulated builds high, noise penalised, metrics skippable. */
@DisplayName("AestheticEvaluator & EvaluateAestheticsTool Tests")
class AestheticEvaluatorTest {

    private static void putBox(Map<String, String> v, int x0, int y0, int z0, int x1, int y1, int z1, String id, boolean hollow) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    boolean shell = x == x0 || x == x1 || y == y0 || y == y1 || z == z0 || z == z1;
                    if (!hollow || shell) {
                        v.put(x + "," + y + "," + z, id);
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("Empty or tiny voxel sets are reported as not evaluable")
    void testNotEvaluableForTinyBuilds() {
        AestheticEvaluator evaluator = new AestheticEvaluator();
        AestheticReport empty = evaluator.evaluate(Collections.<String, String>emptyMap());
        assertFalse(empty.isEvaluated());

        Map<String, String> tiny = new HashMap<String, String>();
        tiny.put("0,64,0", "minecraft:calcite");
        tiny.put("1,64,0", "minecraft:calcite");
        AestheticReport tinyReport = evaluator.evaluate(tiny);
        assertFalse(tinyReport.isEvaluated());
    }

    @Test
    @DisplayName("Monolithic flat cube scores poorly and surfaces clear aesthetic issues")
    void testFlatUniformBoxScoresLow() {
        Map<String, String> voxels = new HashMap<String, String>();
        putBox(voxels, 0, 64, 0, 10, 72, 10, "minecraft:stone", true);

        AestheticReport report = new AestheticEvaluator().evaluate(voxels);
        assertTrue(report.isEvaluated());
        assertFalse(report.meetsTarget(), "Featureless flat box must fail aesthetic target: " + report.overallScore());
        assertEquals(0, report.metric(AestheticMetric.FACADE_DEPTH).score());
        assertEquals(0, report.metric(AestheticMetric.SILHOUETTE).score());
        assertEquals(0, report.metric(AestheticMetric.DETAIL_DENSITY).score());
        assertFalse(report.issues().isEmpty());
        assertTrue(report.toAgentFeedback().contains("NEEDS REVISION"));
    }

    @Test
    @DisplayName("Articulated multi-material build with depth, openings, roof taper, and shaped trim scores high")
    void testWellArticulatedBuildPassesTarget() {
        Map<String, String> v = new HashMap<String, String>();
        // Plinth base (y=64..65)
        putBox(v, 0, 64, 0, 12, 65, 12, "minecraft:deepslate_bricks", false);
        // Main walls (y=66..71), hollowed interior
        for (int y = 66; y <= 71; y++) {
            for (int x = 0; x <= 12; x++) {
                for (int z = 0; z <= 12; z++) {
                    if (x == 0 || x == 12 || z == 0 || z == 12) {
                        v.put(x + "," + y + "," + z, "minecraft:calcite");
                    }
                }
            }
        }
        // Corner pilasters & horizontal cornice protruding 1 block (depth articulation)
        for (int y = 64; y <= 72; y++) {
            int[][] corners = {{-1, 0}, {0, -1}, {13, 0}, {12, -1}, {-1, 12}, {0, 13}, {13, 12}, {12, 13}};
            for (int[] c : corners) {
                v.put(c[0] + "," + y + "," + c[1], "minecraft:polished_deepslate");
            }
        }
        // Regular windows on all 4 facades + south door
        for (int u : new int[]{3, 6, 9}) {
            for (int y = 67; y <= 69; y++) {
                v.put(u + "," + y + ",0", "minecraft:glass_pane");
                if (!(u == 6 && y <= 68)) {
                    v.put(u + "," + y + ",12", "minecraft:glass_pane");
                }
                v.put("0," + y + "," + u, "minecraft:glass_pane");
                v.put("12," + y + "," + u, "minecraft:glass_pane");
            }
            // Window sills (shaped variant detail)
            v.put(u + ",66,-1", "minecraft:deepslate_brick_slab[type=top]");
            v.put(u + ",66,13", "minecraft:deepslate_brick_slab[type=top]");
            v.put("-1,66," + u, "minecraft:deepslate_brick_slab[type=top]");
            v.put("13,66," + u, "minecraft:deepslate_brick_slab[type=top]");
        }
        v.put("6,66,12", "minecraft:spruce_door[facing=south,half=lower]");
        v.put("6,67,12", "minecraft:spruce_door[facing=south,half=upper]");

        // Stepped pitched roof crown (y=72..76) with overhang and stair eaves
        for (int layer = 0; layer <= 4; layer++) {
            int y = 72 + layer;
            int min = -1 + layer;
            int max = 13 - layer;
            for (int x = min; x <= max; x++) {
                for (int z = min; z <= max; z++) {
                    boolean edge = x == min || x == max || z == min || z == max;
                    if (edge) {
                        v.put(x + "," + y + "," + z, layer % 2 == 0
                                ? "minecraft:oxidized_cut_copper_stairs[facing=north,half=bottom]"
                                : "minecraft:oxidized_cut_copper");
                    }
                }
            }
        }

        AestheticReport report = new AestheticEvaluator().evaluate(v);
        assertTrue(report.isEvaluated());
        assertTrue(report.meetsTarget(),
                "Articulated build must pass default aesthetic target (>=75): " + report.toAgentFeedback());
        assertTrue(report.metric(AestheticMetric.FACADE_DEPTH).score() >= 90);
        assertTrue(report.metric(AestheticMetric.SILHOUETTE).score() >= 90);
        assertTrue(report.metric(AestheticMetric.CROWN_TAPER).score() >= 90);
        assertTrue(report.metric(AestheticMetric.MATERIAL_FAMILIES).score() >= 90);
        assertTrue(report.metric(AestheticMetric.DETAIL_DENSITY).score() >= 90);
    }

    @Test
    @DisplayName("Excessive material churn and chaotic depth fragmentation are penalized (anti-Goodhart)")
    void testExcessiveNoisePenalized() {
        Map<String, String> noisy = new HashMap<String, String>();
        String[] randomBlocks = {
                "minecraft:red_terracotta", "minecraft:lime_concrete", "minecraft:gold_block",
                "minecraft:purple_wool", "minecraft:prismarine", "minecraft:amethyst_block",
                "minecraft:magma_block", "minecraft:honeycomb_block", "minecraft:emerald_block"
        };
        int idx = 0;
        for (int y = 64; y <= 70; y++) {
            for (int x = 0; x <= 10; x++) {
                for (int z = 0; z <= 10; z++) {
                    boolean shell = x == 0 || x == 10 || y == 64 || y == 70 || z == 0 || z == 10;
                    if (shell) {
                        noisy.put(x + "," + y + "," + z, randomBlocks[idx++ % randomBlocks.length]);
                    }
                }
            }
        }

        AestheticReport report = new AestheticEvaluator().evaluate(noisy);
        assertTrue(report.isEvaluated());
        assertTrue(report.metric(AestheticMetric.MATERIAL_FAMILIES).isAboveBand(),
                "9 distinct families should exceed band");
        assertTrue(report.metric(AestheticMetric.MATERIAL_FAMILIES).score() < 80);
        assertTrue(report.metric(AestheticMetric.DOMINANT_SHARE).isBelowBand(),
                "Evenly split 9 materials should lack a dominant material");
    }

    @Test
    @DisplayName("AestheticCriteria supports ignoring metrics such as CROWN_TAPER for flat-roof designs")
    void testCustomCriteriaIgnoreMetrics() {
        Map<String, String> v = new HashMap<String, String>();
        putBox(v, 0, 64, 0, 8, 69, 8, "minecraft:white_concrete", true);

        AestheticCriteria modernFlatRoof = AestheticCriteria.defaults()
                .ignore(AestheticMetric.CROWN_TAPER)
                .withTargetScore(40);
        AestheticReport report = new AestheticEvaluator().evaluate(v, modernFlatRoof);
        assertNull(report.metric(AestheticMetric.CROWN_TAPER), "Ignored metric must be omitted");
        assertEquals(40, report.targetScore());
    }

    @Test
    @DisplayName("evaluate_aesthetics tool is registered in ToolRegistry and operates inside AgentToolLoop")
    void testEvaluateAestheticsToolIntegration() {
        ToolRegistry registry = ToolRegistry.createDefault();
        AgentTool evalTool = registry.get("evaluate_aesthetics");
        assertNotNull(evalTool, "evaluate_aesthetics must be registered in default ToolRegistry");

        ToolContext ctx = new ToolContext(0, 64, 0, 64);
        ToolExecutionResult emptyRes = evalTool.execute(Collections.<String, Object>emptyMap(), ctx);
        assertFalse(emptyRes.isSuccess(), "Empty build context should fail gracefully");

        AgentToolLoop loop = new AgentToolLoop(registry);
        Map<String, Object> fillParams = new HashMap<String, Object>();
        fillParams.put("minX", 0); fillParams.put("minY", 64); fillParams.put("minZ", 0);
        fillParams.put("maxX", 8); fillParams.put("maxY", 70); fillParams.put("maxZ", 8);
        fillParams.put("blockId", "minecraft:tuff_bricks");
        fillParams.put("hollow", true);

        AgentToolLoop.LoopResult loopRes = loop.executeDirect(Arrays.asList(
                new ToolCallParser.ParsedToolCall("fill_cuboid", fillParams),
                new ToolCallParser.ParsedToolCall("evaluate_aesthetics", Collections.<String, Object>emptyMap())
        ), ctx);

        assertEquals(2, loopRes.history().size());
        ToolExecutionResult evalRes = loopRes.history().get(1).result();
        assertTrue(evalRes.isSuccess());
        assertTrue(evalRes.getOutput().contains("Aesthetic Evaluation:"));
        assertTrue(evalRes.getOutput().contains("FACADE_DEPTH"));
    }
}
