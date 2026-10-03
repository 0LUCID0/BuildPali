package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.deform.DeformStudioSection;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

public class OperationsPanelView {

    public static void buildOperationsView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 편집 도구: 대상 패턴만 정하고 채우기/비우기.
        content.child(infoLabel(Text.translatable("gui.panel.edit.fill_pattern").getString()));
        var state = WorldEditorPanelState.get();
        String initialPat = (state != null) ? state.buildPatternExpr() : "stone";
        var patBox = Components.textBox(Sizing.fill(100), initialPat);
        content.child(w(patBox));
        content.child(fullWidthBtn(Text.translatable("gui.pattern.btn.open_editor").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openPatternModal();
        }));
        content.child(fullWidthBtn("🔄 " + Text.translatable("gui.replace_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openBlockReplaceModal();
        }));
        content.child(fullWidthBtn("📐 " + Text.translatable("gui.deform_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openDeformStudioModal();
        }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_fill").getString(), b -> EditCommandHelper.sendSetCommand(patBox.getText()),
            Text.translatable("gui.panel.edit.btn_air").getString(), b -> EditCommandHelper.sendSetCommand("air")
        ));

        // ── 구조 및 프레임 (Structure & Frames) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.structure_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_walls").getString(), b -> EditCommandHelper.sendWallsCommand(patBox.getText().trim()),
            Text.translatable("gui.panel.edit.btn_faces").getString(), b -> EditCommandHelper.sendFacesCommand(patBox.getText().trim())
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_outline").getString(), b -> EditCommandHelper.sendOutlineCommand(patBox.getText().trim()),
            Text.translatable("gui.panel.edit.btn_center").getString(), b -> EditCommandHelper.sendCenterCommand(patBox.getText().trim())
        ));
        final int[] hollowThickness = {1};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.hollow_thickness").getString(), 1, 10, 1, v -> hollowThickness[0] = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.btn_hollow").getString(), b -> EditCommandHelper.sendHollowCommand(hollowThickness[0])));

        // ── 치환 및 리맵 (Replace / Swap / Remap) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.replace").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.edit.replace_from").getString()));
        var fromBox = Components.textBox(Sizing.fill(100), "stone");
        content.child(w(fromBox));
        content.child(infoLabel(Text.translatable("gui.panel.edit.replace_to").getString()));
        var toBox = Components.textBox(Sizing.fill(100), "dirt");
        content.child(w(toBox));

        // Quick Crosshair Pick & Common Presets
        content.child(halfBtnRow(
            "⌖ " + Text.translatable("gui.panel.edit.pick_from_crosshair").getString(), b -> {
                BlockPos target = CommandContextHelper.getCrosshairTarget();
                var mc = MinecraftClient.getInstance();
                if (target != null && mc.world != null) {
                    String id = Registries.BLOCK.getId(mc.world.getBlockState(target).getBlock()).toString();
                    fromBox.setText(id);
                }
            },
            "⌖ " + Text.translatable("gui.panel.edit.pick_to_crosshair").getString(), b -> {
                BlockPos target = CommandContextHelper.getCrosshairTarget();
                var mc = MinecraftClient.getInstance();
                if (target != null && mc.world != null) {
                    String id = Registries.BLOCK.getId(mc.world.getBlockState(target).getBlock()).toString();
                    toBox.setText(id);
                }
            }
        ));
        content.child(halfBtnRow(
            "Stone ➔ Deepslate", b -> { fromBox.setText("stone"); toBox.setText("deepslate"); },
            "Oak ➔ Spruce", b -> { fromBox.setText("oak_planks"); toBox.setText("spruce_planks"); }
        ));
        content.child(halfBtnRow(
            "Grass ➔ Moss", b -> { fromBox.setText("grass_block"); toBox.setText("moss_block"); },
            "Sand ➔ Terracotta", b -> { fromBox.setText("sand"); toBox.setText("orange_terracotta"); }
        ));

        final int[] replaceRadius = {0}; // 0 = selection, >0 = sphere at crosshair
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.replace_radius_label").getString(), 0, 32, 0, v -> replaceRadius[0] = v));

        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_replace").getString(), b -> {
                String from = fromBox.getText().trim();
                String to = toBox.getText().trim();
                if (replaceRadius[0] > 0) {
                    EditCommandHelper.sendReplaceNearCommand(replaceRadius[0], from, to, CommandContextHelper.getCrosshairTarget());
                } else {
                    EditCommandHelper.sendReplaceCommand(from, to);
                }
            },
            Text.translatable("gui.panel.edit.btn_type_replace").getString(), b -> {
                String to = toBox.getText().trim();
                String typeTo = to.startsWith("^") ? to : "^" + to;
                if (replaceRadius[0] > 0) {
                    EditCommandHelper.sendReplaceNearCommand(replaceRadius[0], fromBox.getText().trim(), typeTo, CommandContextHelper.getCrosshairTarget());
                } else {
                    EditCommandHelper.sendReplaceCommand(fromBox.getText().trim(), typeTo);
                }
            }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_swap").getString(), b -> EditCommandHelper.sendSwapCommand(fromBox.getText().trim(), toBox.getText().trim()),
            Text.translatable("gui.panel.edit.btn_remap").getString(), b -> EditCommandHelper.sendRemapCommand(fromBox.getText().trim(), toBox.getText().trim())
        ));

        // Palette Replace
        content.child(sectionHeader(Text.translatable("gui.panel.edit.palette_replace").getString()));
        var pairsBox = Components.textBox(Sizing.fill(100), "stone>andesite; dirt>coarse_dirt");
        pairsBox.setMaxLength(380);
        content.child(w(pairsBox));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.palette_replace.apply").getString(),
            b -> GuiEditorPackets.paletteReplace(pairsBox.getText())));

        // ── 환경 및 생태계 (Environment & Nature) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.nature_header").getString()));
        content.child(fullWidthBtn("\uD83C\uDF32 " + Text.translatable("gui.scatter_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openScatterStudioModal();
        }));
        // percent, as /bp edit flora takes it; a forest takes a tenth of it (50 -> 5 %, forest's own default)
        final int[] floraDensity = {50};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.flora_density").getString(), 10, 100, 50, v -> floraDensity[0] = v));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_flora").getString(), b -> EditCommandHelper.sendFloraCommand(floraDensity[0]),
            Text.translatable("gui.panel.edit.btn_forest").getString(), b -> EditCommandHelper.sendForestCommand("oak", floraDensity[0] / 10.0)
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_green").getString(), b -> EditCommandHelper.sendGreenCommand(),
            Text.translatable("gui.panel.edit.btn_snow").getString(), b -> EditCommandHelper.sendSnowCommand()
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_thaw").getString(), b -> EditCommandHelper.sendThawCommand(),
            Text.translatable("gui.panel.edit.btn_lay").getString(), b -> EditCommandHelper.sendLayCommand(patBox.getText().trim())
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.btn_fall").getString(), b -> EditCommandHelper.sendFallCommand()));

        // ── 지형 및 복구 (Terrain & Fix) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.terrain_header").getString()));
        final int[] smoothIter = {2};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.smooth_iter").getString(), 1, 10, 2, v -> smoothIter[0] = v));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.terrain.mode.smooth").getString(), b -> EditCommandHelper.sendSmoothCommand(smoothIter[0]),
            Text.translatable("gui.panel.edit.btn_naturalize").getString(), b -> EditCommandHelper.sendNaturalizeCommand()
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_regen").getString(), b -> EditCommandHelper.sendRegenCommand(),
            Text.translatable("gui.panel.edit.btn_fixblocks").getString(), b -> EditCommandHelper.sendFixBlocksCommand()
        ));

        // Distort Selection
        content.child(sectionHeader(Text.translatable("gui.panel.edit.distort").getString()));
        final int[] distort = {2, 8};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.distort.strength").getString(), 1, 8, 2, v -> distort[0] = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.distort.scale").getString(), 2, 64, 8, v -> distort[1] = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.distort.apply").getString(),
            b -> GuiEditorPackets.distort(distort[0], distort[1])));

        // Shatter
        content.child(sectionHeader(Text.translatable("gui.panel.edit.shatter").getString()));
        final int[] shatter = {12, 1};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.shatter.pieces").getString(), 2, 64, 12, v -> shatter[0] = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.shatter.crack").getString(), 1, 4, 1, v -> shatter[1] = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.shatter.apply").getString(),
            b -> GuiEditorPackets.shatter(shatter[0], shatter[1])));

        // ── 수식 기반 기하 변형 (Parametric Math Deform with 3D View & LaTeX) ──
        content.child(DeformStudioSection.buildSection(onRebuild));

        // Autoshade
        content.child(sectionHeader(Text.translatable("gui.panel.edit.autoshade").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.edit.autoshade.palette").getString()));
        var shadeBox = Components.textBox(Sizing.fill(100), "deepslate,cobblestone,stone,andesite,diorite");
        shadeBox.setMaxLength(240);
        content.child(w(shadeBox));
        String[] lights = { "up", "north", "east", "south", "west" };
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.edit.autoshade.up").getString(),
            Text.translatable("gui.panel.edit.autoshade.north").getString(),
            Text.translatable("gui.panel.edit.autoshade.east").getString(),
            Text.translatable("gui.panel.edit.autoshade.south").getString(),
            Text.translatable("gui.panel.edit.autoshade.west").getString()
        }, i -> GuiEditorPackets.autoshade(shadeBox.getText().trim(), lights[Math.min(i, lights.length - 1)])));

        // ── 조명 및 월드 유틸리티 (Lighting & Utilities) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.light_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.btn_relight").getString(), b -> EditCommandHelper.sendRelightCommand(),
            Text.translatable("gui.panel.edit.btn_removelight").getString(), b -> EditCommandHelper.sendRemoveLightingCommand()
        ));
        final int[] butcherRadius = {30};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.butcher_radius").getString(), 5, 100, 30, v -> butcherRadius[0] = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.btn_butcher").getString(), b -> EditCommandHelper.sendButcherCommand(butcherRadius[0])));

        // Physics & Settings
        var es = EditorState.get();
        content.child(leverRow(Text.translatable("gui.panel.edit.physics").getString(), () -> es.physicsEnabled, v -> {
            es.physicsEnabled = v;
            GuiEditorPackets.op("physics", "", 1, v ? "on" : "off", "");
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.side_effects").getString(),
            b -> GuiEditorPackets.bpCommand("util perf")));
        ShapePanelView.buildGenerateSection(content, onRebuild);
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD)));
    }
}
