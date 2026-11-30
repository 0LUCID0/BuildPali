package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.iconGrid;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.separator;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn;
import io.wispforest.owo.ui.core.Sizing;

/**
 * 즐겨찾기 커스텀 블록 컬렉션 패널 뷰.
 */
public final class CustomCollectionPanelView {

    private static final List<String> FAVORITE_BLOCKS = new ArrayList<>(List.of(
        "minecraft:stone", "minecraft:stone_bricks", "minecraft:deepslate_tiles", "minecraft:smooth_quartz",
        "minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:cherry_planks", "minecraft:dark_oak_stairs",
        "minecraft:glass", "minecraft:iron_bars", "minecraft:lantern", "minecraft:sea_lantern",
        "minecraft:moss_block", "minecraft:glowstone", "minecraft:terracotta", "minecraft:obsidian"
    ));

    private CustomCollectionPanelView() {}

    public static void buildCustomCollectionView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.fav.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.fav.desc").getString()));

        content.child(w(squareIconBtn(GuiIconResources.EYEDROPPER, 20, "fav.add_target",
                Text.translatable("gui.panel.fav.add_target"), b -> {
                    BlockPos target = CommandContextHelper.getCrosshairTarget();
                    var mc = MinecraftClient.getInstance();
                    if (mc.world != null && target != null) {
                        var state = mc.world.getBlockState(target);
                        String id = Registries.BLOCK.getId(state.getBlock()).toString();
                        if (!FAVORITE_BLOCKS.contains(id)) {
                            FAVORITE_BLOCKS.add(0, id);
                            if (FAVORITE_BLOCKS.size() > 32) FAVORITE_BLOCKS.remove(FAVORITE_BLOCKS.size() - 1);
                            EditorState.get().showToast(Text.translatable("gui.toast.fav_added", id).getString(), false);
                            if (onRebuild != null) onRebuild.run();
                        }
                    } else {
                        EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
                    }
                })));

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.fav.grid_header").getString()));

        FlowLayout grid = iconGrid(3, 4);   // the favourites by rows of 4
        for (String blockId : FAVORITE_BLOCKS) {
            Block blk = Registries.BLOCK.get(Identifier.tryParse(blockId));
            ItemStack stack = new ItemStack(blk.asItem());
            var btn = Components.button(Text.empty(), b -> PalettePanelView.pickBlock(blockId));
            size(btn, Sizing.fixed(22), Sizing.fixed(22));
            GuiIconResources.styleItemSquareButton(btn, stack);
            w(btn).id("fav.block." + blockId.replace("minecraft:", ""));
            tooltip(btn, blk.getName());
            grid.child(w(btn));
        }
        content.child(grid);
    }
}
