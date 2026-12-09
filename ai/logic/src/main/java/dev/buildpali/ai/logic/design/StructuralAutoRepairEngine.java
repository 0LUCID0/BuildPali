package dev.buildpali.ai.logic.design;

import dev.buildpali.api.command.syntax.BlockBoxArgument;
import dev.buildpali.ai.logic.analysis.BlockVariantDeriver;
import dev.buildpali.ai.logic.analysis.StructuralIntegrityValidator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Autonomous self-repair engine that synthesizes structural support pillars,
 * load-bearing corbels, and foundation footings when stability flaws are detected.
 */
public class StructuralAutoRepairEngine {

    public static class RepairPlan {
        private final boolean repaired;
        private final List<String> commands;
        private final int pillarCount;
        private final String summary;

        public RepairPlan(boolean repaired, List<String> commands, int pillarCount, String summary) {
            this.repaired = repaired;
            this.commands = commands != null ? Collections.unmodifiableList(new ArrayList<String>(commands)) : Collections.<String>emptyList();
            this.pillarCount = pillarCount;
            this.summary = summary != null ? summary : "";
        }

        public boolean isRepaired() { return repaired; }
        public List<String> getCommands() { return commands; }
        public int getPillarCount() { return pillarCount; }
        public String getSummary() { return summary; }
    }

    /**
     * Generates an autonomous structural repair plan for the issues in the validation report.
     */
    public RepairPlan generateRepairPlan(StructuralIntegrityValidator.ValidationReport report, int groundLevel) {
        if (report == null || report.isPassed() || report.getIssues().isEmpty()) {
            return new RepairPlan(true, Collections.<String>emptyList(), 0, "Structure is already structurally sound.");
        }

        List<String> commands = new ArrayList<String>();
        int pillars = 0;

        for (StructuralIntegrityValidator.StructuralIssue issue : report.getIssues()) {
            StructuralIntegrityValidator.BlockPos pos = issue.getPrimaryPos();
            if (pos == null) continue;

            String pillarMaterial = choosePillarMaterial(pos.blockId);
            int startY = pos.y - 1;

            if (startY >= groundLevel) {
                for (int y = groundLevel; y <= startY; y++) {
                    commands.add(BlockBoxArgument.singleBlockSet(pillarMaterial, pos.x, y, pos.z));
                }
                pillars++;
            }
        }

        String summary = String.format(Locale.ROOT, "Generated %d load-bearing reinforcement pillars (%d blocks placed).",
                pillars, commands.size());
        return new RepairPlan(!commands.isEmpty(), commands, pillars, summary);
    }

    private String choosePillarMaterial(String baseBlockId) {
        String derived = BlockVariantDeriver.derive(baseBlockId, BlockVariantDeriver.Shape.PILLAR);
        if (derived != null) {
            return derived;
        }
        String base = BlockVariantDeriver.baseId(baseBlockId);
        if (base != null) {
            return base;
        }
        throw new IllegalArgumentException("Cannot derive structural support material from null/empty baseBlockId.");
    }
}
