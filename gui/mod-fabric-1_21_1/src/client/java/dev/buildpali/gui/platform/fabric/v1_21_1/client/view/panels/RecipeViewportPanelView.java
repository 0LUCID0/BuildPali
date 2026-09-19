package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

public class RecipeViewportPanelView {

    private static int recipePillarHeight = 8;
    private static int recipeArchSpan = 7;
    private static int recipeSpiralRadius = 3;
    private static int recipeSpiralHeight = 12;
    private static int recipeWallLength = 15;

    public static void buildBlockViewport3dView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.viewport3d.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.viewport3d.desc").getString()));

        BlockPos target = CommandContextHelper.getCrosshairTarget();
        var mc = MinecraftClient.getInstance();

        if (target != null && mc.world != null) {
            var state = mc.world.getBlockState(target);
            var block = state.getBlock();
            Identifier id = Registries.BLOCK.getId(block);

            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            card.padding(Insets.of(4));
            card.gap(2);

            card.child(Components.label(Text.literal("§6" + block.getName().getString() + " §8(" + id.getPath() + ")")));
            card.child(Components.label(Text.literal("§7Pos: §f" + target.getX() + ", " + target.getY() + ", " + target.getZ())));
            card.child(Components.label(Text.literal("§7Hardness: §f" + block.getHardness() + " §7| Blast: §f" + block.getBlastResistance())));
            card.child(Components.label(Text.literal("§7Opaque: §f" + state.isOpaque() + " §7| Solid: §f" + state.isSolidBlock(mc.world, target))));
            card.child(Components.label(Text.literal("§7Luminance: §e" + state.getLuminance())));
            content.child(card);

            content.child(separator());
            content.child(sectionHeader(Text.translatable("gui.panel.viewport3d.actions_header").getString()));

            content.child(halfBtnRow(
                Text.translatable("gui.panel.viewport3d.use_material").getString(), b -> PalettePanelView.pickBlock(id.toString()),
                Text.translatable("gui.panel.viewport3d.use_mask").getString(), b -> {
                    CommandBuilder.sendGlobalMaskCommand(id.toString());
                    EditorState.get().showToast(Text.translatable("gui.toast.mask_set", id.toString()).getString(), false);
                }
            ));

            content.child(halfBtnRow(
                // find: the selection shrinks to the box around the blocks of this kind
                Text.translatable("gui.panel.viewport3d.find_sel").getString(), b -> SelectionCommandHelper.sendSelTrimCommand(id.toString()),
                Text.translatable("gui.panel.viewport3d.count_sel").getString(), b -> EditCommandHelper.sendRegionCountCommand(id.toString())
            ));
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.common.no_target").getString()));
        }
    }

    public static void buildRecipeViewerView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.recipes.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.recipes.desc").getString()));

        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target != null) {
            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            card.padding(Insets.of(4));
            card.gap(2);
            card.child(Components.label(Text.literal("§6" + GuiText.tr("gui.panel.recipes.target_at", target.getX(), target.getY(), target.getZ()).getString())));
            content.child(card);
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.common.no_target").getString()));
        }

        content.child(separator());
        content.child(sectionHeader("🏛 " + Text.translatable("gui.panel.recipes.pillar_title").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.recipes.height").getString(), 3, 24, recipePillarHeight, v -> recipePillarHeight = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.recipes.build_pillar").getString(), b -> {
            if (target != null) {
                CommandBuilder.sendCommand("gen cylinder 1 " + recipePillarHeight + " -p " + target.getX() + "," + target.getY() + "," + target.getZ());
                EditorState.get().showToast(Text.translatable("gui.toast.recipe_built", "Pillar").getString(), false);
            } else {
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            }
        }));

        content.child(separator());
        content.child(sectionHeader("⛩ " + Text.translatable("gui.panel.recipes.arch_title").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.recipes.span").getString(), 3, 15, recipeArchSpan, v -> recipeArchSpan = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.recipes.build_arch").getString(), b -> {
            if (target != null) {
                CommandBuilder.sendCommand("gen torus " + (recipeArchSpan / 2) + " 1 -p " + target.getX() + "," + target.getY() + "," + target.getZ());
                EditorState.get().showToast(Text.translatable("gui.toast.recipe_built", "Arch").getString(), false);
            } else {
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            }
        }));

        content.child(separator());
        content.child(sectionHeader("🌀 " + Text.translatable("gui.panel.recipes.spiral_title").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.recipes.radius").getString(), 2, 8, recipeSpiralRadius, v -> recipeSpiralRadius = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.recipes.height").getString(), 4, 30, recipeSpiralHeight, v -> recipeSpiralHeight = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.recipes.build_spiral").getString(), b -> {
            if (target != null) {
                CommandBuilder.sendCommand("gen spiral " + recipeSpiralRadius + " " + recipeSpiralHeight + " -p " + target.getX() + "," + target.getY() + "," + target.getZ());
                EditorState.get().showToast(Text.translatable("gui.toast.recipe_built", "Spiral Staircase").getString(), false);
            } else {
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            }
        }));

        content.child(separator());
        content.child(sectionHeader("🏰 " + Text.translatable("gui.panel.recipes.wall_title").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.recipes.length").getString(), 5, 50, recipeWallLength, v -> recipeWallLength = v));
        content.child(fullWidthBtn(Text.translatable("gui.panel.recipes.build_wall").getString(), b -> {
            if (target != null) {
                CommandBuilder.sendCommand("gen wall " + recipeWallLength + " -p " + target.getX() + "," + target.getY() + "," + target.getZ());
                EditorState.get().showToast(Text.translatable("gui.toast.recipe_built", "Fortress Wall").getString(), false);
            } else {
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            }
        }));
    }
}
