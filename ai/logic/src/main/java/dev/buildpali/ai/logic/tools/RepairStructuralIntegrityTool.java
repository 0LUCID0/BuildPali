package dev.buildpali.ai.logic.tools;

import dev.buildpali.ai.logic.analysis.StructuralIntegrityValidator;
import dev.buildpali.ai.logic.design.StructuralAutoRepairEngine;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Agent tool for inspecting structural flaws (floating blocks, excessive cantilevers >5 blocks)
 * and autonomously generating load-bearing pillars, corbels, and foundation footings.
 */
public class RepairStructuralIntegrityTool implements AgentTool {

    private final StructuralIntegrityValidator validator = new StructuralIntegrityValidator(5);
    private final StructuralAutoRepairEngine repairEngine = new StructuralAutoRepairEngine();

    @Override
    public String name() {
        return "repair_structural_integrity";
    }

    @Override
    public String description() {
        return "Autonomously detects physical stability flaws (floating disconnected clusters and unsupported horizontal cantilevers) " +
               "in the current build plan and generates load-bearing pillars and foundation footings to repair the structure.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"maxCantilever\": {\n" +
               "      \"type\": \"integer\",\n" +
               "      \"description\": \"Maximum allowable horizontal overhang distance without pillar (default 5)\"\n" +
               "    }\n" +
               "  }\n" +
               "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        if (context == null) {
            return ToolExecutionResult.failure("Execution context is null.");
        }

        List<String> currentCommands = context.getCommands();
        if (currentCommands == null || currentCommands.isEmpty()) {
            return ToolExecutionResult.success("No commands or blocks recorded in context to validate.", Collections.<String>emptyList());
        }

        int groundLevel = context.getGroundLevel();
        StructuralIntegrityValidator.ValidationReport report = validator.validateCommands(
                currentCommands,
                context.getAnchorX(),
                context.getAnchorY(),
                context.getAnchorZ(),
                groundLevel
        );

        if (report.isPassed()) {
            return ToolExecutionResult.success("Structure is fully sound and properly grounded. No repairs needed.", Collections.<String>emptyList());
        }

        StructuralAutoRepairEngine.RepairPlan plan = repairEngine.generateRepairPlan(report, groundLevel);
        return ToolExecutionResult.success(plan.getSummary(), plan.getCommands());
    }
}
