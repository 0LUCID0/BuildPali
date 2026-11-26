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

    public record ShortcutItem(String category, String actionName, String keyCombo) {}

    private static String keyLabel(BuildPaliKeybindingManager km, String id, String fallback) {
        var entry = km.getEntry(id);
        return entry != null ? entry.getName() : fallback;
    }

    private static String tr(String key) {
        return Text.translatable(key).getString();
    }

    private static String withFallbackCombo(String primary, String alt) {
        if (primary == null || primary.isBlank() || "-".equals(primary)) return alt;
        if (primary.equalsIgnoreCase(alt) || primary.toLowerCase(Locale.ROOT).contains(alt.toLowerCase(Locale.ROOT))) {
            return primary;
        }
        return primary + " / " + alt;
    }

    /** 현재 적용된 키맵 프리셋 및 사용자 커스텀 바인딩(Fabric + BuildPaliKeybindingManager)을 실시간 조회한다. */
    private static List<ShortcutItem> collectLiveShortcuts() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        List<ShortcutItem> items = new ArrayList<>();

        // 1. 카메라 및 3D 뷰포트
        items.add(new ShortcutItem("camera", tr("gui.cheat_sheet.action.detach_camera"), GuiEventHandler.getEditorCameraKeyName()));
        items.add(new ShortcutItem("camera", tr("gui.cheat_sheet.action.look_rotate"), tr("gui.cheat_sheet.key.right_drag")));
        items.add(new ShortcutItem("camera", tr("gui.cheat_sheet.action.orbit"), tr("gui.cheat_sheet.key.alt_left_drag")));
        items.add(new ShortcutItem("camera", tr("gui.cheat_sheet.action.pan"), tr("gui.cheat_sheet.key.shift_middle_drag")));
        items.add(new ShortcutItem("camera", tr("gui.cheat_sheet.action.fly_speed"), tr("gui.cheat_sheet.key.scroll_wheel")));
        items.add(new ShortcutItem("camera", keyLabel(km, "camera_teleport", "Teleport Player to Camera"), km.getDisplay("camera_teleport")));
        items.add(new ShortcutItem("camera", keyLabel(km, "camera_return", "Return Camera to Player"), km.getDisplay("camera_return")));
        items.add(new ShortcutItem("camera", keyLabel(km, "precision_zoom", "Precision Zoom"), km.getDisplay("precision_zoom")));

        // 2. 편집 및 선택 도구
        items.add(new ShortcutItem("edit", keyLabel(km, "undo", "Undo"), km.getDisplay("undo")));
        items.add(new ShortcutItem("edit", keyLabel(km, "redo", "Redo"), km.getDisplay("redo")));
        items.add(new ShortcutItem("edit", keyLabel(km, "copy", "Copy Selection"), km.getDisplay("copy")));
        items.add(new ShortcutItem("edit", keyLabel(km, "cut", "Cut Selection"), km.getDisplay("cut")));
        items.add(new ShortcutItem("edit", keyLabel(km, "paste", "Paste at Crosshair Anchor"), km.getDisplay("paste")));
        items.add(new ShortcutItem("edit", keyLabel(km, "rotate", "Rotate Selection Clockwise"), km.getDisplay("rotate")));
        items.add(new ShortcutItem("edit", keyLabel(km, "rotate_rev", "Rotate Counter-Clockwise"), km.getDisplay("rotate_rev")));
        items.add(new ShortcutItem("edit", keyLabel(km, "flip", "Flip Selection on Facing Axis"), km.getDisplay("flip")));
        items.add(new ShortcutItem("edit", keyLabel(km, "pivot_focus", "Focus Selection Pivot Center"), km.getDisplay("pivot_focus")));
        items.add(new ShortcutItem("edit",
                keyLabel(km, "gizmo_grab", "Gizmo Grab") + " / " + keyLabel(km, "gizmo_extrude", "Gizmo Extrude"),
                km.getDisplay("gizmo_grab") + " / " + km.getDisplay("gizmo_extrude")));
        items.add(new ShortcutItem("edit", tr("gui.cheat_sheet.action.gizmo_axis"),
                km.getDisplay("gizmo_axis_x") + " / " + km.getDisplay("gizmo_axis_y") + " / " + km.getDisplay("gizmo_axis_z")));
        items.add(new ShortcutItem("edit", keyLabel(km, "deselect", "Deselect"), km.getDisplay("deselect")));
        items.add(new ShortcutItem("edit", keyLabel(km, "grid_snap", "Cycle 3D Grid Snap Unit"), km.getDisplay("grid_snap")));
        items.add(new ShortcutItem("edit", tr("gui.cheat_sheet.action.brush_radius"), tr("gui.cheat_sheet.key.ctrl_wheel")));

        // 3. 전역 및 인터페이스
        items.add(new ShortcutItem("system", keyLabel(km, "focus_next_zone", "Focus Next Panel Zone"), km.getDisplay("focus_next_zone")));
        items.add(new ShortcutItem("system", keyLabel(km, "focus_prev_zone", "Focus Previous Panel Zone"), km.getDisplay("focus_prev_zone")));
        items.add(new ShortcutItem("system", tr("gui.cheat_sheet.action.cycle_widgets"), "Tab / Shift + Tab"));
        items.add(new ShortcutItem("system", keyLabel(km, "focus_zone_0", "Focus Header Bar"), km.getDisplay("focus_zone_0")));
        items.add(new ShortcutItem("system", keyLabel(km, "focus_zone_1", "Focus Left Dock"), km.getDisplay("focus_zone_1")));
        items.add(new ShortcutItem("system", keyLabel(km, "focus_zone_2", "Focus Viewport"), km.getDisplay("focus_zone_2")));
        items.add(new ShortcutItem("system", keyLabel(km, "focus_zone_3", "Focus Right Dock"), km.getDisplay("focus_zone_3")));
        items.add(new ShortcutItem("system", tr("gui.cheat_sheet.action.toggle_main"), GuiEventHandler.getOpenGuiKeyName()));
        items.add(new ShortcutItem("system", keyLabel(km, "command_palette", "Command Palette"), withFallbackCombo(km.getDisplay("command_palette"), "Ctrl + K")));
        items.add(new ShortcutItem("system", keyLabel(km, "add_selection", "Add Multi-Selection"), km.getDisplay("add_selection")));
        items.add(new ShortcutItem("system", tr("gui.cheat_sheet.action.tool_presets"), km.getPresetRangeDisplay("tool_preset_1", "tool_preset_5")));
        items.add(new ShortcutItem("system", tr("gui.cheat_sheet.action.builder_context"), GuiEventHandler.getBuilderContextKeyName()));
        items.add(new ShortcutItem("system", tr("gui.cheat_sheet.action.sculpt_mode"), GuiEventHandler.getSculptKeyName()));
        items.add(new ShortcutItem("system", tr("gui.cheat_sheet.action.eyedropper"), GuiEventHandler.getEyedropperKeyName()));
        items.add(new ShortcutItem("system", keyLabel(km, "cheat_sheet", "Shortcuts Cheat-Sheet"), withFallbackCombo(km.getDisplay("cheat_sheet"), "Shift + /")));
        items.add(new ShortcutItem("system", tr("gui.cheat_sheet.action.modal_apply_nbt"), "Ctrl + Enter"));
        items.add(new ShortcutItem("system", tr("gui.cheat_sheet.action.close_modal"), "Esc"));
        return items;
    }

    public BuildPaliKeybindCheatSheetModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
    }

    public FlowLayout buildModal() {
        int sw = 854;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) {
            sw = win.getScaledWidth();
        }

        overlay = ModalChrome.backdrop(this::closeModal);

        // 반응형 다이얼로그 카드
        FlowLayout card = ModalChrome.styleCard(AdaptiveContainer.autoCard(0.85, 0.85, 720, 920, 460, 640));
        ModalChrome.bindEscape(card, this::closeModal);

        // 1. 헤더 (타이틀 + 검색창 + ✗ 닫기)
        String placeholder = Text.translatable("gui.cheat_sheet.search").getString();
        int searchW = Math.min(180, Math.max(90, sw / 4));
        searchBox = Components.textBox(Sizing.fixed(searchW), "");
        searchBox.setSuggestion(placeholder);
        searchBox.onChanged().subscribe(text -> {
            filterText = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
            searchBox.setSuggestion(filterText.isEmpty() ? placeholder : null);
            rebuildGrid();
        });
        card.child(ModalChrome.headerBlock(
                Text.translatable("gui.cheat_sheet.title"), null, null, this::closeModal, w(searchBox)));

        // 2. 바디 그리드 (스크롤 컨테이너)
        contentGrid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        contentGrid.gap(10);

        var scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), contentGrid);
        scroll.scrollbar(ScrollContainer.Scrollbar.vanilla());
        scroll.padding(Insets.of(2));
        card.child(scroll);

        // 3. 하단 링크 바 (줄바꿈 허용으로 427px에서도 힌트 클리핑 방지)
        card.child(ModalChrome.separator());
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.gap(8);

        var hintLbl = Components.label(Text.translatable("gui.cheat_sheet.hint"));
        hintLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        hintLbl.sizing(Sizing.expand(), Sizing.content());
        footer.child(w(hintLbl));

        var fullSettingsBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.KEYBOARD, 22, "cheat_sheet.open_settings",
                Text.translatable("gui.cheat_sheet.open_settings"),
                b -> {
                    closeModal();
                    if (mainScreen != null) {
                        mainScreen.modals().openSettingsModal(BuildPaliSettingsModal.CAT_KEYS);
                    }
                });
        footer.child(w(fullSettingsBtn));

        card.child(footer);
        overlay.child(card);

        rebuildGrid();
        MinecraftClient.getInstance().execute(() -> {
            var fh = overlay.focusHandler();
            if (fh != null) fh.focus((Component) (Object) searchBox, Component.FocusSource.MOUSE_CLICK);
        });
        return overlay;
    }

    private void rebuildGrid() {
        if (contentGrid == null) return;
        contentGrid.clearChildren();

        List<ShortcutItem> liveShortcuts = collectLiveShortcuts();
        boolean anyRendered = false;
        anyRendered |= renderCategorySection(liveShortcuts, Text.translatable("gui.cheat_sheet.section.camera").getString(), "camera");
        anyRendered |= renderCategorySection(liveShortcuts, Text.translatable("gui.cheat_sheet.section.edit").getString(), "edit");
        anyRendered |= renderCategorySection(liveShortcuts, Text.translatable("gui.cheat_sheet.section.system").getString(), "system");

        if (!anyRendered) {
            var emptyLbl = Components.label(Text.translatable("gui.cheat_sheet.no_match"));
            emptyLbl.horizontalSizing(Sizing.fill(100));
            emptyLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            contentGrid.child(w(emptyLbl));
        }

        UIButtonStyler.apply(contentGrid);
    }

    private boolean renderCategorySection(List<ShortcutItem> allShortcuts, String sectionTitle, String categoryKey) {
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

        if (matched.isEmpty()) return false;

        // 섹션 카드 컨테이너
        FlowLayout sectionCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        sectionCard.surface(EditorStyle.modalSectionSurface());
        sectionCard.padding(Insets.of(8));
        sectionCard.gap(4);

        // 섹션 헤더
        var secLbl = Components.label(Text.literal(sectionTitle));
        secLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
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
        return true;
    }

    public static List<List<String>> parseKeyComboGroups(String combo) {
        List<List<String>> groups = new ArrayList<>();
        if (combo == null || combo.isBlank()) return groups;
        for (String alt : combo.split(" / ")) {
            List<String> chord = new ArrayList<>();
            for (String part : alt.split("\\s*\\+\\s*")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) chord.add(trimmed);
            }
            if (!chord.isEmpty()) groups.add(chord);
        }
        return groups;
    }

    private FlowLayout renderKeyBadge(String combo) {
        FlowLayout badgeBox = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        badgeBox.verticalAlignment(VerticalAlignment.CENTER);
        badgeBox.gap(2);

        List<List<String>> groups = parseKeyComboGroups(combo);
        for (int g = 0; g < groups.size(); g++) {
            if (g > 0) {
                var slash = Components.label(Text.literal("/"));
                slash.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                badgeBox.child(w(slash));
            }
            List<String> parts = groups.get(g);
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) {
                    var plus = Components.label(Text.literal("+"));
                    plus.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                    badgeBox.child(w(plus));
                }

                String part = parts.get(i);
                FlowLayout pill = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(16));
                pill.verticalAlignment(VerticalAlignment.CENTER);
                pill.surface(EditorStyle.borderedSurface(EditorStyle.Token.PILL_BG, EditorStyle.Token.BORDER));
                pill.padding(Insets.of(1, 1, 4, 4));

                var kLbl = Components.label(Text.literal(part));
                kLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
                pill.child(w(kLbl));

                badgeBox.child(pill);
            }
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
