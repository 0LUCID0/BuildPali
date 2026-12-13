package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import java.util.ArrayList;
import java.util.List;

/**
 * Shallow depth-bounded (max depth <= 2) left command categories reinterpreting {@code /bp}
 * command trees for textless icon-first GUI interaction while preserving canonical tool/action IDs.
 */
public final class LeftToolCatalog {

    public enum Category {
        SELECT("sel", "gui.cat.select", "/bp selection", "selection"),
        EDIT("edit", "gui.cat.edit", "/bp edit", "edit"),
        SHAPE("shape", "gui.cat.shape", "/bp generate", "shapes"),
        SCULPT("sculpt", "gui.cat.sculpt", "/bp tool brush", "sculpt"),
        PAINT("paint", "gui.cat.paint", "/bp tool brush", "strokes"),
        GEN("gen", "gui.cat.gen", "/bp generate", "sparkles");

        public final String id;
        public final String langKey;
        public final String commandRoot;
        public final String iconName;

        Category(String id, String langKey, String commandRoot, String iconName) {
            this.id = id;
            this.langKey = langKey;
            this.commandRoot = commandRoot;
            this.iconName = iconName;
        }
    }

    public enum ItemKind {
        TOOL_ACTION,
        BRUSH_TYPE,
        SHAPE_TYPE,
        SECTION,
        PICKER,
        QUICK_TOOL
    }

    public record ToolItem(
        String id,
        ItemKind kind,
        String target,
        String labelKey,
        String fallback,
        Category category,
        String commandHint,
        String iconName
    ) {}

