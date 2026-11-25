package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import org.lwjgl.glfw.GLFW;
import net.minecraft.text.TextColor;
import net.minecraft.client.MinecraftClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import java.util.HashMap;
import java.util.Map;

/**
 *  1순위: 단축키 커스텀 & 실시간 리바인딩 & 웰컴 온보딩 프리셋 전담 패널
 */
public final class KeybindingsSettingsPanel implements SettingsCategoryPanel {

    private static String listeningKeyId = null;
    private static boolean showOnlyConflicts = false;
    private static final Map<String, ButtonComponent> KEY_BUTTONS = new HashMap<>();
    private static FlowLayout activeKeysContainer;
    private static BuildPaliOwoMainScreen activeMainScreen;
    private static ButtonComponent activeAllBtn;
    private static ButtonComponent activeConflictBtn;

    public static void setShowOnlyConflicts(boolean value) {
        showOnlyConflicts = value;
        if (activeKeysContainer != null) {
            updateFilterView();
        }
    }

    public static boolean isShowOnlyConflicts() {
        return showOnlyConflicts;
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        activeMainScreen = mainScreen;
        KEY_BUTTONS.clear();
        listeningKeyId = null;
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(4));
        panel.gap(5);

        // ── 웰컴 온보딩 키셋 프리셋 선택 카드 ──
        FlowLayout presetCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        presetCard.surface(EditorStyle.surface(EditorStyle.Token.TOOLBAR_BG));
        presetCard.padding(Insets.of(6));
        presetCard.gap(4);

        var welcomeTitle = Components.label(Text.translatable("gui.settings.keys.preset_switcher"));
        welcomeTitle.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        presetCard.child(welcomeTitle);

        FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        row1.gap(4);
        row1.child(w(presetBtn(KeymapPresetManager.Preset.BLENDER, mainScreen)));
        row1.child(w(presetBtn(KeymapPresetManager.Preset.WORLDEDIT_AXIOM, mainScreen)));
        presetCard.child(row1);

        FlowLayout row2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        row2.gap(4);
        row2.child(w(presetBtn(KeymapPresetManager.Preset.VS_CODE, mainScreen)));
        row2.child(w(presetBtn(KeymapPresetManager.Preset.BUILDPALI, mainScreen)));
        presetCard.child(row2);
        panel.child(presetCard);

        var headerLbl = Components.label(Text.translatable("gui.settings.keys.mapping_header"));
        headerLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        headerLbl.horizontalSizing(Sizing.fill(100));   // wraps
        panel.child(headerLbl);

        var controlsHint = Components.label(Text.translatable("gui.settings.keys.vanilla_controls_hint"));
        controlsHint.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        controlsHint.horizontalSizing(Sizing.fill(100));
        panel.child(controlsHint);

        // ── 필터 토글 바 (전체 보기 vs 충돌 키만 보기) ──
        FlowLayout filterBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        filterBar.gap(6);
        filterBar.verticalAlignment(VerticalAlignment.CENTER);

        activeAllBtn = BPViewBuilder.squareToggleBtn(GuiIconResources.LIST_VIEW, 18, "keys.filter.all",
                Text.translatable("gui.settings.keys.filter.all"), () -> !showOnlyConflicts, b -> {
            showOnlyConflicts = false;
            updateFilterView();
        });
        filterBar.child(w(activeAllBtn));

        activeConflictBtn = Components.button(Text.literal(""), b -> {
            var mgr = BuildPaliKeybindingManager.get();
            if (mgr.hasAnyConflict()) {
                showOnlyConflicts = !showOnlyConflicts;
                updateFilterView();
            }
        });
        size(activeConflictBtn, Sizing.expand(100), Sizing.fixed(18));
        filterBar.child(w(activeConflictBtn));
        panel.child(filterBar);

        activeKeysContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        activeKeysContainer.gap(4);
        panel.child(activeKeysContainer);

        updateFilterView();

