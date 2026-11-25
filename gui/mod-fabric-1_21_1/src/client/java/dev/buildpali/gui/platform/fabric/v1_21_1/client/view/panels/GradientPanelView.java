package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.item.Item;

/**
 * Gradient tool panel view with two-stop texture blending and multi-stop ramp editing.
 */
public class GradientPanelView {

    public record UserGradient(String id, String name, String[] stops) {}
    private static final List<UserGradient> USER_GRADIENTS = new ArrayList<>();


    public static void buildGradientView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.gradient.header").getString()));
        FlowLayout openRow = iconRow(3);
        openRow.child(w(squareIconBtn(GuiIconResources.EDIT, 22, "panel.gradient.open_modal",
            Text.translatable("gui.multi_gradient_modal.open_btn"), b -> {
                if (mainScreen != null) mainScreen.modals().openMultiGradientModal();
            })));
        content.child(openRow);
        content.child(infoLabel(Text.translatable("gui.panel.gradient.desc").getString()));

        content.child(MaterialFieldView.createBound(
            Text.translatable("gui.panel.gradient.start_label").getString(),
            "gradient_panel.start",
            () -> st.gradientFrom,
            s -> { st.gradientFrom = s; st.gradientStops = null; }));

        content.child(MaterialFieldView.createBound(
            Text.translatable("gui.panel.gradient.end_label").getString(),
            "gradient_panel.end",
            () -> st.gradientTo,
            s -> { st.gradientTo = s; st.gradientStops = null; }));

        content.child(infoLabel(Text.translatable("gui.panel.gradient.axis_label").getString()));
        FlowLayout axisRow = iconRow(3);
        String[][] axisSpecs = {{"y", "gui.multi_gradient.axis.y"}, {"x", "gui.multi_gradient.axis.x"}, {"z", "gui.multi_gradient.axis.z"}};
        Identifier[] axisIcons = {GuiIconResources.AXIS_Y, GuiIconResources.AXIS_X, GuiIconResources.AXIS_Z};
        for (int i = 0; i < 3; i++) {
            final String ax = axisSpecs[i][0];
            axisRow.child(w(squareToggleBtn(axisIcons[i], 22, "panel.gradient.axis." + ax,
                Text.translatable(axisSpecs[i][1]), () -> ax.equals(st.gradientAxis), b -> {
                    st.gradientAxis = ax;
                    if (onRebuild != null) onRebuild.run();
                })));
        }
        content.child(axisRow);

        content.child(buildSliderRow(Text.translatable("gui.panel.gradient.steps").getString(), 2, 16, st.gradientSteps, v -> {
            st.gradientSteps = v;
            st.gradientStops = null;
        }));
        content.child(CandidateFilter.chips(onRebuild));

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.gradient.presets_header").getString()));
        FlowLayout presetRow = iconRow(3);
        Object[][] presets = {
            {"stone_deepslate", Items.STONE, Items.DEEPSLATE, "minecraft:stone", "minecraft:deepslate", "Stone \u2192 Deepslate"},
            {"sand_terracotta", Items.SAND, Items.ORANGE_TERRACOTTA, "minecraft:sand", "minecraft:orange_terracotta", "Sand \u2192 Terracotta"},
            {"dirt_moss", Items.DIRT, Items.MOSS_BLOCK, "minecraft:dirt", "minecraft:moss_block", "Dirt \u2192 Moss"},
            {"prismarine_dark", Items.PRISMARINE, Items.DARK_PRISMARINE, "minecraft:prismarine", "minecraft:dark_prismarine", "Prismarine \u2192 Dark"}
        };
        for (Object[] p : presets) {
            String pid = (String) p[0];
            Item fromItem = (Item) p[1];
            Item toItem = (Item) p[2];
            String fromBlock = (String) p[3];
            String toBlock = (String) p[4];
            String tip = (String) p[5];
            var pBtn = Components.button(Text.empty(), b -> {
                st.gradientFrom = fromBlock;
                st.gradientTo = toBlock;
                st.gradientStops = null;
            });
            size(pBtn, Sizing.fixed(22), Sizing.fixed(22));
            GuiIconResources.styleDualItemSquareButton(pBtn, new ItemStack(fromItem), new ItemStack(toItem));
            w(pBtn).id("panel.gradient.preset." + pid);
            tooltip(pBtn, Text.literal(tip));
            presetRow.child(w(pBtn));
        }
        content.child(presetRow);

