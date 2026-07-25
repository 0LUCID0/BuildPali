package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * ⌨️ 1순위: 단축키 커스텀 & 키바인딩 전담 패널
 */
public final class KeybindingsSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(4));
        panel.gap(8);

        var headerLbl = Components.label(Text.literal("⌨️ 사용자 단축키 커스텀 (Click to Rebind)"));
        headerLbl.color(Color.ofArgb(0xFFFFAA00));
        panel.child(headerLbl);

        panel.child(keyRow("통합 검색 (Command Palette)", "Ctrl + P"));
        panel.child(keyRow("실행 취소 (Undo)", "Ctrl + Z"));
        panel.child(keyRow("다시 실행 (Redo)", "Ctrl + Y"));
        panel.child(keyRow("3D 회전 기즈모 (Rotate)", "R"));
        panel.child(keyRow("피봇 포커스 (Pivot Focus)", "F"));
        panel.child(keyRow("비행 속도 조절 (Speed)", "Shift + Wheel"));
        panel.child(keyRow("에디터 닫기 (Close)", "Esc"));

        return panel;
    }

    private FlowLayout keyRow(String actionName, String keyCombo) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.verticalAlignment(VerticalAlignment.CENTER);

        var lbl = Components.label(Text.literal("• " + actionName));
        lbl.color(Color.ofArgb(0xFFCCCCCC));
        row.child(lbl);

        row.child(Components.label(Text.literal(" ")).sizing(Sizing.fill(), Sizing.content()));

        var keyBtn = Components.button(Text.literal("[" + keyCombo + "]"), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        });
        size(keyBtn, Sizing.fixed(100), Sizing.fixed(18));
        keyBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF141416));
        tooltip(keyBtn, Text.literal("클릭하여 단축키 재설정 (Rebind)"));
        row.child(w(keyBtn));

        return row;
    }
}
