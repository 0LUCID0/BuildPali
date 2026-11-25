package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.catalog;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.core.Component;

/**
 * Filter bar for Creative Block Catalog: category tab buttons and search input.
 */
public final class BlockCatalogFilterBar {

    private BlockCatalogRegistry.Category selectedCategory = BlockCatalogRegistry.Category.ALL;
    private String searchQuery = "";

    private final Consumer<BlockCatalogRegistry.Category> onCategoryChanged;
    private final Consumer<String> onSearchQueryChanged;
    private final Runnable onPlayClickSound;

    private FlowLayout catRow;
    private TextBoxComponent searchBox;

    public BlockCatalogFilterBar(
            Consumer<BlockCatalogRegistry.Category> onCategoryChanged,
            Consumer<String> onSearchQueryChanged,
            Runnable onPlayClickSound
    ) {
        this.onCategoryChanged = onCategoryChanged;
        this.onSearchQueryChanged = onSearchQueryChanged;
        this.onPlayClickSound = onPlayClickSound;
    }

    public BlockCatalogRegistry.Category getSelectedCategory() {
        return selectedCategory;
    }

    public String getSearchQuery() {
        return searchQuery;
    }

    public FlowLayout buildCategoryRow() {
        catRow = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());   // wraps: the categories are wider than a half-width column
        catRow.gap(3);
        rebuildCategoryButtons();
        return catRow;
    }

    public void rebuildCategoryButtons() {
        if (catRow == null) return;
        catRow.clearChildren();
        for (BlockCatalogRegistry.Category cat : BlockCatalogRegistry.Category.values()) {
            boolean isSel = cat == selectedCategory;
            var catBtn = Components.button(EditorStyle.styledButtonText(cat.getLabel(), isSel), b -> {
                selectedCategory = cat;
                if (onPlayClickSound != null) onPlayClickSound.run();
                rebuildCategoryButtons();
                if (onCategoryChanged != null) onCategoryChanged.accept(cat);
            });
            size(catBtn, Sizing.content(), Sizing.fixed(18));
            catBtn.renderer(EditorStyle.chip(isSel));
            catBtn.textShadow(false);
            UIButtonStyler.markCustomRenderer(catBtn);
            tooltip(catBtn, Text.empty()
                    .append(cat.getLabel().copy().styled(s -> s.withColor(EditorStyle.get(EditorStyle.Token.ACCENT))))
                    .append("\n")
                    .append(cat.getDescription().copy().styled(s -> s.withColor(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)))));
            catRow.child(w(catBtn));
        }
    }

    public FlowLayout buildSearchRow() {
        FlowLayout searchRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        searchRow.verticalAlignment(VerticalAlignment.CENTER);
        searchRow.gap(4);

        searchBox = Components.textBox(Sizing.expand(), searchQuery);
        searchBox.setSuggestion(Text.translatable("gui.pattern.search_placeholder").getString());
        searchBox.onChanged().subscribe(val -> {
            this.searchQuery = val == null ? "" : val.trim();
            if (onSearchQueryChanged != null) onSearchQueryChanged.accept(this.searchQuery);
        });
        ((Component) (Object) searchBox).id("catalog.search");
        searchRow.child(w(searchBox));

        var clearSearchBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.CLEAR, 18, "catalog.clear_search",
                Text.translatable("gui.button.clear"),
                b -> {
                    searchBox.setText("");
                    this.searchQuery = "";
                    if (onSearchQueryChanged != null) onSearchQueryChanged.accept("");
                });
        searchRow.child(w(clearSearchBtn));

        return searchRow;
    }
}
