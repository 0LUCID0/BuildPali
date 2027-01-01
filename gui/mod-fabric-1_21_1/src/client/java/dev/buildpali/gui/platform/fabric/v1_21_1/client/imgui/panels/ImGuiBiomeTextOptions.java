package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolIcons;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.type.ImInt;
import imgui.type.ImString;

import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.iconDragInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.stepperSliderInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders tool options for Biome Paint, Clentaminator, and 3D Block Text placement.
 */
final class ImGuiBiomeTextOptions {

    private final ImString biomeIdInput = new ImString("", 96);
    private final ImString textToolInput = new ImString("", 128);
    private final ImString textFontInput = new ImString("", 64);

    void drawBiome(EditorState st, String active, boolean horizontal, boolean showAdv, Predicate<String> invokeAction, Runnable drawSymmetry) {
        boolean isClent = "clentaminator".equals(active);

        if (horizontal) {
            if (!isClent) {
                String[] quickBiomes = {"plains", "forest", "cherry_grove", "desert", "taiga", "badlands"};
                String curShort = st.biomeToolId == null ? "plains" : st.biomeToolId.replace("minecraft:", "");
                int curIdx = 0;
                for (int i = 0; i < quickBiomes.length; i++) {
                    if (quickBiomes[i].equals(curShort)) { curIdx = i; break; }
                }
                if (smallButton(tr(quickBiomeKey(quickBiomes[curIdx])) + "##bio_cy_h")) {
                    st.biomeToolId = "minecraft:" + quickBiomes[(curIdx + 1) % quickBiomes.length];
                }
            } else {
                String[] cmodes = {"decorations", "terrain", "crops", "clear"};
                int curIdx = 0;
                for (int i = 0; i < cmodes.length; i++) {
                    if (cmodes[i].equals(st.clentMode)) { curIdx = i; break; }
                }
                if (smallButton(tr(clentModeKey(cmodes[curIdx])) + "##cm_cy_h")) {
                    st.clentMode = cmodes[(curIdx + 1) % cmodes.length];
                }
            }
            ImGui.sameLine(0, 4f);
            ImInt rad = new ImInt(Math.max(1, isClent ? st.clentRadius : st.biomeToolRadius));
            if (iconDragInt("bio_rad_h", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.panel.clent.radius"), rad, 1, 32, 46f)) {
                if (isClent) st.clentRadius = rad.get();
                else st.biomeToolRadius = rad.get();
            }
            return;
        }

        if (!isClent) {
            String curBiome = st.biomeToolId == null ? "minecraft:plains" : st.biomeToolId;
            if (!biomeIdInput.get().equals(curBiome)) biomeIdInput.set(curBiome);
            ImGuiWidgets.note(tr("gui.biome.select"));
            ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
            if (ImGui.inputText("##bio_id", biomeIdInput)) {
                st.biomeToolId = biomeIdInput.get();
            }
            if (smallButton(tr("gui.picker.all") + "##bio_pick_all") && invokeAction != null) {
                invokeAction.test("biome.picker_open");
            }
            String[] quickBiomes = {"plains", "forest", "cherry_grove", "desert", "taiga", "badlands"};
            for (int i = 0; i < quickBiomes.length; i++) {
                if (i > 0) ImGui.sameLine(0, 4f);
                String b = quickBiomes[i];
                String bid = "minecraft:" + b;
                boolean act = bid.equals(st.biomeToolId);
                if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(tr(quickBiomeKey(b)) + "##qb_" + b)) st.biomeToolId = bid;
                if (act) ImGui.popStyleColor();
            }
        } else {
            String[] cmodes = {"decorations", "terrain", "crops", "clear"};
            for (int i = 0; i < cmodes.length; i++) {
                if (i > 0) ImGui.sameLine(0, 4f);
                String cm = cmodes[i];
                boolean act = cm.equals(st.clentMode);
                if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(tr(clentModeKey(cm)) + "##cm_" + cm)) st.clentMode = cm;
                if (act) ImGui.popStyleColor();
            }
        }

        ImInt rad = new ImInt(Math.max(1, isClent ? st.clentRadius : st.biomeToolRadius));
        if (stepperSliderInt("bio_rad_v", tr("gui.panel.clent.radius"), rad, 1, 32)) {
            if (isClent) st.clentRadius = rad.get();
            else st.biomeToolRadius = rad.get();
        }