        return panel;
    }

    public static void updateFilterView() {
        if (activeKeysContainer == null) return;
        var mgr = BuildPaliKeybindingManager.get();
        long conflictCount = mgr.getKeybindings().values().stream()
                .filter(mgr::hasConflict)
                .count();

        if (conflictCount == 0) {
            showOnlyConflicts = false;
        }

        if (activeConflictBtn != null) {
            if (conflictCount > 0) {
                Text conflictMsg = Text.translatable("gui.settings.keys.filter.conflicts_count", conflictCount);
                activeConflictBtn.setMessage(showOnlyConflicts
                        ? EditorStyle.styledTextOn(conflictMsg, Semantic.DANGER_PRESSED)
                        : Text.literal(conflictMsg.getString()).styled(s -> s.withColor(EditorStyle.semanticDangerText())));
                activeConflictBtn.renderer(showOnlyConflicts ? EditorStyle.dangerButton() : EditorStyle.button());
                activeConflictBtn.textShadow(false);
                UIButtonStyler.markCustomRenderer(activeConflictBtn);
                tooltip(activeConflictBtn, Text.translatable("gui.settings.keys.filter.conflicts_tooltip"));
            } else {
                Text okMsg = Text.translatable("gui.settings.keys.filter.no_conflicts");
                activeConflictBtn.setMessage(Text.literal(okMsg.getString())
                        .styled(s -> s.withColor(EditorStyle.semanticSuccessText())));
                activeConflictBtn.renderer(EditorStyle.button());
                activeConflictBtn.textShadow(false);
                UIButtonStyler.markCustomRenderer(activeConflictBtn);
                tooltip(activeConflictBtn, Text.translatable("gui.settings.keys.filter.no_conflicts_tooltip"));
            }
        }

        activeKeysContainer.clearChildren();
        KEY_BUTTONS.clear();

        boolean anyAdded = false;
        for (BuildPaliKeybindingManager.KeyScope scope : BuildPaliKeybindingManager.KeyScope.values()) {
            List<BuildPaliKeybindingManager.KeyEntry> entries = mgr.getEntriesByScope(scope);
            if (showOnlyConflicts) {
                entries = entries.stream().filter(mgr::hasConflict).toList();
            }
            if (!entries.isEmpty()) {
                anyAdded = true;
                activeKeysContainer.child(scopeHeader(scope));
                for (BuildPaliKeybindingManager.KeyEntry entry : entries) {
                    activeKeysContainer.child(keyRow(entry, activeMainScreen));
                }
            }
        }

        if (showOnlyConflicts && !anyAdded) {
            FlowLayout emptyBox = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(25));
            emptyBox.verticalAlignment(VerticalAlignment.CENTER);
            emptyBox.horizontalAlignment(HorizontalAlignment.CENTER);
            var emptyLbl = Components.label(Text.translatable("gui.settings.keys.filter.all_resolved"));
            emptyLbl.color(Color.ofArgb(EditorStyle.semanticSuccessText()));
            emptyBox.child(emptyLbl);
            activeKeysContainer.child(emptyBox);
        }

        refreshAllButtons();
    }

    private static FlowLayout scopeHeader(BuildPaliKeybindingManager.KeyScope scope) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(15));
        row.surface(EditorStyle.surface(Token.PANEL_HEADER_BG)).padding(Insets.of(2, 2, 4, 4));
        var lbl = Components.label(Text.translatable("gui.settings.keys.scope_header", scope.getDisplayText()));
        lbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        row.child(lbl);
        return row;
    }

    private static ButtonComponent presetBtn(KeymapPresetManager.Preset preset, BuildPaliOwoMainScreen mainScreen) {
        var btn = Components.button(preset.getTitleText(), b -> {
            MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.2f));
            KeymapPresetManager.applyPreset(preset);
            if (activeKeysContainer != null) {
                updateFilterView();
            } else {
                refreshAllButtons();
            }
        });
        size(btn, Sizing.fill(48), Sizing.fixed(16));
        btn.renderer(EditorStyle.button());
        tooltip(btn, preset.getDescText());
        return btn;
    }

    private static FlowLayout keyRow(BuildPaliKeybindingManager.KeyEntry entry, BuildPaliOwoMainScreen mainScreen) {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(1).padding(Insets.of(1, 1, 0, 0));

        boolean conflict = BuildPaliKeybindingManager.get().hasConflict(entry);
        var lbl = Components.label(Text.literal("• ").append(entry.getNameText()).append(conflict ? Text.translatable("gui.settings.keys.conflict_tag") : Text.empty()));
        lbl.color(Color.ofArgb(conflict ? EditorStyle.semanticDangerText() : EditorStyle.get(Token.TEXT)));
        col.child(lbl);

        boolean isListening = entry.id.equals(listeningKeyId);
        Text displayTxt = isListening ? Text.translatable("gui.settings.keys.press_key") : Text.literal("[" + entry.getKeyDisplay() + "]");

        var keyBtn = Components.button(displayTxt, b -> {
            MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            startListening(entry.id);
        });
        size(keyBtn, Sizing.fill(100), Sizing.fixed(16));
        applyKeyButtonStyle(keyBtn, displayTxt, isListening, conflict);
        var tipText = Text.translatable("gui.settings.keys.rebind_tooltip");
        if (conflict) {
            tipText = tipText.copy().append(Text.translatable("gui.settings.keys.conflict_suffix"));
        }
        tooltip(keyBtn, tipText);
        KEY_BUTTONS.put(entry.id, keyBtn);
        col.child(w(keyBtn));
        return col;
    }

    private static void applyKeyButtonStyle(ButtonComponent btn, Text text, boolean listening, boolean conflict) {
        if (listening) {
            btn.setMessage(EditorStyle.styledButtonText(text, true));
            btn.renderer(EditorStyle.chip(true));
        } else if (conflict) {
            btn.setMessage(EditorStyle.styledTextOn(text, Semantic.DANGER_PRESSED));
            btn.renderer(EditorStyle.dangerButton());
        } else {
            btn.setMessage(EditorStyle.styledButtonText(text, false));
            btn.renderer(EditorStyle.button());
        }
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
    }

    /** 리바인드 리스닝 중인지 여부. */
    public static boolean isListening() { return listeningKeyId != null; }

    private static void refreshButton(String id) {
        ButtonComponent b = KEY_BUTTONS.get(id);
        var entry = BuildPaliKeybindingManager.get().getEntry(id);
        if (b != null && entry != null) {
            boolean conflict = BuildPaliKeybindingManager.get().hasConflict(entry);
            applyKeyButtonStyle(b, Text.literal("[" + entry.getKeyDisplay() + "]"), false, conflict);
        }
    }

    /** 모든 키 버튼 색상을 충돌 여부에 맞춰 갱신(리스닝 중 버튼은 제외). */
    private static void refreshAllButtons() {
        for (String id : KEY_BUTTONS.keySet()) {
            if (id.equals(listeningKeyId)) continue;
            refreshButton(id);
        }
    }

    private static void startListening(String id) {
        if (listeningKeyId != null && !listeningKeyId.equals(id)) refreshButton(listeningKeyId);
        listeningKeyId = id;
        ButtonComponent b = KEY_BUTTONS.get(id);
        if (b != null) {
            applyKeyButtonStyle(b, Text.translatable("gui.settings.keys.press_key"), true, false);
        }
    }

    /** 리스닝 중 눌린 키를 캡처해 리바인드한다(스크롤 리셋 없이 버튼만 갱신). */
    public static boolean handleRebindKey(int keyCode, int modifiers) {
        if (listeningKeyId == null) return false;
        String id = listeningKeyId;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) { listeningKeyId = null; refreshButton(id); return true; } // ESC 취소
        if (keyCode == GLFW.GLFW_KEY_LEFT_SHIFT || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT
                || keyCode == GLFW.GLFW_KEY_LEFT_CONTROL || keyCode == GLFW.GLFW_KEY_RIGHT_CONTROL
                || keyCode == GLFW.GLFW_KEY_LEFT_ALT || keyCode == GLFW.GLFW_KEY_RIGHT_ALT) return true;
        boolean ctrl = (modifiers & 0x2) != 0;
        boolean shift = (modifiers & 0x1) != 0;
        boolean alt = (modifiers & 0x4) != 0;
        BuildPaliKeybindingManager.get().rebind(id, ctrl, shift, alt, keyCode);
        listeningKeyId = null;
        if (activeKeysContainer != null) {
            updateFilterView();
        } else {
            refreshAllButtons();
        }
        return true;
    }
}
