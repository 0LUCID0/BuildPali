package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public class OperationsPanelView {

    public static void buildOperationsView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 편집 도구: 대상 패턴만 정하고 채우기/비우기.
        content.child(MaterialFieldView.create());
        FlowLayout topOps = iconRow(3);
        topOps.child(w(squareIconBtn(GuiIconResources.REPLACE, 22, "panel.edit.replace_modal",
            Text.translatable("gui.replace_modal.open_btn"), b -> {
                if (mainScreen != null) mainScreen.modals().openBlockReplaceModal();
            })));
        topOps.child(w(squareIconBtn(GuiIconResources.DISTORT, 22, "panel.edit.deform_modal",
            Text.translatable("gui.deform_modal.open_btn"), b -> {
                if (mainScreen != null) mainScreen.modals().openDeformStudioModal();
            })));
        topOps.child(w(squareIconBtn(GuiIconResources.FILL, 22, "panel.edit.fill",
            Text.translatable("gui.panel.edit.btn_fill"), b -> EditCommandHelper.sendSetCommand(CurrentMaterial.get()))));
        topOps.child(w(squareIconBtn(GuiIconResources.AIR, 22, "panel.edit.air",
            Text.translatable("gui.panel.edit.btn_air"), b -> EditCommandHelper.sendSetCommand("air"))));
        content.child(topOps);

        // ── 구조 및 프레임 (Structure & Frames) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.structure_header").getString()));
        final int[] hollowThickness = {1};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.hollow_thickness").getString(), 1, 10, 1, v -> hollowThickness[0] = v));
        FlowLayout structRow = iconRow(3);
        structRow.child(w(squareIconBtn(GuiIconResources.WALL, 22, "panel.edit.walls",
            Text.translatable("gui.panel.edit.btn_walls"), b -> EditCommandHelper.sendWallsCommand(CurrentMaterial.get()))));
        structRow.child(w(squareIconBtn(GuiIconResources.FACES, 22, "panel.edit.faces",
            Text.translatable("gui.panel.edit.btn_faces"), b -> EditCommandHelper.sendFacesCommand(CurrentMaterial.get()))));
        structRow.child(w(squareIconBtn(GuiIconResources.OUTLINE, 22, "panel.edit.outline",
            Text.translatable("gui.panel.edit.btn_outline"), b -> EditCommandHelper.sendOutlineCommand(CurrentMaterial.get()))));
        structRow.child(w(squareIconBtn(GuiIconResources.CENTER, 22, "panel.edit.center",
            Text.translatable("gui.panel.edit.btn_center"), b -> EditCommandHelper.sendCenterCommand(CurrentMaterial.get()))));
        structRow.child(w(squareIconBtn(GuiIconResources.HOLLOW, 22, "panel.edit.hollow",
            Text.translatable("gui.panel.edit.btn_hollow"), b -> EditCommandHelper.sendHollowCommand(hollowThickness[0]))));
        content.child(structRow);

        // ── 치환 및 리맵 (Replace / Swap / Remap) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.replace").getString()));
        final String[] replaceFrom = { "stone" };
        final String[] replaceTo = { "dirt" };

        content.child(infoLabel(Text.translatable("gui.panel.edit.replace_from").getString()));
        FlowLayout fromRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        fromRow.gap(3);
        fromRow.verticalAlignment(VerticalAlignment.CENTER);
        FlowLayout fromField = MaterialFieldView.createBound(null, "edit.replace_from",
            () -> replaceFrom[0], v -> replaceFrom[0] = v);
        fromField.horizontalSizing(Sizing.expand());
        fromRow.child(fromField);
        fromRow.child(w(squareIconBtn(GuiIconResources.EYEDROPPER, 18, "panel.edit.pick_from",
            Text.translatable("gui.panel.edit.pick_from_crosshair"), b -> {
                BlockPos target = CommandContextHelper.getCrosshairTarget();
                var mc = MinecraftClient.getInstance();
                if (target != null && mc.world != null) {
                    replaceFrom[0] = Registries.BLOCK.getId(mc.world.getBlockState(target).getBlock()).toString();
                }
            })));
        content.child(fromRow);

        content.child(infoLabel(Text.translatable("gui.panel.edit.replace_to").getString()));
        FlowLayout toRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        toRow.gap(3);
        toRow.verticalAlignment(VerticalAlignment.CENTER);
        FlowLayout toField = MaterialFieldView.createBound(null, "edit.replace_to",
            () -> replaceTo[0], v -> replaceTo[0] = v);
        toField.horizontalSizing(Sizing.expand());
        toRow.child(toField);
        toRow.child(w(squareIconBtn(GuiIconResources.EYEDROPPER, 18, "panel.edit.pick_to",
            Text.translatable("gui.panel.edit.pick_to_crosshair"), b -> {
                BlockPos target = CommandContextHelper.getCrosshairTarget();
                var mc = MinecraftClient.getInstance();
                if (target != null && mc.world != null) {
                    replaceTo[0] = Registries.BLOCK.getId(mc.world.getBlockState(target).getBlock()).toString();
                }
            })));
        content.child(toRow);

        FlowLayout repPresets = iconRow(3);
        Object[][] rPresets = {
            {"stone_deepslate", Items.STONE, Items.DEEPSLATE, "stone", "deepslate", "Stone \u2192 Deepslate"},
            {"oak_spruce", Items.OAK_PLANKS, Items.SPRUCE_PLANKS, "oak_planks", "spruce_planks", "Oak \u2192 Spruce"},
            {"grass_moss", Items.GRASS_BLOCK, Items.MOSS_BLOCK, "grass_block", "moss_block", "Grass \u2192 Moss"},
            {"sand_terracotta", Items.SAND, Items.ORANGE_TERRACOTTA, "sand", "orange_terracotta", "Sand \u2192 Terracotta"}
        };
        for (Object[] rp : rPresets) {
            String key = (String) rp[0];
            Item iFrom = (Item) rp[1];
            Item iTo = (Item) rp[2];
            String fId = (String) rp[3];
            String tId = (String) rp[4];
            String tip = (String) rp[5];
            var rpBtn = Components.button(Text.empty(), b -> {
                replaceFrom[0] = fId;
                replaceTo[0] = tId;
            });
            size(rpBtn, Sizing.fixed(22), Sizing.fixed(22));
            GuiIconResources.styleDualItemSquareButton(rpBtn, new ItemStack(iFrom), new ItemStack(iTo));
            w(rpBtn).id("panel.edit.replace_preset." + key);
            tooltip(rpBtn, Text.literal(tip));
            repPresets.child(w(rpBtn));
        }
        content.child(repPresets);

        final int[] replaceRadius = {0}; // 0 = selection, >0 = sphere at crosshair
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.replace_radius_label").getString(), 0, 32, 0, v -> replaceRadius[0] = v));

        FlowLayout replaceOps = iconRow(3);
        replaceOps.child(w(squareIconBtn(GuiIconResources.REPLACE, 22, "panel.edit.replace",
            Text.translatable("gui.panel.edit.btn_replace"), b -> {
                String from = replaceFrom[0].trim();
                String to = replaceTo[0].trim();
                if (replaceRadius[0] > 0) {
                    EditCommandHelper.sendReplaceNearCommand(replaceRadius[0], from, to, CommandContextHelper.getCrosshairTarget());
                } else {
                    EditCommandHelper.sendReplaceCommand(from, to);
                }
            })));
        replaceOps.child(w(squareIconBtn(GuiIconResources.TAG, 22, "panel.edit.type_replace",
            Text.translatable("gui.panel.edit.btn_type_replace"), b -> {
                String to = replaceTo[0].trim();
                String typeTo = to.startsWith("^") ? to : "^" + to;
                if (replaceRadius[0] > 0) {
                    EditCommandHelper.sendReplaceNearCommand(replaceRadius[0], replaceFrom[0].trim(), typeTo, CommandContextHelper.getCrosshairTarget());
                } else {
                    EditCommandHelper.sendReplaceCommand(replaceFrom[0].trim(), typeTo);
                }
            })));
        replaceOps.child(w(squareIconBtn(GuiIconResources.SWAP, 22, "panel.edit.swap",
            Text.translatable("gui.panel.edit.btn_swap"), b -> EditCommandHelper.sendSwapCommand(replaceFrom[0].trim(), replaceTo[0].trim()))));
        replaceOps.child(w(squareIconBtn(GuiIconResources.EQUALIZE, 22, "panel.edit.remap",
            Text.translatable("gui.panel.edit.btn_remap"), b -> EditCommandHelper.sendRemapCommand(replaceFrom[0].trim(), replaceTo[0].trim()))));
        content.child(replaceOps);

        // ── 환경 및 생태계 (Environment & Nature) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.nature_header").getString()));
        // percent, as /bp edit flora takes it; a forest takes a tenth of it (50 -> 5 %, forest's own default)
        final int[] floraDensity = {50};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.flora_density").getString(), 10, 100, 50, v -> floraDensity[0] = v));
        FlowLayout natureOps = iconRow(3);
        natureOps.child(w(squareIconBtn(GuiIconResources.SPRAY, 22, "panel.edit.scatter_modal",
            Text.translatable("gui.scatter_modal.open_btn"), b -> {
                if (mainScreen != null) mainScreen.modals().openScatterStudioModal();
            })));
        natureOps.child(w(squareIconBtn(GuiIconResources.GROW, 22, "panel.edit.flora",
            Text.translatable("gui.panel.edit.btn_flora"), b -> EditCommandHelper.sendFloraCommand(floraDensity[0]))));
        natureOps.child(w(squareIconBtn(GuiIconResources.TREE, 22, "panel.edit.forest",
            Text.translatable("gui.panel.edit.btn_forest"), b -> EditCommandHelper.sendForestCommand("oak", floraDensity[0] / 10.0))));
        natureOps.child(w(squareIconBtn(GuiIconResources.SURFACE, 22, "panel.edit.green",
            Text.translatable("gui.panel.edit.btn_green"), b -> EditCommandHelper.sendGreenCommand())));
        natureOps.child(w(squareIconBtn(GuiIconResources.SNOWFLAKE, 22, "panel.edit.snow",
            Text.translatable("gui.panel.edit.btn_snow"), b -> EditCommandHelper.sendSnowCommand())));
        natureOps.child(w(squareIconBtn(GuiIconResources.THAW, 22, "panel.edit.thaw",
            Text.translatable("gui.panel.edit.btn_thaw"), b -> EditCommandHelper.sendThawCommand())));
        natureOps.child(w(squareIconBtn(GuiIconResources.LAY, 22, "panel.edit.lay",
            Text.translatable("gui.panel.edit.btn_lay"), b -> EditCommandHelper.sendLayCommand(CurrentMaterial.get()))));
        natureOps.child(w(squareIconBtn(GuiIconResources.FALL, 22, "panel.edit.fall",
            Text.translatable("gui.panel.edit.btn_fall"), b -> EditCommandHelper.sendFallCommand())));
        content.child(natureOps);

        // ── 지형 및 복구 (Terrain & Fix) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.terrain_header").getString()));
        final int[] smoothIter = {2};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.smooth_iter").getString(), 1, 10, 2, v -> smoothIter[0] = v));
        FlowLayout terrainOps = iconRow(3);
        terrainOps.child(w(squareIconBtn(GuiIconResources.SMOOTH, 22, "panel.edit.smooth",
            Text.translatable("gui.panel.terrain.mode.smooth"), b -> EditCommandHelper.sendSmoothCommand(smoothIter[0]))));
        terrainOps.child(w(squareIconBtn(GuiIconResources.NATURALIZE, 22, "panel.edit.naturalize",
            Text.translatable("gui.panel.edit.btn_naturalize"), b -> EditCommandHelper.sendNaturalizeCommand())));
        terrainOps.child(w(squareIconBtn(GuiIconResources.REGEN, 22, "panel.edit.regen",
            Text.translatable("gui.panel.edit.btn_regen"), b -> EditCommandHelper.sendRegenCommand())));
        terrainOps.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.edit.fixblocks",
            Text.translatable("gui.panel.edit.btn_fixblocks"), b -> EditCommandHelper.sendFixBlocksCommand())));
        content.child(terrainOps);

        // Distort Selection
        content.child(sectionHeader(Text.translatable("gui.panel.edit.distort").getString()));
        final int[] distort = {2, 8};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.distort.strength").getString(), 1, 8, 2, v -> distort[0] = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.distort.scale").getString(), 2, 64, 8, v -> distort[1] = v));
        FlowLayout distortRow = iconRow(3);
        distortRow.child(w(squareIconBtn(GuiIconResources.DISTORT, 22, "panel.edit.distort.apply",
            Text.translatable("gui.panel.edit.distort.apply"), b -> GuiEditorPackets.distort(distort[0], distort[1]))));
        content.child(distortRow);

        // Shatter
        content.child(sectionHeader(Text.translatable("gui.panel.edit.shatter").getString()));
        final int[] shatter = {12, 1};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.shatter.pieces").getString(), 2, 64, 12, v -> shatter[0] = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.shatter.crack").getString(), 1, 4, 1, v -> shatter[1] = v));
        FlowLayout shatterRow = iconRow(3);
        shatterRow.child(w(squareIconBtn(GuiIconResources.SHATTER, 22, "panel.edit.shatter.apply",
            Text.translatable("gui.panel.edit.shatter.apply"), b -> GuiEditorPackets.shatter(shatter[0], shatter[1]))));
        content.child(shatterRow);

        // Autoshade
        content.child(sectionHeader(Text.translatable("gui.panel.edit.autoshade").getString()));
        final String[] shadePalette = { "deepslate,cobblestone,stone,andesite,diorite" };
        content.child(MaterialFieldView.createBound(
            Text.translatable("gui.panel.edit.autoshade.palette").getString(),
            "edit.autoshade",
            () -> shadePalette[0],
            v -> shadePalette[0] = v));
        String[] lights = { "up", "north", "east", "south", "west" };
        String[] compassShort = { "", "N", "E", "S", "W" };
        FlowLayout shadeRow = iconRow(3);
        shadeRow.child(w(squareIconBtn(GuiIconResources.ARROW_UP, 22, "panel.edit.autoshade.up",
            Text.translatable("gui.panel.edit.autoshade.up"),
            b -> GuiEditorPackets.autoshade(shadePalette[0].trim(), "up"))));
        for (int i = 1; i < lights.length; i++) {
            final String dir = lights[i];
            var dirBtn = Components.button(Text.literal(compassShort[i]),
                b -> GuiEditorPackets.autoshade(shadePalette[0].trim(), dir));
            size(dirBtn, Sizing.fixed(22), Sizing.fixed(22));
            w(dirBtn).id("panel.edit.autoshade." + dir);
            tooltip(dirBtn, Text.translatable("gui.panel.edit.autoshade." + dir));
            shadeRow.child(w(dirBtn));
        }
        content.child(shadeRow);

        // ── 조명 및 월드 유틸리티 (Lighting & Utilities) ──
        content.child(sectionHeader(Text.translatable("gui.panel.edit.light_header").getString()));
        final int[] butcherRadius = {30};
        content.child(buildSliderRow(Text.translatable("gui.panel.edit.butcher_radius").getString(), 5, 100, 30, v -> butcherRadius[0] = v));
        FlowLayout lightOps = iconRow(3);
        lightOps.child(w(squareIconBtn(GuiIconResources.LIGHT_BULB, 22, "panel.edit.relight",
            Text.translatable("gui.panel.edit.btn_relight"), b -> EditCommandHelper.sendRelightCommand())));
        lightOps.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, "panel.edit.removelight",
            Text.translatable("gui.panel.edit.btn_removelight"), b -> EditCommandHelper.sendRemoveLightingCommand())));
        lightOps.child(w(squareIconBtn(GuiIconResources.BUTCHER, 22, "panel.edit.butcher",
            Text.translatable("gui.panel.edit.btn_butcher"), b -> EditCommandHelper.sendButcherCommand(butcherRadius[0]))));
        content.child(lightOps);

        // Physics & Settings
        var es = EditorState.get();
        content.child(leverRow(Text.translatable("gui.panel.edit.physics").getString(), () -> es.physicsEnabled, v -> {
            es.physicsEnabled = v;
            GuiEditorPackets.op("physics", "", 1, v ? "on" : "off", "");
        }));
        ShapePanelView.buildGenerateSection(content, onRebuild);
        FlowLayout footerRow = iconRow(3);
        footerRow.child(w(squareIconBtn(GuiIconResources.MONITORING, 22, "panel.edit.perf",
            Text.translatable("gui.panel.edit.side_effects"), b -> GuiEditorPackets.bpCommand("util perf"))));
        footerRow.child(w(squareIconBtn(GuiIconResources.SETTINGS, 22, "panel.edit.settings",
            Text.translatable("gui.panel.edit.settings_btn"), b -> BuildPaliOwoMainScreen.openSettings(
                BuildPaliSettingsModal.CAT_BUILD,
                BuildingSettingsPanel.SEC_GIZMO))));
        content.child(footerRow);
    }
}
