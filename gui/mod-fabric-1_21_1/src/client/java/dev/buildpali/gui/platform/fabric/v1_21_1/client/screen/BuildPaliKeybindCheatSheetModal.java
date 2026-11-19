package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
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

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import java.util.Locale;

/**
 *  단축키 치트시트 모달 (BuildPaliKeybindCheatSheetModal)
 *
 * <p>3D 카메라 네비게이션, 빌딩/선택 도구 조작, 클립보드 및 전역 단축키를
 * 직관적인 뱃지 UI와 실시간 검색 기능으로 한눈에 열람할 수 있는 인스크린 레퍼런스 모달입니다.</p>
 */
public final class BuildPaliKeybindCheatSheetModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private FlowLayout contentGrid;
    private TextBoxComponent searchBox;
    private String filterText = "";
    private boolean ignoreFirstBackdropClick = true;

    public record ShortcutItem(String category, String actionName, String keyCombo) {}

    /** 현재 적용된 키맵 프리셋 및 사용자 커스텀 바인딩(Fabric + BuildPaliKeybindingManager)을 실시간 조회한다. */
    private static List<ShortcutItem> collectLiveShortcuts() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        List<ShortcutItem> items = new ArrayList<>();

        // 1. 카메라 및 3D 뷰포트
        items.add(new ShortcutItem("camera", "Toggle Detached 3D Camera", GuiEventHandler.getEditorCameraKeyName()));
        items.add(new ShortcutItem("camera", "Look / Rotate Viewport", "Right Drag"));
        items.add(new ShortcutItem("camera", "Orbit Around Target / Pivot", "Alt + Left Drag"));
        items.add(new ShortcutItem("camera", "Pan Camera View", "Shift + Middle Drag"));
        items.add(new ShortcutItem("camera", "Adjust Flying Speed", "Scroll Wheel"));
        items.add(new ShortcutItem("camera", "Teleport Player to Camera", km.getDisplay("camera_teleport")));
        items.add(new ShortcutItem("camera", "Return Camera to Player", km.getDisplay("camera_return")));
        items.add(new ShortcutItem("camera", "Precision Zoom", km.getDisplay("precision_zoom")));

        // 2. 편집 및 선택 도구
        items.add(new ShortcutItem("edit", "Undo Last Action", km.getDisplay("undo")));
        items.add(new ShortcutItem("edit", "Redo Action", km.getDisplay("redo")));
        items.add(new ShortcutItem("edit", "Redo (Alternative)", km.getDisplay("redo_alt")));
        items.add(new ShortcutItem("edit", "Copy Selection to Clipboard", km.getDisplay("copy")));
        items.add(new ShortcutItem("edit", "Cut Selection", km.getDisplay("cut")));
        items.add(new ShortcutItem("edit", "Paste at Crosshair Anchor", km.getDisplay("paste")));
        items.add(new ShortcutItem("edit", "Rotate Selection Clockwise", km.getDisplay("rotate")));
        items.add(new ShortcutItem("edit", "Rotate Counter-Clockwise", km.getDisplay("rotate_rev")));
        items.add(new ShortcutItem("edit", "Flip Selection on Facing Axis", km.getDisplay("flip")));
        items.add(new ShortcutItem("edit", "Focus Selection Pivot Center", km.getDisplay("pivot_focus")));
        items.add(new ShortcutItem("edit", "Gizmo Grab / Extrude", km.getDisplay("gizmo_grab") + " / " + km.getDisplay("gizmo_extrude")));
        items.add(new ShortcutItem("edit", "Deselect Selection Box", km.getDisplay("deselect")));
        items.add(new ShortcutItem("edit", "Cycle 3D Grid Snap Unit", km.getDisplay("grid_snap")));
        items.add(new ShortcutItem("edit", "Adjust Brush / Shape Radius", "Ctrl + Wheel"));

        // 3. 전역 및 인터페이스
        items.add(new ShortcutItem("system", "Cycle Active Panel Focus", km.getDisplay("focus_next_zone")));
        items.add(new ShortcutItem("system", "Cycle Panel Focus Backward", km.getDisplay("focus_prev_zone")));
        items.add(new ShortcutItem("system", "Cycle Widgets Inside Panel", "Tab / Shift + Tab"));
        items.add(new ShortcutItem("system", "Focus Header Menu Bar", km.getDisplay("focus_zone_0")));
        items.add(new ShortcutItem("system", "Focus Left Dock Panel", km.getDisplay("focus_zone_1")));
        items.add(new ShortcutItem("system", "Focus Central Viewport", km.getDisplay("focus_zone_2")));
        items.add(new ShortcutItem("system", "Focus Right Dock Panel", km.getDisplay("focus_zone_3")));
        items.add(new ShortcutItem("system", "Toggle Editor Main Screen", GuiEventHandler.getOpenGuiKeyName()));
        items.add(new ShortcutItem("system", "Open Command Palette / Search", km.getDisplay("command_palette")));
        items.add(new ShortcutItem("system", "Add Multi-Selection", km.getDisplay("add_selection")));
        items.add(new ShortcutItem("system", "Tool Presets (1-5)", km.getPresetRangeDisplay("tool_preset_1", "tool_preset_5")));
        items.add(new ShortcutItem("system", "Builder Context Menu", GuiEventHandler.getBuilderContextKeyName()));
        items.add(new ShortcutItem("system", "Toggle Sculpt Mode", GuiEventHandler.getSculptKeyName()));
        items.add(new ShortcutItem("system", "Block Eyedropper", GuiEventHandler.getEyedropperKeyName()));
        items.add(new ShortcutItem("system", "Shortcuts Cheat-Sheet", km.getDisplay("cheat_sheet")));
        items.add(new ShortcutItem("system", "Close Active Modal / Deselect Tool", "Esc"));
        return items;
    }

    public BuildPaliKeybindCheatSheetModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
    }

    public FlowLayout buildModal() {
        int sw = 854, sh = 480;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) {
            sw = win.getScaledWidth();
            sh = win.getScaledHeight();
        }

        overlay = AdaptiveContainer.screenOverlay();
        overlay.positioning(Positioning.absolute(0, 0));
        overlay.surface(Surface.BLANK); // ScreenDimRenderer handles dimming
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
        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 720, 920, 460, 640);
        card.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));
        card.padding(Insets.of(12));
        card.gap(8);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 헤더 (아이콘 + 타이틀 + 검색창 + ✗ 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.gap(8);

        var titleLbl = Components.label(Text.literal("" + Text.translatable("gui.cheat_sheet.title").getString()));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        titleLbl.sizing(Sizing.content(), Sizing.content());
        header.child(w(titleLbl));

        // 실시간 검색창
        String placeholder = Text.translatable("gui.cheat_sheet.search").getString();
        searchBox = Components.textBox(Sizing.fixed(180), "");
        searchBox.setSuggestion(placeholder);
        searchBox.onChanged().subscribe(text -> {
            filterText = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
            searchBox.setSuggestion(filterText.isEmpty() ? placeholder : null);
            rebuildGrid();
        });
        header.child(w(searchBox));

        // 여백 확장
        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1));
        header.child(spacer);

        var closeBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> closeModal()));
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));
        header.child(w(closeBtn));
        card.child(header);

        // 2. 바디 그리드 (스크롤 컨테이너)
        contentGrid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        contentGrid.gap(10);

        var scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), contentGrid);
        scroll.scrollbar(ScrollContainer.Scrollbar.vanilla());
        scroll.padding(Insets.of(2));
        card.child(scroll);

        // 3. 하단 링크 바
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.gap(8);

        var hintLbl = Components.label(Text.literal("" + Text.translatable("gui.cheat_sheet.hint").getString()));
        hintLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        hintLbl.sizing(Sizing.expand(), Sizing.content());
        footer.child(w(hintLbl));

        var fullSettingsBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.KEYBOARD, 22, "cheat_sheet.open_settings",
                Text.translatable("gui.cheat_sheet.open_settings"),
                b -> {
                    playClickSound();
                    closeModal();
                    if (mainScreen != null) {
                        mainScreen.modals().openSettingsModal(BuildPaliSettingsModal.CAT_KEYS);
                    }
                });
        footer.child(w(fullSettingsBtn));

        card.child(footer);
        overlay.child(card);

        rebuildGrid();
        return overlay;
    }

    private void rebuildGrid() {
        if (contentGrid == null) return;
        contentGrid.clearChildren();

        List<ShortcutItem> liveShortcuts = collectLiveShortcuts();
        // 3개 카테고리별 섹션 렌더링
        renderCategorySection(liveShortcuts, "3D Camera & Viewport Navigation", "camera");
        renderCategorySection(liveShortcuts, "Editor Tools & Selection", "edit");
        renderCategorySection(liveShortcuts, "Global & Interface Hotkeys", "system");

        UIButtonStyler.apply(contentGrid);
    }

    private void renderCategorySection(List<ShortcutItem> allShortcuts, String sectionTitle, String categoryKey) {
        List<ShortcutItem> matched = new ArrayList<>();
        for (var item : allShortcuts) {
            if (!item.category.equals(categoryKey)) continue;
            if (!filterText.isEmpty()) {
                boolean matchAction = item.actionName.toLowerCase(Locale.ROOT).contains(filterText);
                boolean matchKey = item.keyCombo.toLowerCase(Locale.ROOT).contains(filterText);
                if (!matchAction && !matchKey) continue;
            }
            matched.add(item);
        }

        if (matched.isEmpty()) return;

        // 섹션 카드 컨테이너
        FlowLayout sectionCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        sectionCard.surface(EditorStyle.surface(EditorStyle.Token.TOOLBAR_BG));
        sectionCard.padding(Insets.of(8));
        sectionCard.gap(4);

        // 섹션 헤더
        var secLbl = Components.label(Text.literal(sectionTitle));
        secLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        sectionCard.child(w(secLbl));

        var win = MinecraftClient.getInstance().getWindow();
        int cols = (win != null && win.getScaledWidth() < 540) ? 1 : 2;
        Sizing itemSizing = cols == 1 ? Sizing.fill(100) : Sizing.expand(50);

        FlowLayout itemsRow = null;
        for (int i = 0; i < matched.size(); i++) {
            if (cols == 1 || i % 2 == 0) {
                itemsRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
                itemsRow.gap(8);
                sectionCard.child(itemsRow);
            }

            var item = matched.get(i);
            FlowLayout itemBox = Containers.horizontalFlow(itemSizing, Sizing.content());   // as tall as a wrapped name
            itemBox.verticalAlignment(VerticalAlignment.CENTER);
            itemBox.surface(EditorStyle.surface(EditorStyle.Token.PANEL_HEADER_BG));
            itemBox.padding(Insets.of(3, 3, 6, 6));
            itemBox.gap(6);

            var actLbl = Components.label(Text.literal(item.actionName));
            actLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
            actLbl.sizing(Sizing.expand(), Sizing.content());
            itemBox.child(w(actLbl));

            // 키 뱃지
            itemBox.child(renderKeyBadge(item.keyCombo));

            if (itemsRow != null) {
                itemsRow.child(itemBox);
            }
        }

        // 홀수 개수일 경우 빈 공간 채우기
        if (cols == 2 && matched.size() % 2 != 0 && itemsRow != null) {
            FlowLayout dummy = Containers.horizontalFlow(Sizing.expand(50), Sizing.fixed(24));
            itemsRow.child(dummy);
        }

        contentGrid.child(sectionCard);
    }

    private FlowLayout renderKeyBadge(String combo) {
        FlowLayout badgeBox = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        badgeBox.verticalAlignment(VerticalAlignment.CENTER);
        badgeBox.gap(2);

        String[] parts = combo.split(" \\+ ");
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                var plus = Components.label(Text.literal("+"));
                plus.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                badgeBox.child(w(plus));
            }

            String part = parts[i].trim();
            FlowLayout pill = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(16));
            pill.verticalAlignment(VerticalAlignment.CENTER);
            pill.surface(EditorStyle.surface(EditorStyle.Token.PILL_BG));
            pill.padding(Insets.of(1, 1, 4, 4));

            var kLbl = Components.label(Text.literal(part));
            kLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            pill.child(w(kLbl));

            badgeBox.child(pill);
        }

        return badgeBox;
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