    public static final List<ToolItem> ITEMS = List.of(
        // SELECT (/bp selection)
        new ToolItem("panel.sel.mode.box", ItemKind.TOOL_ACTION, "panel.sel.mode.box", "gui.sel.mode.box", "Box", Category.SELECT, "/bp selection wand mode cuboid", "marquee"),
        new ToolItem("panel.sel.mode.magic", ItemKind.TOOL_ACTION, "panel.sel.mode.magic", "gui.sel.mode.magic", "Magic", Category.SELECT, "/bp selection expand", "magic"),
        new ToolItem("panel.sel.mode.free", ItemKind.TOOL_ACTION, "panel.sel.mode.free", "gui.sel.mode.free", "Free", Category.SELECT, "/bp selection sphere", "freehand"),
        new ToolItem("panel.sel.mode.lasso", ItemKind.TOOL_ACTION, "panel.sel.mode.lasso", "gui.sel.mode.lasso", "Lasso", Category.SELECT, "/bp selection lasso", "lasso"),
        new ToolItem("panel.sel.mode.ruler", ItemKind.TOOL_ACTION, "panel.sel.mode.ruler", "gui.sel.mode.ruler", "Ruler", Category.SELECT, "/bp selection info", "ruler"),

        // EDIT (/bp edit)
        new ToolItem("panel.line.mode.line", ItemKind.TOOL_ACTION, "panel.line.mode.line", "gui.line.mode.line", "Line", Category.EDIT, "/bp edit line", "line"),
        new ToolItem("panel.line.mode.catenary", ItemKind.TOOL_ACTION, "panel.line.mode.catenary", "gui.line.mode.catenary", "Catenary", Category.EDIT, "/bp tool brush catenary", "catenary"),
        new ToolItem("panel.line.mode.path", ItemKind.TOOL_ACTION, "panel.line.mode.path", "gui.line.mode.path", "Path", Category.EDIT, "/bp tool brush spline", "path"),
        new ToolItem("panel.line.mode.gradient", ItemKind.TOOL_ACTION, "panel.line.mode.gradient", "gui.line.mode.gradient", "Gradient", Category.EDIT, "/bp edit set", "gradient"),
        new ToolItem("panel.line.mode.sweep", ItemKind.TOOL_ACTION, "panel.line.mode.sweep", "gui.line.mode.sweep", "Sweep", Category.EDIT, "/bp tool brush sweep", "sweep"),
        new ToolItem("section.operations", ItemKind.SECTION, "OPERATIONS", "gui.work.fill", "Fill/Replace", Category.EDIT, "/bp edit replace", "fill"),
        new ToolItem("section.mask", ItemKind.SECTION, "MASK", "gui.work.mask", "Mask", Category.EDIT, "/bp mask set", "filter"),

        // SHAPE (/bp generate)
        new ToolItem("shape:sphere", ItemKind.SHAPE_TYPE, "sphere", "gui.shape.sphere", "Sphere", Category.SHAPE, "/bp generate sphere", "sphere"),
        new ToolItem("shape:dome", ItemKind.SHAPE_TYPE, "dome", "gui.shape.dome", "Dome", Category.SHAPE, "/bp generate dome", "dome"),
        new ToolItem("shape:cylinder", ItemKind.SHAPE_TYPE, "cylinder", "gui.shape.cylinder", "Cylinder", Category.SHAPE, "/bp generate cylinder", "cylinder"),
        new ToolItem("shape:cuboid", ItemKind.SHAPE_TYPE, "cuboid", "gui.shape.cuboid", "Cuboid", Category.SHAPE, "/bp generate cuboid", "cube"),
        new ToolItem("shape:torus", ItemKind.SHAPE_TYPE, "torus", "gui.shape.torus", "Torus", Category.SHAPE, "/bp generate torus", "torus"),
        new ToolItem("picker:shape", ItemKind.PICKER, "picker", "gui.picker.all", "All...", Category.SHAPE, "/bp generate", "search"),

        // SCULPT (/bp tool brush sculpt & terrain)
        new ToolItem("brush:smooth", ItemKind.BRUSH_TYPE, "smooth", "gui.brush.smooth", "Smooth", Category.SCULPT, "/bp tool brush smooth", "smooth"),
        new ToolItem("brush:raise", ItemKind.BRUSH_TYPE, "raise", "gui.brush.raise", "Raise", Category.SCULPT, "/bp tool brush raise", "raise"),
        new ToolItem("brush:lower", ItemKind.BRUSH_TYPE, "lower", "gui.brush.lower", "Lower", Category.SCULPT, "/bp tool brush lower", "lower"),
        new ToolItem("brush:flatten", ItemKind.BRUSH_TYPE, "flatten", "gui.brush.flatten", "Flatten", Category.SCULPT, "/bp tool brush flatten", "flatten"),
        new ToolItem("brush:erode", ItemKind.BRUSH_TYPE, "erode", "gui.brush.erode", "Erode", Category.SCULPT, "/bp tool brush erode", "erosion"),
        new ToolItem("brush:noise", ItemKind.BRUSH_TYPE, "noise", "gui.brush.noise", "Noise", Category.SCULPT, "/bp tool brush noise", "noise"),
        new ToolItem("brush:heightmap", ItemKind.BRUSH_TYPE, "heightmap", "gui.brush.heightmap", "Heightmap", Category.SCULPT, "/bp tool brush heightmap", "heightmap"),
        new ToolItem("brush:surface", ItemKind.BRUSH_TYPE, "surface", "gui.brush.surface", "Surface", Category.SCULPT, "/bp tool brush surface", "surface"),
        new ToolItem("picker:brush", ItemKind.PICKER, "picker", "gui.picker.all", "All...", Category.SCULPT, "/bp tool brush", "search"),

        // PAINT (/bp tool brush paint & biome)
        new ToolItem("brush:paint", ItemKind.BRUSH_TYPE, "paint", "gui.brush.paint", "Paint", Category.PAINT, "/bp tool brush sphere", "brush"),
        new ToolItem("brush:replace", ItemKind.BRUSH_TYPE, "replace", "gui.panel.edit.replace", "Replace", Category.PAINT, "/bp tool brush replace", "replace"),
        new ToolItem("brush:scatter", ItemKind.BRUSH_TYPE, "scatter", "gui.brush.scatter", "Scatter", Category.PAINT, "/bp tool brush scatter", "scatter"),
        new ToolItem("brush:splatter", ItemKind.BRUSH_TYPE, "splatter", "gui.brush.splatter", "Splatter", Category.PAINT, "/bp tool brush splatter", "splatter"),
        new ToolItem("quick.tool.biome", ItemKind.QUICK_TOOL, "quick.tool.biome", "gui.tools.biome", "Biome", Category.PAINT, "/bp generate biome", "biome"),
        new ToolItem("panel.world.mode.clent", ItemKind.TOOL_ACTION, "panel.world.mode.clent", "gui.tools.clent", "Clent", Category.PAINT, "/bp tool brush biome", "flower"),

        // GEN (/bp generate)
        new ToolItem("quick.tool.text", ItemKind.QUICK_TOOL, "quick.tool.text", "gui.panel.tools.text", "Text", Category.GEN, "/bp generate text", "text"),
        new ToolItem("quick.tool.feature", ItemKind.QUICK_TOOL, "quick.tool.feature", "gui.panel.tools.tree", "Feature", Category.GEN, "/bp generate tree", "tree"),
        new ToolItem("quick.tool.structure", ItemKind.QUICK_TOOL, "quick.tool.structure", "gui.panel.tools.structure", "Structure", Category.GEN, "/bp generate structure", "house"),
        new ToolItem("quick.tool.maze", ItemKind.QUICK_TOOL, "quick.tool.maze", "gui.panel.tools.maze", "Maze", Category.GEN, "/bp edit maze", "maze")
    );

