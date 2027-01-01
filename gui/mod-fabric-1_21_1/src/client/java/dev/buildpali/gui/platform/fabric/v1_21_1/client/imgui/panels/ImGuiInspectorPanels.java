package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.LargeNumberFormatter;
import imgui.ImGui;
import imgui.ImVec2;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the Right Dock Inspector panels for aimed block properties/NBT and current selection bounds/distribution.
 */
final class ImGuiInspectorPanels {

    private boolean targetAdvancedOpen = false;

    void drawTarget(EditorState st, Consumer<String> openScreen) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockHitResult hit = ViewportRaycastManager.getCurrentHit();
        BlockPos held = st == null ? null : st.inspectorBlock;
        if (held == null && (hit == null || hit.getType() != HitResult.Type.BLOCK) || mc == null || mc.world == null) {
            ImGuiWidgets.note(tr("gui.panel.properties.none"));
            return;
        }
        BlockPos pos = held != null ? held : hit.getBlockPos();
        BlockState bs = mc.world.getBlockState(pos);
        String blockId = Registries.BLOCK.getId(bs.getBlock()).toString();
        ImVec2 bp = ImGui.getCursorScreenPos();
        ImGuiMinecraftOverlay.submitBlock(blockId, bp.x, bp.y + 1f, 16f);
        ImGui.dummy(18f, 18f);
        ImGui.sameLine(0, 4f);
        ImGuiWidgets.paragraph(txt(blockId.replace("minecraft:", "")));
        ImGuiWidgets.note(txt(pos.getX() + ", " + pos.getY() + ", " + pos.getZ()));
        for (var prop : bs.getProperties()) {
            float flipW = ImGui.calcTextSize("~").x + 2f * ImGui.getStyle().getFramePaddingX();
            ImGuiWidgets.valueRow(prop.getName(), String.valueOf(bs.get(prop)), flipW + 4f);
            ImGui.sameLine(0, 4f);
            if (smallButton("~" + "##flip_" + prop.getName())) {
                GuiEditorPackets.stateFlip(pos, prop.getName());
            }
        }
        if (mc.world.getBlockEntity(pos) != null) {
            ImGuiWidgets.note(tr("gui.panel.target.be_present"));
        }
        ImGui.spacing();
        if (actionTile("##tgt_nbt", GuiIconResources.icon16("code"),
            tr("gui.panel.properties.edit_be"), null, false)) {
            openScreen.accept(EditorScreenId.BLOCK_ENTITY_EDITOR.id);
        }

        boolean showAdvanced = st != null && st.alwaysShowAllOptions;
        if (!showAdvanced) {
            ImGui.spacing();
            if (ImGuiWidgets.disclosure("##padv_target", tr("gui.tools.advanced"), targetAdvancedOpen)) {
                targetAdvancedOpen = !targetAdvancedOpen;
            }
            showAdvanced = targetAdvancedOpen;
        }
        if (showAdvanced) {
            float hardness = bs.getHardness(mc.world, pos);
            float blast = bs.getBlock().getBlastResistance();
            int light = bs.getLuminance();
            ImGuiWidgets.note(tr("gui.panel.target.physical", hardness, blast, light));
            ImGuiWidgets.note(tr(bs.isOpaque() ? "gui.panel.target.opaque_yes" : "gui.panel.target.opaque_no"));
            if (smallButton(tr("gui.panel.target.count_in_sel") + "##tgt_cnt")) {
                GuiEditorPackets.bpCommand("selection count " + blockId);
            }
            NbtViewStore.View nbt = NbtViewStore.last();
            if (nbt != null && nbt.snbt() != null && !nbt.snbt().isBlank()) {
                ImGuiWidgets.paragraph(txt(nbt.snbt()));
            }
        }
    }

    void drawRegionInfo(EditorState st, Consumer<String> openScreen) {
        if (st == null || st.selectionPos1 == null || st.selectionPos2 == null) {
            ImGuiWidgets.note(tr("gui.panel.region.empty"));
            if (smallButton(tr("gui.panel.history.start_select") + "##reg_empty_sel")) openScreen.accept("quick.tool.select");
            return;
        }
        BlockPos p1 = st.selectionPos1;
        BlockPos p2 = st.selectionPos2;
        int w = Math.abs(p2.getX() - p1.getX()) + 1;
        int h = Math.abs(p2.getY() - p1.getY()) + 1;
        int d = Math.abs(p2.getZ() - p1.getZ()) + 1;
        long vol = (long) w * h * d;
        ImGuiWidgets.valueRow("Pos1", p1.getX() + ", " + p1.getY() + ", " + p1.getZ(), 0f);
        ImGuiWidgets.valueRow("Pos2", p2.getX() + ", " + p2.getY() + ", " + p2.getZ(), 0f);
        ImGuiWidgets.valueRow(tr("gui.panel.region.size"), w + " x " + h + " x " + d, 0f);
        ImGuiWidgets.valueRow(tr("gui.panel.region.blocks"), LargeNumberFormatter.format(vol), 0f);
        ImGui.spacing();
        if (actionTile("##reg_size", GuiIconResources.icon16("info"), tr("gui.panel.region.size"), "/bp selection info", false)) {
            SelectionCommandHelper.sendRegionSizeCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##reg_center", GuiIconResources.icon16("center"), tr("gui.panel.region.center"), "/bp selection info", false)) {
            SelectionCommandHelper.sendRegionCenterCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##reg_distr", GuiIconResources.icon16("filter_color"), tr("gui.panel.region.distr"), "/bp selection distribution", false)) {
            EditCommandHelper.sendRegionDistrCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##reg_ent_cnt", GuiIconResources.icon16("armor_stand"), tr("gui.sel.entities_count"), null, false)) {
            GuiEditorPackets.entityCount("all", 0, BlockPos.ORIGIN, true);
        }
    }
}
