package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project;

import java.util.Objects;

/**
 * AI 프로젝트 작업 범위, 선호 스타일, 기본 자재 및 지침 컨텍스트.
 */
public class AiProjectContext {

    private String preferredStyle = "";
    private String targetPalette = "";
    private String customInstructions = "";
    private String targetBoundingBox = "";

    public AiProjectContext() {}

    public AiProjectContext(String preferredStyle, String targetPalette, String customInstructions, String targetBoundingBox) {
        this.preferredStyle = preferredStyle != null ? preferredStyle : "";
        this.targetPalette = targetPalette != null ? targetPalette : "";
        this.customInstructions = customInstructions != null ? customInstructions : "";
        this.targetBoundingBox = targetBoundingBox != null ? targetBoundingBox : "";
    }

    public String getPreferredStyle() { return preferredStyle; }
    public void setPreferredStyle(String preferredStyle) { this.preferredStyle = preferredStyle != null ? preferredStyle : ""; }

    public String getTargetPalette() { return targetPalette; }
    public void setTargetPalette(String targetPalette) { this.targetPalette = targetPalette != null ? targetPalette : ""; }

    public String getCustomInstructions() { return customInstructions; }
    public void setCustomInstructions(String customInstructions) { this.customInstructions = customInstructions != null ? customInstructions : ""; }

    public String getTargetBoundingBox() { return targetBoundingBox; }
    public void setTargetBoundingBox(String targetBoundingBox) { this.targetBoundingBox = targetBoundingBox != null ? targetBoundingBox : ""; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AiProjectContext that)) return false;
        return Objects.equals(preferredStyle, that.preferredStyle) &&
                Objects.equals(targetPalette, that.targetPalette) &&
                Objects.equals(customInstructions, that.customInstructions) &&
                Objects.equals(targetBoundingBox, that.targetBoundingBox);
    }

    @Override
    public int hashCode() {
        return Objects.hash(preferredStyle, targetPalette, customInstructions, targetBoundingBox);
    }
}
