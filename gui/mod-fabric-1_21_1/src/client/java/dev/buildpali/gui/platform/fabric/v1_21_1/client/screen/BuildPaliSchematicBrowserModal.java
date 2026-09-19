package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 📁 전문 스키매틱 & 블루프린트 브라우저 모달 (BuildPaliSchematicBrowserModal)
 *
 * <p>바닐라 Screen 전환 없이 에디터 3D 뷰포트 위에서 직접 동작하며,
 * 폴더 계층 구조 탐색, 실시간 검색, 3D/아이소메트릭 썸네일 미리보기,
 * 조준점(Crosshair Target) 기준 즉각 배치 및 안전한 삭제 확인 모달 연동을 지원합니다.</p>
 */
public final class BuildPaliSchematicBrowserModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private FlowLayout listContainer;
    private FlowLayout detailContainer;
    private FlowLayout breadcrumbBar;
    private TextBoxComponent searchBox;
    private TextBoxComponent saveNameBox;
    private boolean ignoreFirstBackdropClick = true;
    private FlowLayout paginationBar;
    private int currentPage = 0;
    private static final int PAGE_SIZE = 14;

    public BuildPaliSchematicBrowserModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        // 최신 스키매틱 목록 요청
        GuiEditorPackets.schemList();
    }

    public FlowLayout buildModal() {
        int sw = 854, sh = 480;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) {
            sw = win.getScaledWidth();
            sh = win.getScaledHeight();
        }

        overlay = Containers.verticalFlow(Sizing.fixed(sw), Sizing.fixed(sh));
        overlay.positioning(Positioning.absolute(0, 0));
        overlay.surface(Surface.BLANK); // ScreenDimRenderer가 딤 베이킹 합성 전담
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.CENTER);
        ignoreFirstBackdropClick = true;

        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            closeModal();
            return true;
        });

        // 반응형 다이얼로그 카드
        int cardW = AdaptiveContainer.resolveResponsiveWidth(0.85, 720, 920);
        int innerW = Math.max(120, cardW - 20);
        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 720, 920, 460, 640);
        card.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));
        card.padding(Insets.of(10));
        card.gap(6);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 헤더 (타이틀 + 새로고침 + 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        header.verticalAlignment(VerticalAlignment.CENTER);

        int titleFill = AdaptiveContainer.fillRemainingPercent(innerW, 80 + 20 + 12, 50, 85);
        var titleLbl = Components.label(Text.literal("📁 " + Text.translatable("gui.schematic_browser.title").getString()));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        titleLbl.sizing(Sizing.fill(titleFill), Sizing.content());
        header.child(w(titleLbl));

        var refreshBtn = Components.button(Text.literal("🔄 " + Text.translatable("gui.panel.io.refresh").getString()), b -> {
            playClickSound();
            GuiEditorPackets.schemList();
            rebuildList();
            rebuildDetail();
        });
        size(refreshBtn, Sizing.content(), Sizing.fixed(20));
        refreshBtn.renderer(EditorStyle.button());
        header.child(w(refreshBtn));

        var closeBtn = Components.button(Text.literal("✖"), b -> closeModal());
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));
        closeBtn.renderer(EditorStyle.button());
        UIButtonStyler.markCustomRenderer(closeBtn);
        header.child(w(closeBtn));
        card.child(header);

        // 2. 바디 2열 레이아웃 (좌: 파일/폴더 트리 목록, 우: 상세 정보 및 3D 썸네일)
        FlowLayout bodyColumns = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        bodyColumns.gap(8);

        // ── 좌측 열 (너비 320px) ──
        FlowLayout leftCol = Containers.verticalFlow(Sizing.fixed(320), Sizing.fill(100));
        leftCol.surface(Surface.flat(0xFF1E1E24));
        leftCol.padding(Insets.of(6));
        leftCol.gap(5);

        // 검색창
        String queryPlaceholder = Text.translatable("gui.panel.io.search").getString();
        searchBox = Components.textBox(Sizing.fill(100), SchematicListStore.getQuery());
        searchBox.setSuggestion(SchematicListStore.getQuery().isEmpty() ? queryPlaceholder : null);
        searchBox.onChanged().subscribe(text -> {
            SchematicListStore.setQuery(text);
            searchBox.setSuggestion(text.isEmpty() ? queryPlaceholder : null);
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

        bodyColumns.child(leftCol);

        // ── 우측 열 (상세 정보 & 썸네일 미리보기) ──
        FlowLayout rightCol = Containers.verticalFlow(Sizing.expand(), Sizing.fill(100));
        rightCol.surface(Surface.flat(0xFF1E1E24));
        rightCol.padding(Insets.of(10));
        rightCol.gap(8);

        detailContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        detailContainer.verticalAlignment(VerticalAlignment.CENTER);
        detailContainer.horizontalAlignment(HorizontalAlignment.CENTER);
        rightCol.child(detailContainer);

        bodyColumns.child(rightCol);
        card.child(bodyColumns);

        // 3. 하단 저장 바 (선택 영역을 블루프린트로 즉시 저장)
        FlowLayout saveBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        saveBar.verticalAlignment(VerticalAlignment.CENTER);
        saveBar.gap(6);

        var saveLbl = Components.label(Text.literal(Text.translatable("gui.schematic_browser.save_label").getString() + ":"));
        saveLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        saveBar.child(w(saveLbl));

        saveNameBox = Components.textBox(Sizing.expand(), "");
        saveNameBox.setSuggestion("my_blueprint");
        saveBar.child(w(saveNameBox));

        var saveBtn = Components.button(Text.literal("💾 " + Text.translatable("gui.panel.io.save").getString()), b -> {
            String name = saveNameBox.getText();
            if (name == null || name.isBlank()) return;
            playClickSound();
            String fullPath = SchematicListStore.getFolder() + name.trim();
            GuiEditorPackets.schemSaveSelection(fullPath);
            EditorState.get().showToast(Text.translatable("gui.toast.clip_saved", fullPath).getString(), false);
            saveNameBox.setText("");
            GuiEditorPackets.schemList();
            rebuildList();
        });
        size(saveBtn, Sizing.content(), Sizing.fixed(20));
        saveBtn.renderer(EditorStyle.button());
        saveBar.child(w(saveBtn));

        card.child(saveBar);
        overlay.child(card);

        rebuildList();
        rebuildDetail();

        return overlay;
    }

    private void rebuildList() {
        if (listContainer == null) return;
        listContainer.clearChildren();
        if (breadcrumbBar != null) breadcrumbBar.clearChildren();

        String folder = SchematicListStore.getFolder();
        String query = SchematicListStore.getQuery();

        // 빵부스러기 바 업데이트
        if (breadcrumbBar != null) {
            String displayPath = folder.isEmpty() ? "/ (Root)" : "/" + folder;
            var pathLbl = Components.label(Text.literal("📁 " + displayPath));
            pathLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            pathLbl.sizing(Sizing.expand(), Sizing.content());
            breadcrumbBar.child(w(pathLbl));

            if (!folder.isEmpty()) {
                var upBtn = Components.button(Text.literal("⬆ [..]"), b -> {
                    playClickSound();
                    SchematicListStore.setFolder(SchematicListStore.parentOf(folder));
                    rebuildList();
                });
                size(upBtn, Sizing.content(), Sizing.fixed(18));
                upBtn.renderer(EditorStyle.button());
                breadcrumbBar.child(w(upBtn));
            }
        }

        var entries = SchematicListStore.getEntries();
        var rows = SchematicListStore.rows(entries, folder, query);
        String selected = SchematicListStore.getSelected();

        if (rows.isEmpty()) {
            var emptyLbl = Components.label(Text.translatable("gui.panel.io.empty"));
            emptyLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            listContainer.child(w(emptyLbl));
            return;
        }

        // ── Separate folders from files ──────────────────────────────────────
        List<SchematicListStore.Row> folderRows = new java.util.ArrayList<>();
        List<SchematicListStore.Row> fileRows   = new java.util.ArrayList<>();
        for (var row : rows) {
            if (row.folder()) folderRows.add(row); else fileRows.add(row);
        }

        // ── Folders (always shown, no paging) ────────────────────────────────
        for (var row : folderRows) {
            var folderBtn = Components.button(Text.literal("📁 " + row.label()), b -> {
                playClickSound();
                SchematicListStore.setFolder(row.path());
                currentPage = 0;
                rebuildList();
            });
            size(folderBtn, Sizing.fill(100), Sizing.fixed(20));
            folderBtn.renderer(EditorStyle.button());
            tooltip(folderBtn, Text.literal(row.path()));
            listContainer.child(w(folderBtn));
        }

        // ── Paged file items ──────────────────────────────────────────────────
        int totalFiles = fileRows.size();
        int totalPages = totalFiles == 0 ? 1 : (totalFiles + PAGE_SIZE - 1) / PAGE_SIZE;
        currentPage = Math.max(0, Math.min(currentPage, totalPages - 1));

        int fromIdx = currentPage * PAGE_SIZE;
        int toIdx   = Math.min(fromIdx + PAGE_SIZE, totalFiles);

        for (int fi = fromIdx; fi < toIdx; fi++) {
            var row = fileRows.get(fi);
            final String name = row.path();
            boolean isSel = name.equals(selected);
            String label = (isSel ? "§e▸ " : "§7• ") + row.label()
                    + (row.size() == null || row.size().isEmpty() ? "" : " §8(" + row.size() + ")");

            var fileBtn = Components.button(Text.literal(label), b -> {
                playClickSound();
                SchematicListStore.setSelected(name);
                BlueprintThumbnailTexture.clear();
                GuiEditorPackets.schemLoad(name);
                EditorState.get().armPastePlacement();
                rebuildList();
                rebuildDetail();
            });
            size(fileBtn, Sizing.fill(100), Sizing.fixed(20));
            fileBtn.renderer(EditorStyle.button());
            tooltip(fileBtn, Text.literal(name + (row.size() == null || row.size().isEmpty() ? "" : " (" + row.size() + ")")));
            listContainer.child(w(fileBtn));
        }

        UIButtonStyler.apply(listContainer);

        // ── Pagination bar ────────────────────────────────────────────────────
        if (paginationBar != null) {
            paginationBar.clearChildren();
            if (totalPages > 1) {
                boolean hasPrev = currentPage > 0;
                var prevBtn = Components.button(Text.literal("◀"), b -> {
                    if (currentPage > 0) { currentPage--; rebuildList(); }
                });
                size(prevBtn, Sizing.fixed(20), Sizing.fixed(18));
                prevBtn.renderer(EditorStyle.button());
                if (!hasPrev) prevBtn.active(false);
                paginationBar.child(w(prevBtn));

                // Spacer
                FlowLayout sp = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1));
                paginationBar.child(sp);

                var pageLbl = Components.label(
                    Text.literal("§7" + (currentPage + 1) + " / " + totalPages)
                );
                pageLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                paginationBar.child(w(pageLbl));

                // Spacer
                FlowLayout sp2 = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1));
                paginationBar.child(sp2);

                boolean hasNext = currentPage < totalPages - 1;
                var nextBtn = Components.button(Text.literal("▶"), b -> {
                    if (currentPage < totalPages - 1) { currentPage++; rebuildList(); }
                });
                size(nextBtn, Sizing.fixed(20), Sizing.fixed(18));
                nextBtn.renderer(EditorStyle.button());
                if (!hasNext) nextBtn.active(false);
                paginationBar.child(w(nextBtn));

                UIButtonStyler.apply(paginationBar);
            }
        }
    }

    private void rebuildDetail() {
        if (detailContainer == null) return;
        detailContainer.clearChildren();

        String selected = SchematicListStore.getSelected();
        if (selected == null || selected.isEmpty()) {
            detailContainer.horizontalAlignment(HorizontalAlignment.CENTER);
            detailContainer.verticalAlignment(VerticalAlignment.CENTER);

            var placeholder = Components.label(Text.literal("📦 " + Text.translatable("gui.schematic_browser.no_selection").getString()));
            placeholder.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            detailContainer.child(w(placeholder));

            var subtext = Components.label(Text.literal(Text.translatable("gui.schematic_browser.no_selection_hint").getString()));
            subtext.color(Color.ofArgb(0xFF6B7280));
            detailContainer.child(w(subtext));
            return;
        }

        detailContainer.horizontalAlignment(HorizontalAlignment.LEFT);
        detailContainer.verticalAlignment(VerticalAlignment.TOP);

        // 1. 블루프린트 제목 및 위치
        var nameLbl = Components.label(Text.literal("📄 " + selected));
        nameLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        detailContainer.child(w(nameLbl));

        // 2. 썸네일 프리뷰 영역
        BlueprintThumbnailTexture.ensureRegistered();
        FlowLayout thumbCard = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(148));
        thumbCard.surface(Surface.flat(0xFF141418));
        thumbCard.horizontalAlignment(HorizontalAlignment.CENTER);
        thumbCard.verticalAlignment(VerticalAlignment.CENTER);

        var thumbTexture = Components.texture(
                BlueprintThumbnailTexture.ID,
                0, 0, 32, 32, 32, 32
        );
        size(thumbTexture, Sizing.fixed(128), Sizing.fixed(128));
        thumbCard.child(w(thumbTexture));
        detailContainer.child(thumbCard);

        // 3. 메타데이터 카드
        var entries = SchematicListStore.getEntries();
        String sizeInfo = "";
        for (var e : entries) {
            if (e.name().equals(selected)) {
                sizeInfo = e.size();
                break;
            }
        }

        FlowLayout metaBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        metaBox.gap(2);

        var pathInfoLbl = Components.label(Text.literal("§7" + Text.translatable("gui.schematic_browser.location", "§f" + selected).getString()));
        metaBox.child(w(pathInfoLbl));

        if (!sizeInfo.isEmpty()) {
            var sizeLbl = Components.label(Text.literal("§7" + Text.translatable("gui.schematic_browser.size", "§f" + sizeInfo).getString()));
            metaBox.child(w(sizeLbl));
        }

        var modeLbl = Components.label(Text.literal("§a" + Text.translatable("gui.schematic_browser.paste_tooltip").getString()));
        metaBox.child(w(modeLbl));
        detailContainer.child(metaBox);

        // 4. 액션 버튼 행 (조준점 위치 즉시 배치 / 삭제)
        FlowLayout actionRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        actionRow.gap(6);
        actionRow.verticalAlignment(VerticalAlignment.CENTER);

        var pasteBtn = Components.button(Text.literal("📍 " + Text.translatable("gui.panel.io.place").getString()), b -> {
            playClickSound();
            CommandBuilder.sendPasteCommand();
            closeModal();
        });
        int pasteFill = AdaptiveContainer.fillWeightedPercent(100, 0.60, 6);
        int deleteFill = AdaptiveContainer.fillWeightedPercent(100, 0.40, 6);
        size(pasteBtn, Sizing.fill(pasteFill), Sizing.fixed(22));
        pasteBtn.renderer(ButtonComponent.Renderer.flat(
                0xFF2563EB,
                0xFF3B82F6,
                0xFF1D4ED8
        ));
        UIButtonStyler.markCustomRenderer(pasteBtn);
        tooltip(pasteBtn, Text.translatable("gui.schematic_browser.paste_tooltip"));
        actionRow.child(w(pasteBtn));

        var deleteBtn = Components.button(Text.literal("🗑 ").append(Text.translatable("gui.panel.io.delete")), b -> {
            playClickSound();
            // 1순위 인스크린 확인 모달 연동
            if (mainScreen != null) {
                mainScreen.openDecisionModal(
                        Text.translatable("gui.schematic_browser.delete_title").getString(),
                        Text.translatable("gui.schematic_browser.delete_headline", selected).getString(),
                        Text.translatable("gui.schematic_browser.delete_detail1").getString(),
                        Text.translatable("gui.schematic_browser.delete_detail2").getString(),
                        Text.translatable("gui.panel.io.delete").getString(),
                        Text.translatable("gui.modal.cancel").getString(),
                        0xFFE11D48,
                        () -> {
                            GuiEditorPackets.schemDelete(selected);
                            SchematicListStore.setSelected("");
                            EditorState.get().deactivateActiveTool();
                            GuiEditorPackets.schemList();
                            rebuildList();
                            rebuildDetail();
                        },
                        null
                );
            }
        });
        size(deleteBtn, Sizing.expand(40), Sizing.fixed(22));
        deleteBtn.renderer(ButtonComponent.Renderer.flat(
                0xFF991B1B,
                0xFFDC2626,
                0xFF7F1D1D
        ));
        UIButtonStyler.markCustomRenderer(deleteBtn);
        tooltip(deleteBtn, Text.translatable("gui.schematic_browser.delete_detail1"));
        actionRow.child(w(deleteBtn));

        detailContainer.child(actionRow);
    }

    public void closeModal() {
        playClickSound();
        if (onClose != null) onClose.run();
    }

    private void playClickSound() {
        var mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }
}
