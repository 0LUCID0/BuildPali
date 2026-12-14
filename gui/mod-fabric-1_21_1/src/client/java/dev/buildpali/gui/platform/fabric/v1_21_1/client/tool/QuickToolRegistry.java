package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Registry of the 12 primary quick tools defined in {@code GUI_SCREEN_SPEC.md} §2.
 */
public final class QuickToolRegistry {

    public record QuickTool(
        String id,
        String icon,
        String langKey,
        Predicate<EditorState> isActive,
        Consumer<EditorState> activate
    ) {}

    private static String lastSelectionTool = "region_select";
    private static String lastSculptBrush = "smooth";
    private static String lastTerrainBrush = "noise";
    private static String lastPaintBrush = "paint";
    private static String lastScatterBrush = "scatter";
    private static String lastLineTool = "line";
    private static boolean lastClentMode = false;
    private static String lastFeatureId = "tree:oak";
    private static boolean lastFeaturePaint = false;
    private static String lastStructureId = "minecraft:igloo";
    private static boolean lastStructurePaint = false;

    public static final List<QuickTool> TOOLS = List.of(
        new QuickTool("quick.tool.select", "selection", "gui.tools.select",
            st -> isSelectionTool(st.activeTool),
            st -> {
                st.deactivateActiveTool();
                switch (lastSelectionTool) {
                    case "magic_select" -> st.activateMagicSelectTool();
                    case "freehand_select" -> st.activateFreehandSelectTool();
                    case "lasso_select" -> st.activateLassoTool();
                    case "ruler" -> st.activateRulerTool();
                    default -> st.activateBoxSelectTool();
                }
            }),
        new QuickTool("quick.tool.shape", "shapes", "gui.tools.shape",
            st -> "shape".equals(st.activeTool),
            st -> {
                st.deactivateActiveTool();
                if (st.shapePreviewType == null || st.shapePreviewType.isBlank()) {
                    st.shapePreviewType = "sphere";
                }
                st.activateShapeTool(st.shapePreviewType, CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
            }),
        new QuickTool("quick.tool.line", "line", "gui.tools.line",
            st -> "line".equals(st.activeTool) || "catenary".equals(st.activeTool) || "gradient".equals(st.activeTool)
                || ("left_brush".equals(st.activeTool) && "sweep".equals(st.brushType))
                || "path".equals(st.activeTool),
            st -> {
                st.deactivateActiveTool();
                switch (lastLineTool) {
                    case "catenary" -> st.activateCatenaryTool();
                    case "gradient" -> st.activateGradientTool();
                    case "path" -> st.activatePathTool();
                    case "sweep" -> {
                        st.brushType = "sweep";
                        BrushToolLogic.armBrushPaint(st);
                    }
                    default -> st.activateLineTool();
                }
            }),
        new QuickTool("quick.brush.sculpt", "sculpt", "gui.tools.brush.sculpt",
            st -> "left_brush".equals(st.activeTool) && "sculpt".equals(BrushToolLogic.familyOf(st.brushType)),
            st -> armBrush(st, lastSculptBrush)),
        new QuickTool("quick.brush.terrain", "mountain", "gui.tools.brush.terrain",
            st -> "left_brush".equals(st.activeTool) && "terrain".equals(BrushToolLogic.familyOf(st.brushType)),
            st -> armBrush(st, lastTerrainBrush)),
        new QuickTool("quick.brush.paint", "strokes", "gui.tools.brush.paint",
            st -> "left_brush".equals(st.activeTool) && "paint".equals(BrushToolLogic.familyOf(st.brushType)),
            st -> armBrush(st, lastPaintBrush)),
        new QuickTool("quick.brush.scatter", "particle_spray", "gui.tools.brush.scatter",
            st -> "left_brush".equals(st.activeTool) && "scatter".equals(BrushToolLogic.familyOf(st.brushType)),
            st -> armBrush(st, lastScatterBrush)),
        new QuickTool("quick.tool.biome", "biome", "gui.tools.biome",
            st -> "biome_paint".equals(st.activeTool) || "clentaminator".equals(st.activeTool),
            st -> {
                st.deactivateActiveTool();
                if (lastClentMode) st.activateClentaminator(null);
                else st.activateBiomeTool(st.biomeToolId, false);
            }),
        new QuickTool("quick.tool.text", "text", "gui.panel.tools.text",
            st -> "text_place".equals(st.activeTool),
            st -> { st.deactivateActiveTool(); st.activateTextPlaceTool(); }),
        new QuickTool("quick.tool.feature", "flower", "gui.panel.tools.tree",
            st -> "tree_plant".equals(st.activeTool) || "feature_place".equals(st.activeTool)
                || ("left_brush".equals(st.activeTool) && "feature".equals(st.brushType)),
            st -> {
                st.deactivateActiveTool();
                if (lastFeatureId.startsWith("tree:")) {
                    st.activateTreePlantTool(lastFeatureId.substring(5));
                } else if (lastFeaturePaint) {
                    st.brushType = "feature";
                    st.featureId = lastFeatureId;
                    BrushToolLogic.armBrushPaint(st);
                } else {
                    st.featureId = lastFeatureId;
                    st.activateFeaturePlaceTool(lastFeatureId);
                }
            }),
        new QuickTool("quick.tool.structure", "house", "gui.panel.tools.structure",
            st -> "structure_place".equals(st.activeTool)
                || ("left_brush".equals(st.activeTool) && "structure".equals(st.brushType)),
            st -> {
                st.deactivateActiveTool();
                if (lastStructurePaint) {
                    st.brushType = "structure";
                    st.structureId = lastStructureId;
                    BrushToolLogic.armBrushPaint(st);
                } else {
                    st.structureId = lastStructureId;
                    st.activateStructurePlaceTool(lastStructureId);
                }
            }),
        new QuickTool("quick.tool.maze", "maze", "gui.panel.tools.maze",
            st -> "maze".equals(st.activeTool),
            st -> { st.deactivateActiveTool(); st.activateMazeTool(); })
    );

    private QuickToolRegistry() {}

    public static boolean isSelectionTool(String activeTool) {
        return "region_select".equals(activeTool) || "magic_select".equals(activeTool)
            || "freehand_select".equals(activeTool) || "lasso_select".equals(activeTool)
            || "ruler".equals(activeTool);
    }

    public static void armBrush(EditorState st, String type) {
        st.brushType = type;
        if ("catenary".equals(type) && st.brushAmount < 100) st.brushAmount = 120;
        rememberBrushSelection(type);
        BrushToolLogic.armBrushPaint(st);
        GhostPreviewRenderer.invalidateCache();
    }

    public static void rememberBrushSelection(String brushType) {
        if (brushType == null || brushType.isBlank()) return;
        String family = BrushToolLogic.familyOf(brushType);
        if (family == null) {
            if ("sweep".equals(brushType)) lastLineTool = "sweep";
            return;
        }
        switch (family) {
            case "sculpt" -> lastSculptBrush = brushType;
            case "terrain" -> lastTerrainBrush = brushType;
            case "paint" -> lastPaintBrush = brushType;
            case "scatter" -> lastScatterBrush = brushType;
            default -> { }
        }
    }

    public static void rememberSelectionTool(String activeTool) {
        if (isSelectionTool(activeTool)) lastSelectionTool = activeTool;
    }

    public static void rememberLineMode(String mode) {
        if ("line".equals(mode) || "catenary".equals(mode) || "gradient".equals(mode) || "sweep".equals(mode) || "path".equals(mode)) {
            lastLineTool = mode;
        }
    }

    public static void rememberBiomeClentMode(boolean clent) {
        lastClentMode = clent;
    }

    public static QuickTool find(String id) {
        for (QuickTool t : TOOLS) {
            if (t.id().equals(id)) return t;
        }
        return null;
    }

    public static List<String> toolIds() {
        List<String> ids = new ArrayList<>(TOOLS.size());
        for (QuickTool t : TOOLS) ids.add(t.id());
        return ids;
    }

    public static boolean isOn(String id) {
        QuickTool t = find(id);
        return t != null && t.isActive().test(EditorState.get());
    }

    public static QuickTool activeTool(EditorState st) {
        for (QuickTool t : TOOLS) {
            if (t.isActive().test(st)) return t;
        }
        return null;
    }

    public static void toggle(String id, EditorState st) {
        QuickTool t = find(id);
        if (t == null || st == null) return;
        if (t.isActive().test(st)) {
            st.deactivateActiveTool();
        } else {
            t.activate().accept(st);
        }
        GhostPreviewRenderer.invalidateCache();
    }

    /** Returns {"tool", id, langKey, icon} descriptors for harness icon audits. */
    public static List<String[]> iconUses() {
        List<String[]> out = new ArrayList<>();
        for (QuickTool t : TOOLS) {
            out.add(new String[]{"tool", t.id(), t.langKey(), t.icon()});
        }
        return out;
    }

    public static String brushIcon(String type) {
        return switch (type == null ? "" : type) {
            case "paint" -> "roller";
            case "replace" -> "roller_swap";
            case "draw" -> "pencil";
            case "sphere" -> "sphere";
            case "cyl" -> "cylinder";
            case "catenary" -> "catenary";
            case "layer" -> "layers";
            case "pattern" -> "checkerboard";
            case "fill" -> "pour_bucket";
            case "fluid" -> "droplet";
            case "noise" -> "terrain_noise";
            case "smooth" -> "wave_smooth";
            case "snow" -> "snowflake";
            case "snowsmooth" -> "snow_drift";
            case "erode" -> "erosion";
            case "recursive", "script", "raise", "lower", "flatten",
                 "dilate", "melt", "roughen", "blend", "weld", "deform", "gravity",
                 "shatter", "heightmap", "image", "surface", "scatter", "splatter", "sweep" -> type;
            default -> "brush";
        };
    }
}
