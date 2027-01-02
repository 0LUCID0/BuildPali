package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.core.platform.fabric.v1_21_1.service.SymmetryState;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.LayoutAudit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;

/**
 * Editor harness cases: blocks with a direction in the slices of the symmetry, its ghost against what is placed, and its number in the panel.
 */
public final class SymmetryCases {

    /** Name, slices, brush or shape, block, and what the named property is to the east, south, west, north of the middle. */
    private static final Object[][] TURNS = {
        {"stairs4", 4, false, "oak_stairs[facing=east,half=top]", "facing", "east", "south", "west", "north"},
        {"stairs8", 8, false, "oak_stairs[facing=east]", "facing", "east", "south", "west", "north"},
        {"stairs_brush", 8, true, "oak_stairs[facing=east]", "facing", "east", "south", "west", "north"},
        {"log8", 8, false, "oak_log[axis=x]", "axis", "x", "z", "x", "z"},
        {"door8", 8, true, "oak_door[half=upper,facing=north]", "facing", "north", "east", "south", "west"},
    };

    private static final Map<BlockPos, BlockState> shown = new HashMap<>();
    private static final List<String> problems = new ArrayList<>();
    private static BlockPos wasPos1, wasPos2;

    private SymmetryCases() {}

    public static void add(List<Case> cases) {
        for (Object[] one : TURNS) {
            cases.add(new Case("tool.symmetry_turns_" + one[0], 476, () -> { }, () -> place(one), () -> compare(one), 1));
        }
        cases.add(panel());
    }

    private static BlockPos middle() {
        return regionMin(476).add(6, 3, 6);
    }

    /** Puts the editor's symmetry on with its middle at {@code o}, as the panel does for a selection of that one block. */
    private static void symmetry(int slices, BlockPos o) {
        EditorState st = EditorState.get();
        wasPos1 = st.selectionPos1;
        wasPos2 = st.selectionPos2;
        st.selectionPos1 = st.selectionPos2 = o;
        st.symmetryRotation = slices;
        MirrorModeManager.sync();
    }

    private static void symmetryOff() {
        EditorState st = EditorState.get();
        st.symmetryRotation = 1;
        MirrorModeManager.sync();
        st.selectionPos1 = wasPos1;
        st.selectionPos2 = wasPos2;
    }

    private static void place(Object[] one) {
        EditorState st = EditorState.get();
        BlockPos o = middle(), at = o.add(4, 0, 0);
        String block = (String) one[3], toolWas = st.activeTool, typeWas = st.shapePreviewType, materialWas = st.shapePreviewMaterial;
        String brushTypeWas = st.brushType, brushBlockWas = st.brushBlock;
        int radiusWas = st.shapePreviewRadius, brushRadiusWas = st.brushRadius;
        boolean brush = (boolean) one[2], shapeWas = st.shapePreviewActive;
        symmetry((int) one[1], o);
        st.activeTool = brush ? "left_brush" : "shape";
        st.shapePreviewActive = !brush;
        st.brushType = st.shapePreviewType = "sphere";
        st.brushBlock = st.shapePreviewMaterial = block;
        st.brushRadius = 0;
        st.shapePreviewRadius = 1;
        GhostPreviewRenderer.invalidateCache();
        shown.clear();
        for (SymmetryState.Center copy : GhostPreviewRenderer.copies(at)) {   // what the ghost draws, by the parts that draw it
            for (long c : GhostPreviewRenderer.cells()) {
                shown.put(BlockPos.fromLong(c).add(copy.pos().getX(), copy.pos().getY(), copy.pos().getZ()), GhostBlockRenderer.shapeState(st, copy));
            }
        }
        if (brush) {
            GuiEditorPackets.configureBrush("sphere", block, 0, 1, "");
            GuiEditorPackets.strokeBegin();
            GuiEditorPackets.applyBrush(at, "");
            GuiEditorPackets.strokeEnd();
        } else {
            GuiEditorPackets.applyShape("sphere", block, 1, 1, at);
        }
        symmetryOff();
        st.activeTool = toolWas;
        st.shapePreviewActive = shapeWas;
        st.shapePreviewType = typeWas;
        st.shapePreviewMaterial = materialWas;
        st.brushType = brushTypeWas;
        st.brushBlock = brushBlockWas;
        st.brushRadius = brushRadiusWas;
        st.shapePreviewRadius = radiusWas;
        GhostPreviewRenderer.invalidateCache();
    }