        content.child(separator());
        FlowLayout twoStopActions = iconRow(3);
        twoStopActions.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.gradient.apply",
            Text.translatable("gui.panel.gradient.apply_btn"),
            b -> EditCommandHelper.sendGradientCommand(st.gradientAxis, builderStops(st), false, false))));
        twoStopActions.child(w(squareIconBtn(GuiIconResources.PALETTE, 22, "panel.gradient.set_pattern",
            Text.translatable("gui.panel.gradient.set_pattern_btn"),
            b -> EditCommandHelper.sendGradientCommand(st.gradientAxis, builderStops(st), false, true))));
        content.child(twoStopActions);

        // Inline Multi-Stop Ramp
        content.child(separator());
        content.child(sectionHeader("" + Text.translatable("gui.multi_gradient_modal.title").getString()));

        FlowLayout previewBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
        previewBar.surface((context, component) -> {
            int x = component.x(), y = component.y(), w = component.width(), h = component.height();
            int segW = Math.max(1, w / 5);
            for (int i = 0; i < 5; i++) {
                int startX = x + i * segW;
                int endX = (i == 4) ? x + w : startX + segW;
                context.fill(startX, y, endX, y + h, BlockColorHelper.getColor(st.gradientMultiStops[i]));
            }
            int border = EditorStyle.get(EditorStyle.Token.BORDER);
            context.fill(x, y, x + w, y + 1, border);
            context.fill(x, y + h - 1, x + w, y + h, border);
        });
        content.child(previewBar);

        for (int i = 0; i < 5; i++) {
            final int stopIdx = i;
            FlowLayout stopRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            stopRow.gap(4);
            stopRow.verticalAlignment(VerticalAlignment.CENTER);
            stopRow.child(Components.label(GuiText.tr("gui.panel.palette.stop_n", stopIdx + 1)).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
            FlowLayout stopField = MaterialFieldView.createBound(null, "gradient_panel.stop_" + stopIdx,
                () -> st.gradientMultiStops[stopIdx], s -> st.gradientMultiStops[stopIdx] = s);
            stopField.horizontalSizing(Sizing.expand());
            stopRow.child(stopField);
            content.child(stopRow);
        }

        // 편의 도구: 정지점 반전 & 초기화
        FlowLayout multiToolsRow = iconRow(3);
        multiToolsRow.child(w(squareIconBtn(GuiIconResources.SWAP, 22, "panel.gradient.reverse",
            Text.translatable("gui.panel.gradient.reverse"), b -> {
                for (int j = 0; j < 2; j++) {
                    String tmp = st.gradientMultiStops[j];
                    st.gradientMultiStops[j] = st.gradientMultiStops[4 - j];
                    st.gradientMultiStops[4 - j] = tmp;
                }
                if (onRebuild != null) onRebuild.run();
            })));
        multiToolsRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, "panel.gradient.clear",
            Text.translatable("gui.panel.gradient.clear"), b -> {
                for (int j = 0; j < 5; j++) st.gradientMultiStops[j] = "stone";
                if (onRebuild != null) onRebuild.run();
            })));
        content.child(multiToolsRow);

        // 사용자 맞춤형 그레이디언트 프리셋 저장
        FlowLayout gradSaveRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        gradSaveRow.gap(3);
        gradSaveRow.verticalAlignment(VerticalAlignment.CENTER);
        var gradNameBox = Components.textBox(Sizing.expand(), "");
        gradNameBox.setPlaceholder(Text.translatable("gui.color_picker.presets"));
        size(gradNameBox, Sizing.expand(), Sizing.fixed(18));
        var saveGradBtn = squareIconBtn(GuiIconResources.SAVE, 18, "panel.gradient.save",
            Text.translatable("gui.panel.gradient.save_tip"), b -> {
                String gName = gradNameBox.getText().trim();
                if (gName.isEmpty()) gName = "Gradient #" + (USER_GRADIENTS.size() + 1);
                USER_GRADIENTS.add(new UserGradient(UUID.randomUUID().toString(), gName, st.gradientMultiStops.clone()));
                st.showToast(Text.translatable("gui.panel.gradient.saved_toast", gName).getString(), false);
                gradNameBox.setText("");
                if (onRebuild != null) onRebuild.run();
            });
        gradSaveRow.child(w(gradNameBox));
        gradSaveRow.child(w(saveGradBtn));
        content.child(gradSaveRow);

        for (UserGradient ug : new ArrayList<>(USER_GRADIENTS)) {
            FlowLayout ugRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
            ugRow.gap(2);
            ugRow.verticalAlignment(VerticalAlignment.CENTER);
            var loadBtn = Components.button(Text.literal(ug.name() + " (" + ug.stops()[0] + "\u2192" + ug.stops()[4] + ")"), b -> {
                System.arraycopy(ug.stops(), 0, st.gradientMultiStops, 0, 5);
                if (onRebuild != null) onRebuild.run();
            });
            size(loadBtn, Sizing.expand(), Sizing.fixed(16));
            var delBtn = squareIconBtn(GuiIconResources.CLOSE, 16, "panel.gradient.preset.delete",
                Text.translatable("gui.panel.gradient.clear"), b -> {
                    USER_GRADIENTS.removeIf(item -> item.id().equals(ug.id()));
                    if (onRebuild != null) onRebuild.run();
                });
            ugRow.child(w(loadBtn));
            ugRow.child(w(delBtn));
            content.child(ugRow);
        }


        content.child(leverRow(Text.translatable("gui.panel.palette.dither").getString(),
            () -> st.gradientMultiDither, v -> st.gradientMultiDither = v));
        FlowLayout applyMultiRow = iconRow(3);
        applyMultiRow.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.gradient.apply_multi",
            Text.translatable("gui.panel.palette.apply_gradient"),
            b -> EditCommandHelper.sendGradientCommand(st.gradientAxis, Arrays.asList(st.gradientMultiStops), st.gradientMultiDither, false))));
        content.child(applyMultiRow);
    }

    private static List<String> builderStops(EditorState st) {
        Block a = blockOf(st.gradientFrom), b = blockOf(st.gradientTo);
        List<String> out = new ArrayList<>();
        if (a == null || b == null) {
            out.add(st.gradientFrom);
            out.add(st.gradientTo);
            return out;
        }
        // up the y axis the gradient climbs a wall or a pillar, whose sides show; along x or z it lies on the floor
        GradientBuilder.Surface surface = "y".equals(st.gradientAxis) ? GradientBuilder.Surface.WALL : GradientBuilder.Surface.FLOOR;
        for (Block blk : GradientBuilder.buildGradient(a, b, st.gradientSteps, null, surface).blocks) {
            out.add(Registries.BLOCK.getId(blk).toString());
        }
        return out;
    }

    private static Block blockOf(String id) {
        Identifier key = Identifier.tryParse(id == null ? "" : id.trim());
        return key != null && Registries.BLOCK.containsId(key) ? Registries.BLOCK.get(key) : null;
    }
}
