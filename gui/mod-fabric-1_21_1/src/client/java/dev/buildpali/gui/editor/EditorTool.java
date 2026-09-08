package dev.buildpali.gui.editor;

import net.minecraft.text.Text;

/**
 * 에디터 도구 모드 — 베드락 에디터처럼 각 도구가 독립된 모드.
 */
public enum EditorTool {
    SELECT   ("gui.editor_tool.select.label",    "minecraft:wooden_sword",   "gui.editor_tool.select.desc"),
    DRAW     ("gui.editor_tool.draw.label",      "minecraft:grass_block",    "gui.editor_tool.draw.desc"),
    FILL     ("gui.editor_tool.fill.label",      "minecraft:water_bucket",   "gui.editor_tool.fill.desc"),
    SHAPE    ("gui.editor_tool.shape.label",     "minecraft:compass",        "gui.editor_tool.shape.desc"),
    TERRAIN  ("gui.editor_tool.terrain.label",   "minecraft:grass",          "gui.editor_tool.terrain.desc"),
    CLIPBOARD("gui.editor_tool.clipboard.label", "minecraft:book",           "gui.editor_tool.clipboard.desc"),
    AI       ("gui.editor_tool.ai.label",        "minecraft:nether_star",    "gui.editor_tool.ai.desc"),
    IO       ("gui.editor_tool.io.label",        "minecraft:paper",          "gui.editor_tool.io.desc");

    public final String labelKey;
    public final String iconItem;
    public final String tooltipKey;

    EditorTool(String labelKey, String iconItem, String tooltipKey) {
        this.labelKey = labelKey;
        this.iconItem = iconItem;
        this.tooltipKey = tooltipKey;
    }

    public String getLabel() {
        return Text.translatable(labelKey).getString();
    }

    public String getTooltip() {
        return Text.translatable(tooltipKey).getString();
    }
}

