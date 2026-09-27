package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.container.FlowLayout;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.fullWidthBtn;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.halfBtnRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.separator;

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

        content.child(fullWidthBtn(Text.translatable("gui.panel.fav.add_target").getString(), b -> {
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
        }));

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.fav.grid_header").getString()));

        for (int i = 0; i < FAVORITE_BLOCKS.size(); i += 2) {
            final String b1 = FAVORITE_BLOCKS.get(i);
            final String b2 = (i + 1 < FAVORITE_BLOCKS.size()) ? FAVORITE_BLOCKS.get(i + 1) : null;
            String name1 = b1.replace("minecraft:", "");
            if (b2 != null) {
                String name2 = b2.replace("minecraft:", "");
                content.child(halfBtnRow(
                    name1, btn -> PalettePanelView.pickBlock(b1),
                    name2, btn -> PalettePanelView.pickBlock(b2)
                ));
            } else {
                content.child(fullWidthBtn(name1, btn -> PalettePanelView.pickBlock(b1)));
            }
        }
    }
}
