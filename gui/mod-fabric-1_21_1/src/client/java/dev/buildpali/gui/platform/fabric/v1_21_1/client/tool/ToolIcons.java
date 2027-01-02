package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

/**
 * The one place that decides which icons16 picture a tool, brush, shape or tool value has, so a tool looks the same in
 * every list. Panels and screens have theirs in {@code PanelIcons}.
 */
public final class ToolIcons {

    /** The size of what a tool does (brush, shape and line radius); the ruler picture is the ruler tool's alone. */
    public static final String RADIUS = "action_radius";
    public static final String MASK = "mask";
    public static final String SLOPE = "wedge";

    private ToolIcons() {}

    /** The picture of a brush type. */
    public static String brush(String type) {
        return switch (type == null ? "" : type) {
            case "paint" -> "roller";
            case "replace" -> "roller_swap";
            case "draw" -> "pencil";
            case "cyl" -> "cylinder";
            case "layer" -> "layers";
            case "pattern" -> "checkerboard";
            case "fill" -> "pour_bucket";
            case "fluid" -> "droplet";
            case "noise" -> "terrain_noise";
            case "smooth" -> "wave_smooth";
            case "snow" -> "snowflake";
            case "snowsmooth" -> "snow_drift";
            case "erode" -> "erosion";
            case "surfacespline" -> "spline";
            case "feature" -> "tree";
            case "structure" -> "house";
            case "sphere", "catenary", "recursive", "script", "raise", "lower", "flatten",
                 "fillgaps", "melt", "roughen", "blend", "weld", "deform", "gravity",
                 "shatter", "heightmap", "image", "surface", "scatter", "splatter", "sweep" -> type;
            default -> "brush";
        };
    }

    /** The picture of a shape type; a hollow one ({@code hsphere}) has its solid shape's. */
    public static String shape(String type) {
        String t = type == null || type.isBlank() ? "sphere" : type;
        return switch (t.length() > 1 && t.startsWith("h") ? t.substring(1) : t) {
            case "cuboid" -> "cube";
            case "sphere" -> "sphere";
            case "dome" -> "dome";
            case "cylinder" -> "cylinder";
            case "torus" -> "torus";
            default -> "shapes";
        };
    }

    /** The box select tool's picture: the shape it makes ({@code cuboid} is the marquee). */
    public static String selectionShape(String mode) {
        return switch (mode == null ? "" : mode) {
            case "sphere", "cylinder", "ellipsoid", "chunk" -> mode;
            default -> "marquee";
        };
    }

    /** How a new selection joins the one there is: {@code new}, {@code union}, {@code subtract} or {@code intersect}. */
    public static String combine(String mode) {
        return "new".equals(mode) ? "selection_new" : mode;
    }

    /** The picture of the tool in the hand. */
    public static String active(String tool, String brushType, String shapeType, String selectionMode) {
        return switch (tool == null ? "" : tool) {
            case "region_select" -> selectionShape(selectionMode);
            case "magic_select" -> "magic";
            case "freehand_select" -> "freehand";
            case "lasso_select" -> "lasso";
            case "shape" -> shape(shapeType);
            case "ruler", "line", "catenary", "gradient", "path", "maze" -> tool;
            case "slope" -> SLOPE;
            case "left_brush" -> brush(brushType);
            case "biome_paint" -> "biome";
            case "clentaminator" -> "flower";
            case "text_place" -> "text";
            case "tree_plant", "feature_place" -> "tree";
            case "structure_place" -> "house";
            default -> "tools";
        };
    }
}
