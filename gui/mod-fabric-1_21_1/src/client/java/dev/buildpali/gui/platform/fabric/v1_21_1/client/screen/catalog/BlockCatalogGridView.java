package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.catalog;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.pattern.BuildPaliBlockPatternModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FavoriteBlocks;

/**
 * 블록 패턴 모달 내 카탈로그 그리드 렌더링 헬퍼.
 */
public final class BlockCatalogGridView {

    private BlockCatalogGridView() {}

    public static void populateCatalogGrid(
            FlowLayout catalogGridContainer,
            BlockCatalogRegistry.Category category,
            String searchQuery,
            BlockPatternModel model,
            Runnable onEntryAdded
    ) {
        if (catalogGridContainer == null) return;
        catalogGridContainer.clearChildren();

        List<BlockCatalogRegistry.BlockCatalogEntry> entries =
                BlockCatalogRegistry.query(category, searchQuery);

        if (entries.isEmpty() && category != BlockCatalogRegistry.Category.FAVORITES) {
            var emptyLbl = Components.label(Text.translatable("gui.pattern.no_match"));
            emptyLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            catalogGridContainer.child(w(emptyLbl));
            return;
        }

        FlowLayout flowGrid = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        flowGrid.gap(2);
        if (category == BlockCatalogRegistry.Category.FAVORITES) {
            // the favourites take the block the viewport looks at
            var addLooked = BPViewBuilder.squareIconBtn(
                    GuiIconResources.EYEDROPPER, 20, "catalog.add_looked",
                    Text.translatable("gui.panel.fav.add_target"),
                    b -> {
                        FavoriteBlocks.addLookedAt();
                        populateCatalogGrid(catalogGridContainer, category, searchQuery, model, onEntryAdded);
                    });
            catalogGridContainer.child(w(addLooked));
        }

        for (int i = 0; i < entries.size(); i++) {
            final BlockCatalogRegistry.BlockCatalogEntry entry = entries.get(i);
            final ItemStack itemStack = entry.displayStack();

            var itemBtn = Components.button(Text.empty(), b -> {
                int sel = PatternBar.selected;
                boolean replaced = BuildPaliBlockPatternModal.catalogReplace && sel >= 0 && sel < model.getEntries().size();
                if (replaced) {
                    model.getEntries().get(sel).setBlockId(entry.id());
                    model.notifyChanged();
                } else {
                    model.addShare(entry.id());
                    PatternBar.selected = model.getEntries().size() - 1;
                }
                if (onEntryAdded != null) onEntryAdded.run();
                EditorState.get().showToast(Text.translatable(
                        replaced ? "gui.pattern.toast.replaced" : "gui.pattern.toast.added",
                        entry.displayName()).getString(), false);
            });
            size(itemBtn, Sizing.fixed(22), Sizing.fixed(22));
            w(itemBtn).id("catalog." + entry.id());

            itemBtn.renderer((context, button, delta) -> {
                int x = button.getX(), y = button.getY(), bw = button.getWidth(), bh = button.getHeight();
                int bg = EditorStyle.get(button.isHovered() ? Token.BUTTON_HOVERED : Token.BUTTON);
                int border = EditorStyle.get(button.isHovered() ? Token.ACCENT : Token.SEPARATOR);
                int hi = EditorStyle.blend(bg, EditorStyle.get(Token.TEXT), EditorStyle.isLightTheme() ? 0.18f : 0.08f);
                EditorStyle.drawChamferedFrame(context, x, y, bw, bh, bg, border, hi);
                context.drawItem(itemStack, x + (bw - 16) / 2, y + (bh - 16) / 2);
            });
            UIButtonStyler.markCustomRenderer(itemBtn);
            tooltip(itemBtn, Text.translatable(
                    BuildPaliBlockPatternModal.catalogReplace ? "gui.pattern.catalog.tip_replace" : "gui.pattern.catalog.tip",
                    entry.displayName(), entry.id()));
            flowGrid.child(w(itemBtn));
        }
        catalogGridContainer.child(flowGrid);
    }
}