    private LeftToolCatalog() {}

    public static List<ToolItem> itemsIn(Category category) {
        List<ToolItem> out = new ArrayList<>();
        for (ToolItem item : ITEMS) {
            if (item.category() == category) {
                out.add(item);
            }
        }
        return out;
    }

    public static ToolItem find(String id) {
        if (id == null || id.isBlank()) return null;
        for (ToolItem item : ITEMS) {
            if (item.id().equals(id)) return item;
        }
        return null;
    }

    public static boolean isItemActive(ToolItem item, EditorState st) {
        if (item == null || st == null) return false;
        return switch (item.kind()) {
            case BRUSH_TYPE -> "left_brush".equals(st.activeTool) && item.target().equals(st.brushType);
            case SHAPE_TYPE -> "shape".equals(st.activeTool) && item.target().equals(st.shapePreviewType);
            case QUICK_TOOL -> {
                QuickToolRegistry.QuickTool qt = QuickToolRegistry.find(item.target());
                yield qt != null && qt.isActive().test(st);
            }
            case TOOL_ACTION -> switch (item.target()) {
                case "panel.sel.mode.box" -> "box_select".equals(st.activeTool);
                case "panel.sel.mode.magic" -> "magic_select".equals(st.activeTool);
                case "panel.sel.mode.free" -> "freehand_select".equals(st.activeTool);
                case "panel.sel.mode.lasso" -> "lasso_select".equals(st.activeTool);
                case "panel.sel.mode.ruler" -> "ruler".equals(st.activeTool);
                case "panel.line.mode.line" -> "line".equals(st.activeTool);
                case "panel.line.mode.catenary" -> "catenary".equals(st.activeTool);
                case "panel.line.mode.path" -> "path".equals(st.activeTool);
                case "panel.line.mode.gradient" -> "gradient".equals(st.activeTool);
                case "panel.line.mode.sweep" -> "left_brush".equals(st.activeTool) && "sweep".equals(st.brushType);
                case "panel.world.mode.clent" -> "clentaminator".equals(st.activeTool);
                default -> false;
            };
            case SECTION, PICKER -> false;
        };
    }

    public static void executeNonUi(ToolItem item, EditorState st) {
        if (item == null || st == null) return;
        switch (item.kind()) {
            case BRUSH_TYPE -> QuickToolRegistry.armBrush(st, item.target());
            case SHAPE_TYPE -> {
                st.shapePreviewType = item.target();
                st.activateShapeTool(item.target(), CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
            }
            case QUICK_TOOL -> QuickToolRegistry.toggle(item.target(), st);
            default -> { }
        }
    }
}
