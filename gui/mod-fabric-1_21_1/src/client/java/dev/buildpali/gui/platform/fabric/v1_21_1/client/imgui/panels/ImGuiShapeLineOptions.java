package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import net.minecraft.util.math.BlockPos;
import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LastToolEdit;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.ShapeCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.SlopeToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolIcons;
import imgui.ImGui;
import imgui.type.ImFloat;
import imgui.type.ImInt;

import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.iconDragInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.stepperSliderFloat;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.stepperSliderInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders geometry tool options for shapes, lines, catenary curves, gradients, sweeps, and spline paths.
 */
final class ImGuiShapeLineOptions {

    private ImGuiShapeLineOptions() {}

    static void drawShape(EditorState st, boolean horizontal, boolean showAdv, Runnable drawSymmetry) {
        String curRaw = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
        boolean hollow = curRaw.startsWith("h");
        String baseShape = hollow ? curRaw.substring(1) : curRaw;

        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.shapePreviewRadius));
            if (iconDragInt("shape_rad", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.shapeRadius()), 52f)) {
                st.shapePreviewRadius = rad.get();
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##sh_hol_h", GuiIconResources.icon16("hollow"), 20f, tr("gui.panel.edit.btn_hollow"), null, hollow)) {
                String nextType = hollow ? baseShape : ("h" + baseShape);
                st.shapePreviewType = nextType;
                st.activateShapeTool(nextType, CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
            }
            return;
        }

        ImInt rad = new ImInt(Math.max(1, st.shapePreviewRadius));
        if (stepperSliderInt("shape_rad", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.shapeRadius()))) {
            st.shapePreviewRadius = rad.get();
        }
        if (toggleSwitchRow("##sh_hol_v", tr("gui.panel.edit.btn_hollow"), hollow)) {
            String nextType = hollow ? baseShape : ("h" + baseShape);
            st.shapePreviewType = nextType;
            st.activateShapeTool(nextType, CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
        }

        if (showAdv) {
            ImInt h = new ImInt(Math.max(1, (int) Math.round(st.shapePreviewHeight)));
            if (stepperSliderInt("shape_h", tr("gui.panel.gen.maze_height"), h, 1, 128)) {
                st.shapePreviewHeight = h.get();
            }
            if (actionTile("##sh_place", GuiIconResources.icon16("place"), tr("gui.shape.place_crosshair"), "/bp generate " + st.shapePreviewType, false)) {
                ShapeCommandHelper.sendShapeCommand(st.shapePreviewType, CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
            }
            drawSymmetry.run();
        }
    }

    static void drawLine(
        EditorState st,
        String active,
        boolean horizontal,
        boolean showAdv,
        Consumer<String> openScreen,
        Predicate<String> invokeAction,
        Runnable drawSymmetry
    ) {
        String activeMode = ("left_brush".equals(active) && "sweep".equals(st.brushType)) ? "sweep" : active;

        if (horizontal) {
            if ("slope".equals(activeMode)) {
                ImGuiSlopeOptions.drawWidth(st, true);
            } else if ("gradient".equals(activeMode)) {
                ImInt steps = new ImInt(Math.max(2, st.gradientSteps));
                if (iconDragInt("ln_grd_h", GuiIconResources.icon16("gradient"), tr("gui.panel.gradient.steps"), steps, 2, 16, 46f)) {
                    st.gradientSteps = steps.get();
                }
            } else {
                ImInt th = new ImInt("catenary".equals(activeMode) ? st.catenaryThickness
                    : ("sweep".equals(activeMode) ? Math.max(1, st.brushRadius) : Math.max(0, st.pathThickness)));
                int minTh = "sweep".equals(activeMode) ? 1 : 0;
                int maxTh = "sweep".equals(activeMode) ? 32 : 16;
                if (iconDragInt("ln_thk_h", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.line.thickness"), th, minTh, maxTh, 46f)) {
                    if ("catenary".equals(activeMode)) st.catenaryThickness = th.get();
                    else if ("sweep".equals(activeMode)) {
                        st.brushRadius = Math.max(1, th.get());
                        BrushToolLogic.reconfigureBrush(st);
                    } else st.pathThickness = th.get();
                }
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##ln_rst_h", GuiIconResources.icon16("deselect"), 20f, tr("gui.line.reset_points"), null, false)) {
                resetLinePoints(st);
            }
            if ("path".equals(activeMode)) {
                ImGui.sameLine(0, 4f);
                if (iconTile("##path_build_h", GuiIconResources.icon16("play"), 20f,
                    tr("gui.panel.path.build"), "/bp tool brush spline", false)) {
                    invokeAction.test("panel.path.build");
                }
            }
            return;
        }

        if ("slope".equals(activeMode)) {
            ImGuiSlopeOptions.draw(st);
        } else if ("catenary".equals(activeMode)) {
            ImInt th = new ImInt(Math.max(0, st.catenaryThickness));
            if (stepperSliderInt("ln_thk_c", tr("gui.line.thickness"), th, 0, 12)) st.catenaryThickness = th.get();
        } else if ("sweep".equals(activeMode)) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (stepperSliderInt("ln_thk_s", tr("gui.line.thickness_radius"), rad, 1, 32)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
        } else if ("gradient".equals(activeMode)) {
            ImInt steps = new ImInt(Math.max(2, st.gradientSteps));
            if (stepperSliderInt("ln_grad_steps", tr("gui.panel.gradient.steps"), steps, 2, 16)) st.gradientSteps = steps.get();
        } else {
            ImInt th = new ImInt(Math.max(0, st.pathThickness));
            boolean flat = "path".equals(activeMode) && st.pathFlat;
            if (stepperSliderInt("ln_thk_p", tr(flat ? "gui.panel.path.depth" : "gui.line.thickness"), th, 0, 16)) st.pathThickness = th.get();
            if ("path".equals(activeMode)) drawFlatPath(st);
        }

        if (smallButton(tr("gui.line.reset_points") + "##ln_rst_v")) {
            resetLinePoints(st);
        }
        if ("path".equals(activeMode)) {
            if (ImGuiWidgets.primaryButton(tr("gui.panel.path.build") + "##path_build_v")) {
                invokeAction.test("panel.path.build");
            }
        }

        if (!showAdv) return;
        ImGui.separator();
        if ("gradient".equals(activeMode)) {
            if (smallButton(tr("gui.line.multi_gradient_btn") + "##open_mg")) {
                openScreen.accept(EditorScreenId.MULTI_GRADIENT.id);
            }
            if (toggleSwitchRow("##gr_sph", tr("gui.line.gradient_sphere"), st.gradientSphere)) st.gradientSphere = !st.gradientSphere;
            if (toggleSwitchRow("##gr_dit", tr("gui.panel.gradient_tool.dither"), st.gradientDither)) st.gradientDither = !st.gradientDither;
            if (toggleSwitchRow("##gr_fil", tr("gui.panel.gradient_tool.fill"), st.gradientFill)) st.gradientFill = !st.gradientFill;
        } else if ("catenary".equals(activeMode)) {
            ImFloat slack = new ImFloat((float) st.catenarySlack);
            if (stepperSliderFloat("cat_slack", tr("gui.line.catenary_slack"), slack, 0.1f, 8.0f, "%.1f")) {
                st.catenarySlack = slack.get();
            }
        } else if ("path".equals(activeMode)) {
            ImFloat ten = new ImFloat((float) st.pathTension);
            if (stepperSliderFloat("path_ten", tr("gui.panel.path.tension"), ten, 0.0f, 1.0f, "%.2f")) {
                st.pathTension = ten.get();
            }
            ImGuiWidgets.note(tr("gui.line.surface_make", st.pathPoints.size()));
            String surface = ImGuiWidgets.choice("st", new String[]{"smart", "flat", "bezier", "catmull"}, st.surfaceType, v -> tr("gui.line.surface." + v));
            if (surface != null) st.surfaceType = surface;
            if (!st.pathPoints.isEmpty() && smallButton(tr("gui.line.surface_fill") + "##surf_go")) {
                List<BlockPos> points = new ArrayList<>(st.pathPoints);
                LastToolEdit.run(() -> GuiEditorPackets.surface(points, CurrentMaterial.get(),
                    Math.max(1, st.pathThickness), st.surfaceType));
            }
        }
        drawSymmetry.run();
    }

    private static void drawFlatPath(EditorState st) {
        if (toggleSwitchRow("##path_flat", tr("gui.panel.path.flat"), st.pathFlat)) st.pathFlat = !st.pathFlat;
        if (!st.pathFlat) return;
        ImInt start = new ImInt(st.pathWidth), end = new ImInt(st.pathEndWidth);
        if (stepperSliderInt("path_w0", tr("gui.panel.path.width_start"), start, 1, SlopeToolLogic.MAX_WIDTH)) {
            // both ends go together until the end has a width of its own
            if (st.pathEndWidth == st.pathWidth) st.pathEndWidth = Math.clamp(start.get(), 1, SlopeToolLogic.MAX_WIDTH);
            st.pathWidth = Math.clamp(start.get(), 1, SlopeToolLogic.MAX_WIDTH);
        } else if (stepperSliderInt("path_w1", tr("gui.panel.path.width_end"), end, 1, SlopeToolLogic.MAX_WIDTH)) {
            st.pathEndWidth = Math.clamp(end.get(), 1, SlopeToolLogic.MAX_WIDTH);
        }
        if (toggleSwitchRow("##path_ground", tr("gui.panel.path.ground"), st.pathGround)) st.pathGround = !st.pathGround;
        if (toggleSwitchRow("##path_smooth", tr("gui.panel.path.smooth"), st.pathSmooth)) st.pathSmooth = !st.pathSmooth;
    }

    private static void resetLinePoints(EditorState st) {
        st.lineStart = null;
        st.catenaryStart = null;
        st.gradientA = null;
        st.pathPoints.clear();
        st.slopeStart = null;
    }
}
