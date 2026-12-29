package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry.BlockCatalogEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry.Category;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry.ColorFilter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry.ShapeFilter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FavoriteBlocks;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RecentBlocks;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.type.ImString;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.note;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.pill;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sameLineIfFits;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/** Every block to pick from (search, filters, the ones used last, icons); what a pick does is the {@link Host}'s. */
final class BlockCatalogGrid {

    private static final float TILE = 24f, GAP = 3f;

    /** Who the list is open for. */
    interface Host {
        /** Whether the block is part of what is being chosen. */
        boolean chosen(String block);

        /** The block was clicked; {@code more} (Shift) asks for it besides what is there. */
        void pick(String block, boolean more);

        /** What a click does, for the tooltip. */
        String hint();
    }

    final ImString search = new ImString("", 128);
    private Category category = Category.ALL;
    private ShapeFilter shape = ShapeFilter.ALL;
    private ColorFilter color = ColorFilter.ALL;

    /** The icons drawn last, for tests: where the first one is, how many stand in a row, and which blocks they are. */
    private static float gridX, gridY;
    private static int gridColumns = 1;
    private static List<BlockCatalogEntry> gridBlocks = List.of();

    /** The middle of a block's icon in the list drawn last (scrolled or not), or null when it is not listed. */
    static float[] iconAt(String block) {
        for (int i = 0; i < gridBlocks.size(); i++) {
            if (!gridBlocks.get(i).id().equals(block)) continue;
            return new float[]{gridX + (i % gridColumns) * (TILE + GAP) + TILE / 2, gridY + (i / gridColumns) * (TILE + GAP) + TILE / 2};
        }
        return null;
    }

    /** Draws the list in what is left of the window; {@code compact} leaves out the shape and colour filters. */
    void draw(boolean compact, Host host) {
        BlockCatalogRegistry.ensureInitialized();
        List<BlockCatalogEntry> blocks = BlockCatalogRegistry.query(category, shape, color, search.get());
        float width = Math.max(120f, ImGui.getContentRegionAvail().x);
        String count = String.valueOf(blocks.size());
        boolean searching = !search.get().isEmpty();
        ImGui.setNextItemWidth(Math.max(60f, width - ImGui.calcTextSize(count).x - (searching ? 28f : 8f)));
        ImGui.inputTextWithHint("##cat_search", tr("gui.pattern.search_blocks"), search);
        if (searching) {
            ImGui.sameLine(0, 2f);
            if (smallButton("x##cat_clr")) search.set("");
        }
        ImGui.sameLine(0, 4f);
        note(count);

        for (Category c : BlockCatalogRegistry.DISPLAY_ORDER) {
            String label = tr(c.labelKey);
            if (c != BlockCatalogRegistry.DISPLAY_ORDER[0]) sameLineIfFits(ImGui.calcTextSize(label).x + 10f, 2f);
            if (pill(label, "##ccat_" + c.name(), category == c)) category = c;
            if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(label, tr(c.descKey));
        }
        if (!compact) {
            for (ShapeFilter s : ShapeFilter.values()) {
                String label = tr(s.labelKey);
                if (s.ordinal() > 0) sameLineIfFits(ImGui.calcTextSize(label).x + 10f, 2f);
                if (pill(label, "##cshp_" + s.name(), shape == s)) shape = s;
            }
            for (ColorFilter c : ColorFilter.values()) colorSwatch(c);
            if (category != Category.ALL || shape != ShapeFilter.ALL || color != ColorFilter.ALL || searching) {
                sameLineIfFits(46f, 4f);
                if (smallButton(tr("gui.pattern.catalog.reset_filters") + "##cat_rst_flt")) {
                    category = Category.ALL;
                    shape = ShapeFilter.ALL;
                    color = ColorFilter.ALL;
                    search.set("");
                }
            }
        }
        ImGui.separator();
        recent(width, host);
        if (ImGui.beginChild("##cat_list", 0f, Math.max(70f, ImGui.getContentRegionAvail().y), false)) {
            if (blocks.isEmpty()) note(tr("gui.pattern.no_match"));
            else grid(blocks, host);
        }
        ImGuiFit.endChild();
    }

