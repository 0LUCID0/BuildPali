package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import java.util.Set;

/**
 * Pure brush configuration and command-dispatch logic independent of UI toolkit widgets.
 */
public final class BrushToolLogic {

    /** Interactive brush identifiers supported by client brush tools and test sweep. */
    public static final Set<String> INTERACTIVE_BRUSHES = Set.of(
        "sphere", "pattern", "replace", "smooth", "erode", "raise", "lower", "flatten", "paint", "scatter",
        "fill", "cyl", "snow", "gravity", "noise", "layer", "script", "blend", "weld",
        "melt", "roughen", "fluid", "draw", "feature", "snowsmooth", "fillgaps", "deform", "heightmap", "structure", "recursive", "surface", "catenary", "surfacespline", "sweep", "image", "shatter"
    );

    /** Brush families and member ids paired with representative vanilla item icons. */
    public static final String[][][] BRUSH_GROUPS = {
        { { "form" }, { "sphere", "stone" }, { "cyl", "stone_brick_wall" },
            { "fill", "dirt" }, { "fluid", "water_bucket" }, { "layer", "snow" }, { "recursive", "chain" }, { "script", "command_block" } },
        { { "sculpt" }, { "smooth", "smooth_stone" }, { "raise", "piston" }, { "lower", "hopper" }, { "flatten", "smooth_stone_slab" },
            { "erode", "gravel" }, { "fillgaps", "slime_ball" }, { "melt", "magma_block" }, { "roughen", "cobblestone" },
            { "blend", "mossy_cobblestone" }, { "weld", "anvil" }, { "deform", "clay_ball" }, { "gravity", "sand" },
            { "snowsmooth", "snowball" }, { "shatter", "amethyst_shard" } },
        { { "terrain" }, { "noise", "rooted_dirt" }, { "heightmap", "map" }, { "image", "painting" }, { "surface", "grass_block" },
            { "snow", "snow_block" } },
        { { "paint" }, { "paint", "brush" }, { "replace", "shears" }, { "draw", "feather" } },
        { { "scatter" }, { "scatter", "wheat_seeds" } },
        { { "line" }, { "catenary", "lead" }, { "surfacespline", "rail" }, { "sweep", "string" } },
    };

    private BrushToolLogic() {}

    /** Encodes the server-side block/parameter string for the active brush type. */
    public static String brushBlockSpec(EditorState st) {
        String block = st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock;
        if ("script".equals(st.brushType)) block = block + "|" + (st.brushScript == null ? "" : st.brushScript);
        if ("roughen".equals(st.brushType)) block = (st.roughenAdd ? "add" : "remove") + ":" + st.roughenMinFaces + ":" + st.roughenRatio;
        if ("scatter".equals(st.brushType)) block = (st.scatterAllCells ? "all" : "ground") + ":" + st.scatterEdge + ":" + block;
        if ("fluid".equals(st.brushType)) block = st.fluidKind == null ? "water" : st.fluidKind;
        if ("feature".equals(st.brushType)) block = st.featureId == null || st.featureId.isBlank() ? "minecraft:oak" : st.featureId;
        if ("deform".equals(st.brushType)) block = st.deformExpression == null || st.deformExpression.isBlank() ? "y-=0.2" : st.deformExpression;
        if ("structure".equals(st.brushType)) block = st.structureId == null || st.structureId.isBlank() ? "minecraft:igloo" : st.structureId;
        if ("image".equals(st.brushType)) block = (st.heightmapImage == null ? "" : st.heightmapImage) + "|" + st.imageDither + "|" + st.imagePalette;
        if ("heightmap".equals(st.brushType)) block = (st.heightmapImage == null ? "" : st.heightmapImage) + "|"
            + (st.heightmapMode == null ? "raise" : st.heightmapMode) + (st.heightmapRotate ? "|rotate" : "");
        return block;
    }

    /** Sends the current brush configuration packet to the server. */
    public static void reconfigureBrush(EditorState st) {
        int r = Math.max(1, st.brushRadius);
        int amt = Math.max(1, st.brushAmount);
        String mask = st.brushMask == null ? "" : st.brushMask.trim();
        GuiEditorPackets.configureBrush(st.brushType, brushBlockSpec(st), r, amt, mask);
    }

    /** Binds the active brush on the server and arms viewport drag painting. */
    public static void armBrushPaint(EditorState st) {
        reconfigureBrush(st);
        st.activateBrushPaintTool(st.brushType,
                st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock,
                Math.max(1, st.brushRadius));
    }

    /** Resolves the quick-tool brush family ({@code sculpt}, {@code terrain}, {@code paint}, {@code scatter}) or null. */
    public static String familyOf(String brushType) {
        if (brushType == null || brushType.isBlank()) return "sculpt";
        if ("feature".equals(brushType) || "structure".equals(brushType)) return null;
        for (String[][] g : BRUSH_GROUPS) {
            String fam = g[0][0];
            for (int i = 1; i < g.length; i++) {
                if (!brushType.equals(g[i][0])) continue;
                if ("line".equals(fam)) return null;
                return "form".equals(fam) ? "sculpt" : fam;
            }
        }
        return "sculpt";
    }
}
