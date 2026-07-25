package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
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
 * ⌨️ 1순위: 단축키 커스텀 & 실시간 리바인딩 전담 패널
 */
public final class KeybindingsSettingsPanel implements SettingsCategoryPanel {

    private String listeningKeyId = null;

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(4));
        panel.gap(6);

        var headerLbl = Components.label(Text.literal("⌨️ 전역 단축키 커스텀 매핑 (Click to Rebind)"));
        headerLbl.color(Color.ofArgb(0xFFFFAA00));
        panel.child(headerLbl);

        var manager = BuildPaliKeybindingManager.get();

        for (BuildPaliKeybindingManager.KeyEntry entry : manager.getKeybindings().values()) {
            panel.child(keyRow(entry, mainScreen));
        }

        return panel;
    }

    private FlowLayout keyRow(BuildPaliKeybindingManager.KeyEntry entry, BuildPaliOwoMainScreen mainScreen) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.verticalAlignment(VerticalAlignment.CENTER);

        var lbl = Components.label(Text.literal("• " + entry.name));
        lbl.color(Color.ofArgb(0xFFCCCCCC));
        row.child(lbl);

        row.child(Components.label(Text.literal(" ")).sizing(Sizing.fill(), Sizing.content()));

        boolean isListening = entry.id.equals(listeningKeyId);
        String displayStr = isListening ? "> 키 입력 대기 <" : "[" + entry.getKeyDisplay() + "]";

        var keyBtn = Components.button(Text.literal(displayStr), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            listeningKeyId = isListening ? null : entry.id;
            b.setMessage(Text.literal(entry.id.equals(listeningKeyId) ? "> 키 입력 대기 <" : "[" + entry.getKeyDisplay() + "]"));
        });
        size(keyBtn, Sizing.fixed(115), Sizing.fixed(18));

        keyBtn.renderer(ButtonComponent.Renderer.flat(
                isListening ? 0xFFFFAA00 : 0xFF222224,
                0xFF3A3A3C,
                0xFF141416
        ));

        tooltip(keyBtn, Text.literal("클릭 후 Ctrl/Shift/Alt + 키 조합으로 재설정"));
        row.child(w(keyBtn));

        return row;
    }
}
