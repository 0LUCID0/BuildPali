package dev.buildpali.ai.logic.analysis;

import dev.buildpali.ai.logic.design.StructuralAutoRepairEngine;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleResult;
import dev.buildpali.ai.logic.pipeline.modules.ValidationModule;
import dev.buildpali.ai.logic.tools.RepairStructuralIntegrityTool;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolExecutionResult;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins auto-repair adding support columns under floating blocks in a matching material, inside the pipeline and as a tool. */
class StructuralAutoRepairTests {

    @Test
    @DisplayName("Auto-repair engine generates foundation columns for floating blocks")
    void testFloatingBlockRepair() {
        StructuralIntegrityValidator validator = new StructuralIntegrityValidator();
        StructuralAutoRepairEngine repairEngine = new StructuralAutoRepairEngine();

        // Single floating block at y=70 (ground is 64)
        List<String> commands = Collections.singletonList("@offset 10 70 10 minecraft:stone_bricks");
        StructuralIntegrityValidator.ValidationReport report = validator.validateCommands(commands, 0, 64, 0, 64);

        assertFalse(report.isPassed());
        assertFalse(report.getIssues().isEmpty());

        StructuralAutoRepairEngine.RepairPlan plan = repairEngine.generateRepairPlan(report, 64);
        assertTrue(plan.isRepaired());
        assertTrue(plan.getPillarCount() >= 1);
        assertFalse(plan.getCommands().isEmpty());

        // Must place pillars between y=64 and y=69
        boolean hasGroundPillar = false;
        for (String cmd : plan.getCommands()) {
            if (cmd.endsWith(" box=10,64,10..10,64,10")) hasGroundPillar = true;
        }
        assertTrue(hasGroundPillar, "Must reinforce down to groundLevel 64");
    }

    @Test
    @DisplayName("Auto-repair engine generates wooden pillars for wooden overhangs")
    void testWoodenOverhangMaterialSelection() {
        StructuralIntegrityValidator validator = new StructuralIntegrityValidator(3);
        StructuralAutoRepairEngine repairEngine = new StructuralAutoRepairEngine();

        List<String> commands = Arrays.asList(
                "@offset 0 64 0 minecraft:spruce_planks",
                "@offset 0 65 0 minecraft:spruce_planks",
                "@offset 1 65 0 minecraft:spruce_planks",
                "@offset 2 65 0 minecraft:spruce_planks",
                "@offset 3 65 0 minecraft:spruce_planks",
                "@offset 4 65 0 minecraft:spruce_planks",
                "@offset 5 65 0 minecraft:spruce_planks"
        );
        StructuralIntegrityValidator.ValidationReport report = validator.validateCommands(commands, 0, 64, 0, 64);
        assertFalse(report.isPassed());

        StructuralAutoRepairEngine.RepairPlan plan = repairEngine.generateRepairPlan(report, 64);
        assertTrue(plan.isRepaired());

        boolean usesWoodPillar = false;
        for (String cmd : plan.getCommands()) {
            if (cmd.contains("spruce_log")) usesWoodPillar = true;
        }
        assertTrue(usesWoodPillar, "Should select wood pillar for wooden structure");
    }

    @Test
    @DisplayName("ValidationModule automatically applies repair commands into pipeline results")
    void testValidationModuleAutoRepair() {
        ValidationModule module = new ValidationModule();
        BuildContext ctx = BuildContext.builder().goal("house").anchor(0, 64, 0).groundLevel(64).build();

        List<String> flawedCommands = Collections.singletonList("@offset 5 72 5 minecraft:stone");
        ModuleResult res = module.parseResponse("", flawedCommands, ctx);

        assertNotNull(res);
        assertFalse(res.commands().isEmpty(), "ValidationModule must inject auto-heal repair commands");
        assertTrue(res.artifacts().containsKey("structural.report"));
        assertTrue((Boolean) res.artifacts().get("structural.report").data().get("repaired"));
    }

    @Test
    @DisplayName("RepairStructuralIntegrityTool executes properly through ToolRegistry")
    void testToolExecution() {
        ToolRegistry reg = ToolRegistry.createDefault();
        assertNotNull(reg.get("repair_structural_integrity"));

        ToolContext ctx = new ToolContext(0, 64, 0, 64);
        List<String> cmds = new ArrayList<String>();
        cmds.add("@offset 20 75 20 minecraft:deepslate_bricks");
        ctx.setProperty("commands", cmds);

        ToolExecutionResult result = reg.get("repair_structural_integrity").execute(new HashMap<String, Object>(), ctx);
        assertTrue(result.isSuccess());
        assertNotNull(result.getGeneratedCommands());
        assertFalse(result.getGeneratedCommands().isEmpty());
    }
}
