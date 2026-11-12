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

/**
 * Gradient tool panel view with two-stop texture blending and multi-stop ramp editing.
 */
public class GradientPanelView {

    private static String gradientStartBlock = "minecraft:stone";
    private static String gradientEndBlock = "minecraft:deepslate";
    private static String gradientAxis = "y";
    private static int gradientSteps = 5;
    private static String[] multiStops = {"deepslate_tiles", "deepslate", "tuff", "stone", "smooth_stone"};
    private static boolean multiGradientDither = true;

    public record UserGradient(String id, String name, String[] stops) {}
    private static final List<UserGradient> USER_GRADIENTS = new ArrayList<>();


    public static void buildGradientView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.gradient.header").getString()));
        FlowLayout openRow = iconRow(3);
        openRow.child(w(squareIconBtn(GuiIconResources.EDIT, 22, "panel.gradient.open_modal",
            Text.translatable("gui.multi_gradient_modal.open_btn"), b -> {
                if (mainScreen != null) mainScreen.modals().openMultiGradientModal();
            })));
        content.child(openRow);
        content.child(infoLabel(Text.translatable("gui.panel.gradient.desc").getString()));

        FlowLayout startRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        startRow.gap(4);
        startRow.verticalAlignment(VerticalAlignment.CENTER);
        startRow.child(Components.label(Text.translatable("gui.panel.gradient.start_label")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        var startBox = Components.textBox(Sizing.expand(), gradientStartBlock);
        startBox.onChanged().subscribe(s -> gradientStartBlock = s.trim());
        startRow.child(w(startBox));
        content.child(startRow);

        FlowLayout endRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        endRow.gap(4);
        endRow.verticalAlignment(VerticalAlignment.CENTER);
        endRow.child(Components.label(Text.translatable("gui.panel.gradient.end_label")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        var endBox = Components.textBox(Sizing.expand(), gradientEndBlock);
        endBox.onChanged().subscribe(s -> gradientEndBlock = s.trim());
        endRow.child(w(endBox));
        content.child(endRow);

        content.child(infoLabel(Text.translatable("gui.panel.gradient.axis_label").getString()));
        FlowLayout axisRow = iconRow(3);
        String[][] axisSpecs = {{"y", "gui.multi_gradient.axis.y"}, {"x", "gui.multi_gradient.axis.x"}, {"z", "gui.multi_gradient.axis.z"}};
        Identifier[] axisIcons = {GuiIconResources.AXIS_Y, GuiIconResources.AXIS_X, GuiIconResources.AXIS_Z};
        for (int i = 0; i < 3; i++) {
            final String ax = axisSpecs[i][0];
            axisRow.child(w(squareToggleBtn(axisIcons[i], 22, "panel.gradient.axis." + ax,
                Text.translatable(axisSpecs[i][1]), () -> ax.equals(gradientAxis), b -> {
                    gradientAxis = ax;
                    if (onRebuild != null) onRebuild.run();
                })));
        }
        content.child(axisRow);

        content.child(buildSliderRow(Text.translatable("gui.panel.gradient.steps").getString(), 2, 16, gradientSteps, v -> gradientSteps = v));
        content.child(dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.chips(onRebuild));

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
            net.minecraft.item.Item fromItem = (net.minecraft.item.Item) p[1];
            net.minecraft.item.Item toItem = (net.minecraft.item.Item) p[2];
            String fromBlock = (String) p[3];
            String toBlock = (String) p[4];
            String tip = (String) p[5];
            var pBtn = Components.button(Text.empty(), b -> {
                startBox.setText(fromBlock);
                endBox.setText(toBlock);
                gradientStartBlock = fromBlock;
                gradientEndBlock = toBlock;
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
            b -> EditCommandHelper.sendGradientCommand(gradientAxis, builderStops(), false, false))));
        twoStopActions.child(w(squareIconBtn(GuiIconResources.PALETTE, 22, "panel.gradient.set_pattern",
            Text.translatable("gui.panel.gradient.set_pattern_btn"),
            b -> EditCommandHelper.sendGradientCommand(gradientAxis, builderStops(), false, true))));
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
                context.fill(startX, y, endX, y + h, BlockColorHelper.getColor(multiStops[i]));
            }
            context.fill(x, y, x + w, y + 1, 0xFF555566);
            context.fill(x, y + h - 1, x + w, y + h, 0xFF555566);
        });
        content.child(previewBar);

        for (int i = 0; i < 5; i++) {
            final int stopIdx = i;
            FlowLayout stopRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            stopRow.gap(4);
            stopRow.verticalAlignment(VerticalAlignment.CENTER);
            stopRow.child(Components.label(GuiText.tr("gui.panel.palette.stop_n", stopIdx + 1)).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
            var stopBox = Components.textBox(Sizing.expand(), multiStops[stopIdx]);
            stopBox.onChanged().subscribe(s -> multiStops[stopIdx] = s.trim());
            stopRow.child(w(stopBox));
            content.child(stopRow);
        }

        // 편의 도구: 정지점 반전 & 초기화
        FlowLayout multiToolsRow = iconRow(3);
        multiToolsRow.child(w(squareIconBtn(GuiIconResources.SWAP, 22, "panel.gradient.reverse",
            Text.translatable("gui.panel.gradient.reverse"), b -> {
                for (int j = 0; j < 2; j++) {
                    String tmp = multiStops[j];
                    multiStops[j] = multiStops[4 - j];
                    multiStops[4 - j] = tmp;
                }
                if (onRebuild != null) onRebuild.run();
            })));
        multiToolsRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, "panel.gradient.clear",
            Text.translatable("gui.panel.gradient.clear"), b -> {
                for (int j = 0; j < 5; j++) multiStops[j] = "stone";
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
                USER_GRADIENTS.add(new UserGradient(java.util.UUID.randomUUID().toString(), gName, multiStops.clone()));
                EditorState.get().showToast(Text.translatable("gui.panel.gradient.saved_toast", gName).getString(), false);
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
                System.arraycopy(ug.stops(), 0, multiStops, 0, 5);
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
            () -> multiGradientDither, v -> multiGradientDither = v));
        FlowLayout applyMultiRow = iconRow(3);
        applyMultiRow.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.gradient.apply_multi",
            Text.translatable("gui.panel.palette.apply_gradient"),
            b -> EditCommandHelper.sendGradientCommand(gradientAxis, java.util.Arrays.asList(multiStops), multiGradientDither, false))));
        content.child(applyMultiRow);
    }

    private static List<String> builderStops() {
        net.minecraft.block.Block a = blockOf(gradientStartBlock), b = blockOf(gradientEndBlock);
        List<String> out = new ArrayList<>();
        if (a == null || b == null) {
            out.add(gradientStartBlock);
            out.add(gradientEndBlock);
            return out;
        }
        // up the y axis the gradient climbs a wall or a pillar, whose sides show; along x or z it lies on the floor
        GradientBuilder.Surface surface = "y".equals(gradientAxis) ? GradientBuilder.Surface.WALL : GradientBuilder.Surface.FLOOR;
        for (net.minecraft.block.Block blk : GradientBuilder.buildGradient(a, b, gradientSteps, null, surface).blocks) {
            out.add(Registries.BLOCK.getId(blk).toString());
        }
        return out;
    }

    private static net.minecraft.block.Block blockOf(String id) {
        Identifier key = Identifier.tryParse(id == null ? "" : id.trim());
        return key != null && Registries.BLOCK.containsId(key) ? Registries.BLOCK.get(key) : null;
    }
}
