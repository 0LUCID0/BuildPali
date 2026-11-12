package dev.buildpali.ai.logic.vision;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Result model emitted by a Vision-Language Model (VLM) inspecting a rendered 2D/3D
 * viewpoint of a voxel construction.
 */
public final class VlmVisualCritique {

    private final int visualScore; // 0 to 100
    private final String summary;
    private final List<String> strengths;
    private final List<String> deficiencies;
    private final List<String> recommendedFixCommands;

    public VlmVisualCritique(int visualScore, String summary, List<String> strengths,
                             List<String> deficiencies, List<String> recommendedFixCommands) {
        this.visualScore = Math.max(0, Math.min(100, visualScore));
        this.summary = summary != null ? summary : "";
        this.strengths = strengths != null ? Collections.unmodifiableList(new ArrayList<String>(strengths)) : Collections.<String>emptyList();
        this.deficiencies = deficiencies != null ? Collections.unmodifiableList(new ArrayList<String>(deficiencies)) : Collections.<String>emptyList();
        this.recommendedFixCommands = recommendedFixCommands != null ? Collections.unmodifiableList(new ArrayList<String>(recommendedFixCommands)) : Collections.<String>emptyList();
    }

    public int visualScore() { return visualScore; }
    public String summary() { return summary; }
    public List<String> strengths() { return strengths; }
    public List<String> deficiencies() { return deficiencies; }
    public List<String> recommendedFixCommands() { return recommendedFixCommands; }

    public boolean isSatisfactory() {
        return visualScore >= 75 && deficiencies.isEmpty();
    }

    public String toAgentFeedback() {
        StringBuilder sb = new StringBuilder();
        sb.append("Visual Quality Evaluation (Score: ").append(visualScore).append("/100):\n");
        sb.append("Summary: ").append(summary).append('\n');
        if (!deficiencies.isEmpty()) {
            sb.append("Aesthetic Deficiencies to Refine:\n");
            for (String d : deficiencies) {
                sb.append("  • ").append(d).append('\n');
            }
        }
        if (!recommendedFixCommands.isEmpty()) {
            sb.append("Recommended Commands: ").append(recommendedFixCommands.size()).append(" commands ready.\n");
        }
        return sb.toString().trim();
    }
}
