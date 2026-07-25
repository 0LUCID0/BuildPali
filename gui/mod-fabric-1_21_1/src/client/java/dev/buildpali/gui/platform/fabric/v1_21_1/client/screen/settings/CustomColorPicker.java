package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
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

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 🎨 Hex 코드 입력 및 팔레트 프리셋 지원 커스텀 색상 피커 컴포넌트
 */
public final class CustomColorPicker {

    private int currentColorArgb;
    private final Consumer<Integer> onColorChanged;

    private final FlowLayout layout;
    private final FlowLayout swatchPreview;
    private final TextBoxComponent hexInput;

    public CustomColorPicker(String label, int defaultArgb, Consumer<Integer> onColorChanged) {
        this.currentColorArgb = defaultArgb;
        this.onColorChanged = onColorChanged;

        layout = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        layout.verticalAlignment(VerticalAlignment.CENTER);
        layout.gap(6);

        var nameLbl = Components.label(Text.literal("• " + label + ": "));
        nameLbl.color(Color.ofArgb(0xFFCCCCCC));
        layout.child(nameLbl);

        // 1. 현재 색상 미리보기 스와치 (18x18px)
        swatchPreview = Containers.horizontalFlow(Sizing.fixed(18), Sizing.fixed(18));
        swatchPreview.surface(Surface.flat(currentColorArgb));
        layout.child(swatchPreview);

        // 2. Hex 코드 직접 입력창 (#FFFFFF)
        hexInput = Components.textBox(Sizing.fixed(70), formatHex(currentColorArgb));
        hexInput.setMaxLength(7);
        hexInput.onChanged().subscribe(val -> {
            try {
                String clean = val.replace("#", "").trim();
                if (clean.length() == 6 || clean.length() == 8) {
                    long parsed = Long.parseLong(clean, 16);
                    int argb = clean.length() == 6 ? (int) (0xFF000000L | parsed) : (int) parsed;
                    this.currentColorArgb = argb;
                    swatchPreview.surface(Surface.flat(argb));
                    if (onColorChanged != null) onColorChanged.accept(argb);
                }
            } catch (Exception ignored) {}
        });
        layout.child((io.wispforest.owo.ui.core.Component) hexInput);

        // 3. 신속 팔레트 프리셋 스와치 (블루, 그린, 퍼플, 골드, 핑크)
        layout.child(w(paletteBtn(0xFF4A9EFF))); // Blue
        layout.child(w(paletteBtn(0xFF55FF55))); // Green
        layout.child(w(paletteBtn(0xFFAA00FF))); // Purple
        layout.child(w(paletteBtn(0xFFFFAA00))); // Gold
        layout.child(w(paletteBtn(0xFFFF4081))); // Pink
    }

    private io.wispforest.owo.ui.component.ButtonComponent paletteBtn(int argb) {
        var btn = Components.button(Text.literal("■"), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            this.currentColorArgb = argb;
            swatchPreview.surface(Surface.flat(argb));
            hexInput.setText(formatHex(argb));
            if (onColorChanged != null) onColorChanged.accept(argb);
        });
        size(btn, Sizing.fixed(16), Sizing.fixed(16));
        btn.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(argb, 0xFFFFFFFF, 0xFF141416));
        return btn;
    }

    private String formatHex(int argb) {
        return String.format("#%06X", (0xFFFFFF & argb));
    }

    public FlowLayout getLayout() {
        return layout;
    }
}
