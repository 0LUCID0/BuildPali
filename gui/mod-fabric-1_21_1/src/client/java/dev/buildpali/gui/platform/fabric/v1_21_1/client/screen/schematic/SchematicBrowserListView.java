package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.schematic;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import java.util.ArrayList;

/**
 * Left column view for Schematic Browser: search, breadcrumb navigation, folder tree,
 * and paged schematic entry list.
 */
public final class SchematicBrowserListView {

    private final Runnable onPlayClickSound;
    private final Runnable onSelectionChanged;

    private FlowLayout listContainer;
    private FlowLayout breadcrumbBar;
    private FlowLayout paginationBar;
    private TextBoxComponent searchBox;
    private int currentPage = 0;
    private static final int PAGE_SIZE = 14;

    public SchematicBrowserListView(Runnable onPlayClickSound, Runnable onSelectionChanged) {
        this.onPlayClickSound = onPlayClickSound;
        this.onSelectionChanged = onSelectionChanged;
    }

    public FlowLayout buildLeftColumn() {
        // 55% of the body (a fixed 320 left the details a 35px sliver on a small screen)
        FlowLayout leftCol = Containers.verticalFlow(Sizing.fill(55), Sizing.fill(100));
        leftCol.surface(EditorStyle.modalSectionSurface());
        leftCol.padding(Insets.of(6));
        leftCol.gap(5);

        // 검색창
        String queryPlaceholder = Text.translatable("gui.panel.io.search").getString();
        searchBox = Components.textBox(Sizing.fill(100), SchematicListStore.getQuery());
        searchBox.setSuggestion(SchematicListStore.getQuery().isEmpty() ? queryPlaceholder : null);
        searchBox.onChanged().subscribe(text -> {
            SchematicListStore.setQuery(text);
            searchBox.setSuggestion(text.isEmpty() ? queryPlaceholder : null);
            currentPage = 0;
            rebuildList();
        });
        leftCol.child(w(searchBox));

        // 폴더 경로 네비게이션 바
        breadcrumbBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        breadcrumbBar.verticalAlignment(VerticalAlignment.CENTER);
        breadcrumbBar.gap(4);
        leftCol.child(breadcrumbBar);

        // 스크롤 가능한 스키매틱 목록
        listContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        listContainer.gap(2);

        var listScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), listContainer);
        listScroll.scrollbar(ScrollContainer.Scrollbar.vanilla());
        listScroll.padding(Insets.of(2));
        leftCol.child(listScroll);

        // Pagination bar (populated by rebuildList)
        paginationBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        paginationBar.verticalAlignment(VerticalAlignment.CENTER);
        paginationBar.gap(4);
        leftCol.child(paginationBar);

        return leftCol;
    }

    public void rebuildList() {
        if (listContainer == null) return;
        listContainer.clearChildren();
        if (breadcrumbBar != null) breadcrumbBar.clearChildren();

        String folder = SchematicListStore.getFolder();
        String query = SchematicListStore.getQuery();

        // 빵부스러기 바 업데이트
        if (breadcrumbBar != null) {
            String displayPath = folder.isEmpty() ? "/ (Root)" : "/" + folder;
            var pathLbl = Components.label(Text.literal("" + displayPath));
            pathLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            pathLbl.sizing(Sizing.expand(), Sizing.content());
            breadcrumbBar.child(w(pathLbl));

            if (!folder.isEmpty()) {
                var upBtn = Components.button(Text.empty(), b -> {
                    if (onPlayClickSound != null) onPlayClickSound.run();
                    SchematicListStore.setFolder(SchematicListStore.parentOf(folder));
                    currentPage = 0;
                    rebuildList();
                });
                size(upBtn, Sizing.fixed(18), Sizing.fixed(18));
                GuiIconResources.styleSquareIconButton(upBtn, GuiIconResources.ARROW_UP);
                w(upBtn).id("schem.up");
                tooltip(upBtn, Text.translatable("gui.panel.io.up"));
                breadcrumbBar.child(w(upBtn));
            }
        }

        var entries = SchematicListStore.getEntries();
        var rows = SchematicListStore.rows(entries, folder, query);
        String selected = SchematicListStore.getSelected();

        if (rows.isEmpty()) {
            if (paginationBar != null) paginationBar.clearChildren();
            String emptyKey;
            if (!SchematicListStore.hasReceived()) {
                emptyKey = "gui.schematic_browser.loading";
            } else if (!query.trim().isEmpty()) {
                emptyKey = "gui.panel.io.no_match";
            } else if (!folder.isEmpty()) {
                emptyKey = "gui.panel.io.folder_empty";
            } else {
                emptyKey = "gui.panel.io.empty";
            }
            var emptyLbl = Components.label(Text.translatable(emptyKey));
            emptyLbl.horizontalSizing(Sizing.fill(100));
            emptyLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            listContainer.child(w(emptyLbl));
            return;
        }

        // ── Separate folders from files ──────────────────────────────────────
        List<SchematicListStore.Row> folderRows = new ArrayList<>();
        List<SchematicListStore.Row> fileRows = new ArrayList<>();
        for (var row : rows) {
            if (row.folder()) folderRows.add(row); else fileRows.add(row);
        }

        // ── Folders (always shown, no paging) ────────────────────────────────
        for (var row : folderRows) {
            var folderBtn = Components.button(EditorStyle.styledButtonText(Text.literal("[DIR] " + row.label()), false), b -> {
                if (onPlayClickSound != null) onPlayClickSound.run();
                SchematicListStore.setFolder(row.path());
                currentPage = 0;
                rebuildList();
            });
            size(folderBtn, Sizing.fill(100), Sizing.fixed(20));
            folderBtn.renderer(EditorStyle.button());
            folderBtn.textShadow(false);
            UIButtonStyler.markCustomRenderer(folderBtn);
            tooltip(folderBtn, Text.literal(row.path()));
            listContainer.child(w(folderBtn));
        }

        // ── Paged file items ──────────────────────────────────────────────────
        int totalFiles = fileRows.size();
        int totalPages = totalFiles == 0 ? 1 : (totalFiles + PAGE_SIZE - 1) / PAGE_SIZE;
        currentPage = Math.max(0, Math.min(currentPage, totalPages - 1));

        int fromIdx = currentPage * PAGE_SIZE;
        int toIdx = Math.min(fromIdx + PAGE_SIZE, totalFiles);

        for (int fi = fromIdx; fi < toIdx; fi++) {
            var row = fileRows.get(fi);
            final String name = row.path();
            boolean isSel = name.equals(selected);
            String label = row.label()
                    + (row.size() == null || row.size().isEmpty() ? "" : " (" + row.size() + ")");

            var fileBtn = Components.button(EditorStyle.styledButtonText(Text.literal(label), isSel), b -> {
                if (onPlayClickSound != null) onPlayClickSound.run();
                SchematicListStore.setSelected(name);
                BlueprintThumbnailTexture.clear();
                GuiEditorPackets.schemLoad(name);
                rebuildList();
                if (onSelectionChanged != null) onSelectionChanged.run();
            });
            size(fileBtn, Sizing.fill(100), Sizing.fixed(20));
            fileBtn.renderer(EditorStyle.chip(isSel));
            fileBtn.textShadow(false);
            UIButtonStyler.markCustomRenderer(fileBtn);
            tooltip(fileBtn, Text.literal(name + (row.size() == null || row.size().isEmpty() ? "" : " (" + row.size() + ")")));
            listContainer.child(w(fileBtn));
        }

        UIButtonStyler.apply(listContainer);

        // ── Pagination bar ────────────────────────────────────────────────────
        if (paginationBar != null) {
            paginationBar.clearChildren();
            if (totalPages > 1) {
                boolean hasPrev = currentPage > 0;
                var prevBtn = Components.button(Text.empty(), b -> {
                    if (currentPage > 0) { currentPage--; rebuildList(); }
                });
                size(prevBtn, Sizing.fixed(18), Sizing.fixed(18));
                GuiIconResources.styleSquareIconButton(prevBtn, GuiIconResources.CHEVRON_LEFT);
                w(prevBtn).id("schem.prev");
                tooltip(prevBtn, Text.literal("<"));
                if (!hasPrev) prevBtn.active(false);
                paginationBar.child(w(prevBtn));

                FlowLayout sp = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1));
                paginationBar.child(sp);

                var pageLbl = Components.label(
                        Text.literal((currentPage + 1) + " / " + totalPages)
                );
                pageLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                paginationBar.child(w(pageLbl));

                FlowLayout sp2 = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1));
                paginationBar.child(sp2);

                boolean hasNext = currentPage < totalPages - 1;
                var nextBtn = Components.button(Text.empty(), b -> {
                    if (currentPage < totalPages - 1) { currentPage++; rebuildList(); }
                });
                size(nextBtn, Sizing.fixed(18), Sizing.fixed(18));
                GuiIconResources.styleSquareIconButton(nextBtn, GuiIconResources.CHEVRON_RIGHT);
                w(nextBtn).id("schem.next");
                tooltip(nextBtn, Text.literal(">"));
                if (!hasNext) nextBtn.active(false);
                paginationBar.child(w(nextBtn));

                UIButtonStyler.apply(paginationBar);
            }
        }
    }
}
