package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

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

    public static void buildGradientView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.gradient.header").getString()));
        content.child(fullWidthBtn("🌈 " + Text.translatable("gui.multi_gradient_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openMultiGradientModal();
        }));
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
        String[] axes = {
            Text.translatable("gui.multi_gradient.axis.y").getString(),
            Text.translatable("gui.multi_gradient.axis.x").getString(),
            Text.translatable("gui.multi_gradient.axis.z").getString()};
        content.child(optionChips(axes, idx -> {
            gradientAxis = switch (idx) { case 1 -> "x"; case 2 -> "z"; default -> "y"; };
        }));

        content.child(buildSliderRow(Text.translatable("gui.panel.gradient.steps").getString(), 2, 16, gradientSteps, v -> gradientSteps = v));
        content.child(dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.chips(onRebuild));

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.gradient.presets_header").getString()));
        content.child(halfBtnRow(
            "Stone ➔ Deepslate", b -> {
                startBox.setText("minecraft:stone");
                endBox.setText("minecraft:deepslate");
                gradientStartBlock = "minecraft:stone";
                gradientEndBlock = "minecraft:deepslate";
            },
            "Sand ➔ Terracotta", b -> {
                startBox.setText("minecraft:sand");
                endBox.setText("minecraft:orange_terracotta");
                gradientStartBlock = "minecraft:sand";
                gradientEndBlock = "minecraft:orange_terracotta";
            }
        ));
        content.child(halfBtnRow(
            "Dirt ➔ Moss", b -> {
                startBox.setText("minecraft:dirt");
                endBox.setText("minecraft:moss_block");
                gradientStartBlock = "minecraft:dirt";
                gradientEndBlock = "minecraft:moss_block";
            },
            "Prismarine ➔ Dark", b -> {
                startBox.setText("minecraft:prismarine");
                endBox.setText("minecraft:dark_prismarine");
                gradientStartBlock = "minecraft:prismarine";
                gradientEndBlock = "minecraft:dark_prismarine";
            }
        ));

        content.child(separator());
        content.child(halfBtnRow(
            Text.translatable("gui.panel.gradient.apply_btn").getString(),
                b -> EditCommandHelper.sendGradientCommand(gradientAxis, builderStops(), false, false),
            Text.translatable("gui.panel.gradient.set_pattern_btn").getString(),
                b -> EditCommandHelper.sendGradientCommand(gradientAxis, builderStops(), false, true)
        ));

        // Inline Multi-Stop Ramp
        content.child(separator());
        content.child(sectionHeader("🌈 " + Text.translatable("gui.multi_gradient_modal.title").getString()));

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

        content.child(halfBtnRow(
            "🏰 " + Text.translatable("gui.panel.palette.preset.castle").getString(), b -> {
                multiStops[0] = "deepslate_tiles"; multiStops[1] = "deepslate";
                multiStops[2] = "tuff"; multiStops[3] = "stone"; multiStops[4] = "smooth_stone";
                if (onRebuild != null) onRebuild.run();
            },
            "🔥 " + Text.translatable("gui.panel.palette.preset.nether").getString(), b -> {
                multiStops[0] = "blackstone"; multiStops[1] = "polished_blackstone";
                multiStops[2] = "basalt"; multiStops[3] = "netherrack"; multiStops[4] = "magma_block";
                if (onRebuild != null) onRebuild.run();
            }
        ));
        content.child(halfBtnRow(
            "🏜️ " + Text.translatable("gui.panel.palette.preset.desert").getString(), b -> {
                multiStops[0] = "terracotta"; multiStops[1] = "red_sandstone";
                multiStops[2] = "sandstone"; multiStops[3] = "smooth_sandstone"; multiStops[4] = "sand";
                if (onRebuild != null) onRebuild.run();
            },
            "🌲 " + Text.translatable("gui.panel.palette.preset.cliff").getString(), b -> {
                multiStops[0] = "rooted_dirt"; multiStops[1] = "coarse_dirt";
                multiStops[2] = "dirt"; multiStops[3] = "moss_block"; multiStops[4] = "grass_block";
                if (onRebuild != null) onRebuild.run();
            }
        ));

        content.child(leverRow(Text.translatable("gui.panel.palette.dither").getString(),
            () -> multiGradientDither, v -> multiGradientDither = v));
        content.child(fullWidthBtn("🚀 " + Text.translatable("gui.panel.palette.apply_gradient").getString(), b ->
            EditCommandHelper.sendGradientCommand(gradientAxis, java.util.Arrays.asList(multiStops), multiGradientDither, false)));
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