        if (!showAdv) return;
        ImGui.separator();
        if (!isClent) {
            if (smallButton(tr("gui.biome.apply") + "##bio_apply")) {
                GenCommandHelper.sendBiomeSetCommand(st.biomeToolId);
            }
        } else {
            ImInt dens = new ImInt(Math.max(1, Math.min(100, st.clentDensity)));
            if (stepperSliderInt("cl_dens", tr("gui.panel.clent.density"), dens, 1, 100)) st.clentDensity = dens.get();
            if (toggleSwitchRow("##cl_tall", tr("gui.panel.clent.tall"), st.clentTall)) st.clentTall = !st.clentTall;
            if (toggleSwitchRow("##cl_grown", tr("gui.panel.clent.grown"), st.clentGrown)) st.clentGrown = !st.clentGrown;
        }
        drawSymmetry.run();
    }

    void drawText(EditorState st, boolean horizontal, boolean showAdv, Runnable drawSymmetry) {
        if (!horizontal) {
            if (toggleSwitchRow("##txt_floor", tr("gui.panel.text.floor"), st.textToolFloor)) {
                st.textToolFloor = !st.textToolFloor;
            }
        } else {
            if (iconTile("##txt_fl_h", GuiIconResources.icon16("facing_dir"), 20f,
                tr(st.textToolFloor ? "gui.panel.text.floor" : "gui.panel.text.wall"), null, st.textToolFloor)) {
                st.textToolFloor = !st.textToolFloor;
            }
            ImGui.sameLine(0, 4f);
        }
        String cur = st.textToolText == null ? "" : st.textToolText;
        if (!textToolInput.get().equals(cur)) textToolInput.set(cur);
        ImGui.setNextItemWidth(horizontal ? 84f : Math.max(100f, ImGui.getContentRegionAvail().x));
        if (ImGui.inputText("##text_in", textToolInput)) {
            st.textToolText = textToolInput.get();
        }
        if (horizontal) {
            ImGui.sameLine(0, 4f);
            ImInt scl = new ImInt(Math.max(1, st.textToolScale));
            if (iconDragInt("txt_scl_h", GuiIconResources.icon16("expand"), tr("gui.panel.text.scale"), scl, 1, 16, 42f)) {
                st.textToolScale = scl.get();
            }
            return;
        }
        ImInt scl = new ImInt(Math.max(1, st.textToolScale));
        if (stepperSliderInt("txt_scl_v", tr("gui.panel.text.scale"), scl, 1, 16)) {
            st.textToolScale = scl.get();
        }

        if (!showAdv) return;
        ImGui.separator();
        ImInt dp = new ImInt(Math.max(1, st.textToolDepth));
        if (stepperSliderInt("txt_dep", tr("gui.panel.text.depth"), dp, 1, 16)) {
            st.textToolDepth = dp.get();
        }
        String curFont = st.textToolFont == null ? "pixel" : st.textToolFont;
        if (!textFontInput.get().equals(curFont)) textFontInput.set(curFont);
        ImGuiWidgets.note(tr("gui.text.font_label"));
        if (smallButton(tr("gui.panel.text.font_pixel") + "##tf_px")) st.textToolFont = "pixel";
        ImGui.sameLine(0, 4f);
        if (smallButton("SUIT##tf_su")) st.textToolFont = "suit";
        ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
        if (ImGui.inputText("##tf_in", textFontInput)) st.textToolFont = textFontInput.get();
        drawSymmetry.run();
    }

    private static String quickBiomeKey(String b) {
        return switch (b) {
            case "forest" -> "gui.biome.forest";
            case "cherry_grove" -> "gui.biome.cherry_grove";
            case "desert" -> "gui.biome.desert";
            case "taiga" -> "gui.biome.taiga";
            case "badlands" -> "gui.biome.badlands";
            default -> "gui.biome.plains";
        };
    }

    private static String clentModeKey(String m) {
        return switch (m) {
            case "terrain" -> "gui.panel.clent.mode.terrain";
            case "crops" -> "gui.panel.clent.mode.crops";
            case "clear" -> "gui.panel.clent.mode.clear";
            default -> "gui.panel.clent.mode.decorations";
        };
    }
}
