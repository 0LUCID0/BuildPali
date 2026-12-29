package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;

/**
 * The material: one pattern ("stone", "weight(3,stone),andesite") that every tool builds with. It used to be three - the
 * brush's block, the shape's (and text's) material, the fill buttons' pattern slots - each set from a different place,
 * so a block picked in the palette reached some tools and not others. {@link #set} puts it in all three, re-binds an
 * armed brush and redraws the ghost; the palette, the eyedropper and the pattern modal set it.
 */
public final class CurrentMaterial {

    private static String pattern = "stone";

    private CurrentMaterial() {}

    public static String get() {
        return pattern;
    }

    public static void set(String value) {
        String v = value == null || value.isBlank() ? "stone" : value.trim();
        pattern = v;
        EditorState st = EditorState.get();
        st.brushBlock = v;
        st.shapePreviewMaterial = v;
        WorldEditorPanelState ws = WorldEditorPanelState.get();
        if (ws != null) {
            BlockPatternModel m = new BlockPatternModel();
            m.loadFromPatternString(v);
            var entries = m.getEntries();
            RecentBlocks.note(entries.stream().map(BlockPatternModel.PatternEntry::getBlockId).toList());
            for (int i = 0; i < ws.patternSlots.length; i++) {
                ws.patternSlots[i] = i < entries.size() ? entries.get(i).getBlockId() : "";
                ws.patternWeights[i] = i < entries.size() ? entries.get(i).getWeight() : 0;
            }
        }
        if ("left_brush".equals(st.activeTool)) BrushToolLogic.reconfigureBrush(st);
        GhostPreviewRenderer.invalidateCache();
    }
}
