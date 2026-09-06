package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * ⌨ 1순위: 단축키 커스텀 & 실시간 리바인딩 & 웰컴 온보딩 프리셋 전담 패널
 */
public final class KeybindingsSettingsPanel implements SettingsCategoryPanel {

    private static String listeningKeyId = null;
    private static final java.util.Map<String, ButtonComponent> KEY_BUTTONS = new java.util.HashMap<>();

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        KEY_BUTTONS.clear();
        listeningKeyId = null;
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(4));
        panel.gap(5);

        // ── 웰컴 온보딩 키셋 프리셋 선택 카드 ──
        FlowLayout presetCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        presetCard.surface(Surface.flat(0xFF1E1E22));
        presetCard.padding(Insets.of(6));
        presetCard.gap(4);

        var welcomeTitle = Components.label(Text.literal("3D 툴 키셋 빠른 온보딩 (Preset Switcher)"));
        welcomeTitle.color(Color.ofArgb(0xFF4A9EFF));
        presetCard.child(welcomeTitle);

        // 좁은 화면에서도 오버플로 없이: 전체폭 버튼을 세로로 스택(presetCard가 verticalFlow).
        presetCard.child(w(presetBtn("Blender", KeymapPresetManager.Preset.BLENDER, mainScreen)));
        presetCard.child(w(presetBtn("WorldEdit", KeymapPresetManager.Preset.WORLDEDIT_AXIOM, mainScreen)));
        presetCard.child(w(presetBtn("VS Code", KeymapPresetManager.Preset.VS_CODE, mainScreen)));
        presetCard.child(w(presetBtn("기본값", KeymapPresetManager.Preset.BUILDPALI, mainScreen)));
        panel.child(presetCard);

        var headerLbl = Components.label(Text.literal("⌨ 단축키 매핑 (클릭 후 새 키 조합 입력 · 중복 시 빨간색)"));
        headerLbl.color(Color.ofArgb(0xFFFFAA00));
        panel.child(headerLbl);

        var manager = BuildPaliKeybindingManager.get();
        for (BuildPaliKeybindingManager.KeyScope scope : BuildPaliKeybindingManager.KeyScope.values()) {
            var entries = manager.getEntriesByScope(scope);
            if (entries.isEmpty()) continue;
            panel.child(scopeHeader(scope));
            for (BuildPaliKeybindingManager.KeyEntry entry : entries) {
                panel.child(keyRow(entry, mainScreen));
            }
        }
        refreshAllButtons();

        return panel;
    }

    private FlowLayout scopeHeader(BuildPaliKeybindingManager.KeyScope scope) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(15));
        row.surface(Surface.flat(0xFF23232A)).padding(Insets.of(2, 2, 4, 4));
        var lbl = Components.label(Text.literal("▾ " + scope.display + " 단축키"));
        lbl.color(Color.ofArgb(0xFF7FB0FF));
        row.child(lbl);
        return row;
    }

    private ButtonComponent presetBtn(String title, KeymapPresetManager.Preset preset, BuildPaliOwoMainScreen mainScreen) {
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.2f));
            KeymapPresetManager.applyPreset(preset);
        });
        // 고정폭 대신 expand로 행 폭 안에서 균등 분배 — 좁은 화면에서 우측 튀어나옴/잘림 방지.
        size(btn, Sizing.fill(100), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(0xFF2D2D32, 0xFF4A9EFF, 0xFF18181A));
        tooltip(btn, Text.literal(preset.desc));
        return btn;
    }

    private FlowLayout keyRow(BuildPaliKeybindingManager.KeyEntry entry, BuildPaliOwoMainScreen mainScreen) {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(1).padding(Insets.of(1, 1, 0, 0));

        var lbl = Components.label(Text.literal("\u2022 " + entry.name));
        lbl.color(Color.ofArgb(0xFFCCCCCC));
        col.child(lbl);

        boolean isListening = entry.id.equals(listeningKeyId);
        String displayStr = isListening ? "> \ud0a4 \uc785\ub825 <" : "[" + entry.getKeyDisplay() + "]";

        var keyBtn = Components.button(Text.literal(displayStr), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            startListening(entry.id);
        });
        size(keyBtn, Sizing.fill(100), Sizing.fixed(16));
        keyBtn.renderer(ButtonComponent.Renderer.flat(
                isListening ? 0xFFFFAA00 : 0xFF222224,
                0xFF3A3A3C,
                0xFF141416
        ));
        tooltip(keyBtn, Text.literal("\ud074\ub9ad \ud6c4 Ctrl/Shift/Alt + \ud0a4 \uc870\ud569\uc73c\ub85c \uc7ac\uc124\uc815"));
        KEY_BUTTONS.put(entry.id, keyBtn);
        col.child(w(keyBtn));
        return col;
    }

    /** 리바인드 리스닝 중인지 여부. */
    public static boolean isListening() { return listeningKeyId != null; }

    private static void refreshButton(String id) {
        ButtonComponent b = KEY_BUTTONS.get(id);
        var entry = BuildPaliKeybindingManager.get().getEntry(id);
        if (b != null && entry != null) {
            boolean conflict = BuildPaliKeybindingManager.get().hasConflict(entry);
            var msg = Text.literal("[" + entry.getKeyDisplay() + "]");
            if (conflict) msg.styled(s -> s.withColor(net.minecraft.text.TextColor.fromRgb(0xFF5555)));
            b.setMessage(msg);
            b.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF141416));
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
            var msg = Text.literal("> \ud0a4 \uc785\ub825 <");
            msg.styled(s -> s.withColor(net.minecraft.text.TextColor.fromRgb(0xFFAA00)));
            b.setMessage(msg);
            b.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF141416));
        }
    }

    /** 리스닝 중 눌린 키를 캡처해 리바인드한다(스크롤 리셋 없이 버튼만 갱신). */
    public static boolean handleRebindKey(int keyCode, int modifiers) {
        if (listeningKeyId == null) return false;
        String id = listeningKeyId;
        if (keyCode == 256) { listeningKeyId = null; refreshButton(id); return true; } // ESC 취소
        if (keyCode == 340 || keyCode == 344 || keyCode == 341 || keyCode == 345 || keyCode == 342 || keyCode == 346) return true;
        boolean ctrl = (modifiers & 0x2) != 0;
        boolean shift = (modifiers & 0x1) != 0;
        boolean alt = (modifiers & 0x4) != 0;
        BuildPaliKeybindingManager.get().rebind(id, ctrl, shift, alt, keyCode);
        listeningKeyId = null;
        refreshAllButtons();
        return true;
    }
}
