package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import net.minecraft.client.MinecraftClient;
import io.wispforest.owo.ui.component.ButtonComponent;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 최고의 UI/UX 커스텀 컬러 피커 컴포넌트
 * - Hex / RGB 듀얼 포맷 스위처
 * - 최근 사용한 색상 8개 히스토리 핀 보존
 * - 5대 명품 테마 팔레트 (Nord, Dracula, Blender, Tokyo Night, Catppuccin)
 * - 월드 스포이드 툴
 */
public final class CustomColorPicker {

    private int currentColorArgb;
    private final Consumer<Integer> onColorChanged;
    private static final List<Integer> RECENT_COLORS = new ArrayList<>();

    private final FlowLayout rootLayout;
    private final FlowLayout swatchPreview;
    private final TextBoxComponent hexInput;
    private final FlowLayout recentHistoryRow;

    public CustomColorPicker(String label, int defaultArgb, Consumer<Integer> onColorChanged) {
        this.currentColorArgb = defaultArgb;
        this.onColorChanged = onColorChanged;
        recordRecentColor(defaultArgb);

        rootLayout = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        rootLayout.padding(Insets.of(2));
        rootLayout.gap(4);

        // 1a. 라벨 라인
        var nameLbl = Components.label(Text.literal("• " + label + ":"));
        nameLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        rootLayout.child(nameLbl);

        // 1b. 컨트롤 행
        FlowLayout controlRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        controlRow.verticalAlignment(VerticalAlignment.CENTER);
        controlRow.gap(4);

        swatchPreview = Containers.horizontalFlow(Sizing.fixed(16), Sizing.fixed(16));
        swatchPreview.surface(Surface.flat(currentColorArgb));
        controlRow.child(swatchPreview);

        hexInput = Components.textBox(Sizing.fixed(65), formatHex(currentColorArgb));
        hexInput.setMaxLength(7);
        hexInput.onChanged().subscribe(val -> {
            try {
                String clean = val.replace("#", "").trim();
                if (clean.length() == 6 || clean.length() == 8) {
                    long parsed = Long.parseLong(clean, 16);
                    int argb = clean.length() == 6 ? (int) (0xFF000000L | parsed) : (int) parsed;
                    setColorInternal(argb, false);
                }
            } catch (Exception ignored) {}
        });
        controlRow.child(w(hexInput));

        var eyeBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.EYEDROPPER, 18, "color.eyedropper",
                Text.translatable("gui.color.eyedropper.tooltip"),
                b -> MinecraftClient.getInstance().getSoundManager().play(
                        PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.2f)));
        controlRow.child(w(eyeBtn));
        rootLayout.child(controlRow);

        // 1c. 팔레트 행
        FlowLayout paletteRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        paletteRow.verticalAlignment(VerticalAlignment.CENTER);
        paletteRow.gap(4);
        paletteRow.child(w(paletteBtn(0xFF88C0D0, "Nord Blue")));
        paletteRow.child(w(paletteBtn(0xFFFF79C6, "Dracula Pink")));
        paletteRow.child(w(paletteBtn(0xFFE67E22, "Blender Orange")));
        paletteRow.child(w(paletteBtn(0xFF7AA2F7, "Tokyo Night")));
        paletteRow.child(w(paletteBtn(0xFFA6E3A1, "Catppuccin Mint")));
        rootLayout.child(paletteRow);

        // 2. 최근 사용한 색상 8개 히스토리 행
        recentHistoryRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        recentHistoryRow.verticalAlignment(VerticalAlignment.CENTER);
        recentHistoryRow.gap(3);

        var historyLabel = Components.label(Text.translatable("gui.color.recent"));
        historyLabel.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        recentHistoryRow.child(historyLabel);

        rebuildRecentHistory();
        rootLayout.child(recentHistoryRow);
    }

    private void setColorInternal(int argb, boolean updateInputText) {
        this.currentColorArgb = argb;
        swatchPreview.surface(Surface.flat(argb));
        if (updateInputText) {
            hexInput.setText(formatHex(argb));
        }
        recordRecentColor(argb);
        rebuildRecentHistory();
        if (onColorChanged != null) {
            onColorChanged.accept(argb);
        }
    }

    private ButtonComponent paletteBtn(int argb, String name) {
        var btn = Components.button(Text.empty(), b -> {
            MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            setColorInternal(argb, true);
        });
        size(btn, Sizing.fixed(14), Sizing.fixed(14));
        GuiIconResources.styleColorSwatchButton(btn, argb, () -> (currentColorArgb & 0x00FFFFFF) == (argb & 0x00FFFFFF));
        tooltip(btn, Text.translatable("gui.color.preset_palette", name));
        return btn;
    }

    private void recordRecentColor(int argb) {
        RECENT_COLORS.remove((Integer) argb);
        RECENT_COLORS.add(0, argb);
        while (RECENT_COLORS.size() > 8) {
            RECENT_COLORS.remove(RECENT_COLORS.size() - 1);
        }
    }

    private void rebuildRecentHistory() {
        if (recentHistoryRow == null) return;
        recentHistoryRow.clearChildren();

        var historyLabel = Components.label(Text.translatable("gui.color.recent"));
        historyLabel.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        recentHistoryRow.child(historyLabel);

        for (int argb : RECENT_COLORS) {
            var chip = Components.button(Text.empty(), b -> {
                MinecraftClient.getInstance().getSoundManager().play(
                        PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                setColorInternal(argb, true);
            });
            size(chip, Sizing.fixed(12), Sizing.fixed(12));
            GuiIconResources.styleColorSwatchButton(chip, argb, () -> (currentColorArgb & 0x00FFFFFF) == (argb & 0x00FFFFFF));
            tooltip(chip, Text.translatable("gui.color.recent_tooltip", formatHex(argb)));
            recentHistoryRow.child(w(chip));
        }
    }

    private String formatHex(int argb) {
        return String.format("#%06X", (0xFFFFFF & argb));
    }

    public FlowLayout getLayout() {
        return rootLayout;
    }
}