    private void colorSwatch(ColorFilter c) {
        boolean chosen = color == c;
        if (c == ColorFilter.ALL) {
            if (pill(tr(c.labelKey), "##ccol_all", chosen)) color = ColorFilter.ALL;
            return;
        }
        sameLineIfFits(13f, 2f);
        ImVec2 at = ImGui.getCursorScreenPos();
        if (ImGui.invisibleButton("##ccol_" + c.name(), 12f, 12f)) color = chosen ? ColorFilter.ALL : c;
        boolean hovered = ImGui.isItemHovered();
        var dl = ImGui.getWindowDrawList();
        dl.addRectFilled(at.x, at.y, at.x + 12f, at.y + 12f, ImGuiThemeBridge.abgr(c.swatchRgb), 2f);
        int edge = chosen ? 0xFFFFFFFF : hovered ? ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT)) : 0x88000000;
        dl.addRect(at.x, at.y, at.x + 12f, at.y + 12f, edge, 2f, 0, chosen ? 1.5f : 1f);
        if (hovered) ImGuiWidgets.tooltip(tr(c.labelKey), null);
    }

    /** One row of the blocks used last, as many as fit; none while a search or filter asks for something else. */
    private void recent(float width, Host host) {
        List<String> last = RecentBlocks.get();
        if (last.isEmpty() || category != Category.ALL || shape != ShapeFilter.ALL || color != ColorFilter.ALL || !search.get().isEmpty()) return;
        note(tr("gui.pattern.recent"));
        int fit = Math.max(1, (int) ((width + GAP) / (TILE + GAP)));
        for (int i = 0; i < Math.min(fit, last.size()); i++) {
            if (i > 0) ImGui.sameLine(0, GAP);
            tile("##recent_" + i, last.get(i), host);
        }
        ImGui.separator();
    }

    private void grid(List<BlockCatalogEntry> blocks, Host host) {
        int columns = Math.max(1, (int) ((ImGui.getContentRegionAvail().x + GAP) / (TILE + GAP)));
        ImVec2 first = ImGui.getCursorScreenPos();
        gridX = first.x;
        gridY = first.y;
        gridColumns = columns;
        gridBlocks = blocks;
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.ItemSpacing, GAP, GAP);
        imgui.ImGuiListClipper.forEach((blocks.size() + columns - 1) / columns, new imgui.callback.ImListClipperCallback() {
            @Override
            public void accept(int row) {
                for (int i = row * columns; i < Math.min(blocks.size(), (row + 1) * columns); i++) {
                    if (i > row * columns) ImGui.sameLine(0, GAP);
                    tile("##cat_tile_" + i, blocks.get(i).id(), host);
                }
            }
        });
        ImGui.popStyleVar();
    }

    private static void tile(String id, String block, Host host) {
        ImVec2 at = ImGui.getCursorScreenPos();
        boolean chosen = host.chosen(block);
        if (ImGui.invisibleButton(id, TILE, TILE)) host.pick(block, ImGui.getIO().getKeyShift());
        if (ImGui.isItemClicked(1)) FavoriteBlocks.toggle(block);
        boolean hovered = ImGui.isItemHovered();
        HotbarRow.dragBlock(block);
        int fill = EditorStyle.get(chosen ? EditorStyle.Token.CHIP_ARMED : hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON);
        int edge = EditorStyle.get(chosen || hovered ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER);
        var dl = ImGui.getWindowDrawList();
        dl.addRectFilled(at.x, at.y, at.x + TILE, at.y + TILE, ImGuiThemeBridge.abgr(fill), 2f);
        dl.addRect(at.x, at.y, at.x + TILE, at.y + TILE, ImGuiThemeBridge.abgr(edge), 2f);
        ImGuiMinecraftOverlay.submitBlock(block, at.x + 4f, at.y + 4f, 16f);
        if (FavoriteBlocks.contains(block)) dl.addCircleFilled(at.x + TILE - 4f, at.y + 4f, 2f, 0xFF30D0FF);
        if (hovered) ImGuiWidgets.tooltip(BlockStateRows.nameOf(block), block + "\n" + host.hint() + "\n" + tr("gui.pattern.catalog.hint_favorite"));
    }
}