    private static String compare(Object[] one) {
        return onServer(sv -> {
            BlockPos r = regionMin(476), o = middle();
            StringBuilder wrong = new StringBuilder();
            int placed = 0;
            for (BlockPos p : BlockPos.iterate(r, r.add(REGION - 1, REGION - 1, REGION - 1))) {
                BlockState is = sv.getOverworld().getBlockState(p), ghost = shown.getOrDefault(p, Blocks.AIR.getDefaultState());
                if (!is.isAir()) placed++;
                if (!is.equals(ghost) && wrong.length() < 400) wrong.append(" shown ").append(ghost).append(" but is ").append(is).append(';');
            }
            int[][] sides = {{4, 0}, {0, 4}, {-4, 0}, {0, -4}};
            for (int i = 0; i < 4; i++) value(sv.getOverworld().getBlockState(o.add(sides[i][0], 0, sides[i][1])), one, 5 + i, wrong);
            // between the quarter turns a block keeps the state it was given
            for (int[] d : (int) one[1] == 8 ? new int[][]{{3, 3}, {-3, 3}, {-3, -3}, {3, -3}} : new int[0][]) {
                value(sv.getOverworld().getBlockState(o.add(d[0], 0, d[1])), one, 5, wrong);
            }
            return wrong.isEmpty() && placed == shown.size() ? "PASS " + placed + " blocks of " + one[3] + " in " + one[1] + " slices, as the ghost showed them"
                : "FAIL " + placed + " blocks, " + shown.size() + " shown:" + wrong;
        }, "FAIL no server");
    }

    private static void value(BlockState is, Object[] one, int want, StringBuilder wrong) {
        Property<?> property = is.getBlock().getStateManager().getProperty((String) one[4]);
        String value = property == null ? "none" : is.get(property).toString();
        if (!value.equals(one[want])) wrong.append(' ').append(one[4]).append(" is ").append(value).append(", not ").append(one[want]).append(';');
    }

    private static String slices() {
        return MC.currentScreen instanceof EditorUiSurface scr ? scr.controlText("tool.slices") : "";
    }

    /** The number of slices by real clicks on its +: what the server gets, where the middle is, and pictures for a person. */
    private static Case panel() {
        return new Case("tool.symmetry_panel", 476,
            () -> { },
            () -> {
                MouseCases.begin();
                problems.clear();
                EditorState st = EditorState.get();
                BlockPos o = middle();
                int widthWas = ((EditorUiSurface) MC.currentScreen).leftDockWidth();
                MouseCases.step(4, () -> {
                    wasPos1 = st.selectionPos1;
                    wasPos2 = st.selectionPos2;
                    st.selectionPos1 = o.add(-2, 0, -2);
                    st.selectionPos2 = o.add(2, 0, 2);
                    st.activateShapeTool("sphere", "oak_stairs", 1, 1);
                    st.alwaysShowAllOptions = true;
                });
                for (int press = 0; press < 5; press++) {
                    MouseCases.step(3, () -> {
                        String[] at = slices().split(" ");
                        if (at.length != 3) {
                            problems.add("no number of slices to press: " + slices());
                            return;
                        }
                        double s = (double) MC.getWindow().getFramebufferWidth() / imgui.ImGui.getIO().getDisplaySizeX();
                        SelectionCases.moveCursor(Double.parseDouble(at[1]) * s, Double.parseDouble(at[2]) * s);
                    });
                    MouseCases.step(3, () -> MouseCases.button(0, true));
                    MouseCases.step(3, () -> MouseCases.button(0, false));
                }
                MouseCases.step(10, () -> {
                    SymmetryState.Mirror on = onServer(sv -> SymmetryState.get(MC.player.getUuid()), null);
                    if (on == null || on.rot() != 6 || on.origin().getX() != o.getX() || on.origin().getZ() != o.getZ()) {
                        problems.add("the server has " + on + ", not six slices about " + o);
                    }
                });
                String languageWas = MC.getLanguageManager().getLanguage();
                for (String language : new String[]{"en_us", "ko_kr"}) {
                    for (int width : new int[]{130, widthWas}) {
                        MouseCases.step(4, () -> {
                            LayoutAudit.setLanguage(MC, language);
                            ((EditorUiSurface) MC.currentScreen).setLeftDockWidth(width);
                        });
                        MouseCases.step(20, () -> screenshot("editor-test-slices-" + language + "-" + width + ".png"));
                    }
                }
                MouseCases.step(4, () -> {
                    LayoutAudit.setLanguage(MC, languageWas);
                    st.alwaysShowAllOptions = false;
                    st.deactivateActiveTool();
                    symmetryOff();
                });
                MouseCases.step(10, () -> {
                    if (onServer(sv -> SymmetryState.get(MC.player.getUuid()) != null, true)) problems.add("one slice did not turn it off");
                });
            },
            () -> { },
            MouseCases::run,
            () -> problems.isEmpty() ? "PASS five clicks on + gave the server six slices about the middle of the selection, one slice turned it off"
                : "FAIL " + problems, 0);
    }
}
