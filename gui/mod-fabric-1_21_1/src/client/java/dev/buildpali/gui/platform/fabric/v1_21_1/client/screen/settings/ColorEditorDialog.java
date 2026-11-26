package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ModalChrome;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.function.IntConsumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * The colour editor a colour row's swatch opens over the settings: a saturation/value square and hue strip, the old
 * and new colour side by side, a hex field and the screen eyedropper. Apply hands the colour back; Cancel keeps the old.
 */
public final class ColorEditorDialog {

    private ColorEditorDialog() {}

    /** Opens the editor for {@code argb}; {@code onApply} gets the chosen colour. False when no settings modal is open. */
    public static boolean open(String title, int argb, IntConsumer onApply) {
        BuildPaliSettingsModal settings = settingsModal();
        if (settings == null) return false;

        int[] chosen = {argb};
        FlowLayout content = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        content.gap(6);

        FlowLayout newSwatch = swatch(argb);
        TextBoxComponent hex = Components.textBox(Sizing.fixed(65), formatHex(argb));
        hex.setMaxLength(7);
        boolean[] syncing = {false};

        HsvPickerComponent picker = new HsvPickerComponent(200, 120, argb, c -> {
            chosen[0] = c;
            newSwatch.surface(swatchSurface(c));
            syncing[0] = true;
            hex.setText(formatHex(c));
            syncing[0] = false;
        });
        content.child(picker);

        hex.onChanged().subscribe(v -> {
            if (syncing[0]) return;
            Integer c = parseHex(v);
            if (c == null) return;
            chosen[0] = c;
            newSwatch.surface(swatchSurface(c));
            picker.setColor(c);
        });

        // old | new, hex, eyedropper
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.gap(4);
        var oldLbl = Components.label(Text.translatable("gui.color.editor.before"));
        oldLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        row.child(oldLbl).child(swatch(argb));
        var newLbl = Components.label(Text.translatable("gui.color.editor.after"));
        newLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        row.child(newLbl).child(newSwatch);
        row.child(w(hex));
        Object pickOwner = new Object();
        row.child(w(BPViewBuilder.squareToggleBtn(
                GuiIconResources.EYEDROPPER, 18, "color.editor.eyedropper",
                Text.translatable("gui.color.eyedropper.tooltip"),
                () -> ScreenColorPick.armedBy(pickOwner),
                b -> {
                    ScreenColorPick.toggle(pickOwner, c -> {
                        chosen[0] = c;
                        newSwatch.surface(swatchSurface(c));
                        picker.setColor(c);
                        hex.setText(formatHex(c));
                    });
                    if (ScreenColorPick.armedBy(pickOwner)) {
                        EditorState.get().showToast(Text.translatable("gui.color.eyedropper.armed").getString(), false);
                    }
                })));
        content.child(row);

        FlowLayout footer = ModalChrome.footer();
        footer.child(w(ModalChrome.neutralButton(Text.translatable("gui.button.cancel"), "color.editor.cancel", b -> {
            ScreenColorPick.cancel();
            settings.closeSubModal();
        })));
        footer.child(w(ModalChrome.primaryButton(Text.translatable("gui.color.editor.apply"), "color.editor.apply", b -> {
            ScreenColorPick.cancel();
            settings.closeSubModal();
            onApply.accept(chosen[0]);
        })));
        content.child(footer);

        settings.openSubModal(title, content);
        return true;
    }

    private static BuildPaliSettingsModal settingsModal() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || !(mc.currentScreen instanceof BuildPaliOwoMainScreen screen)) return null;
        var modals = screen.getModalCoordinator();
        return modals == null ? null : modals.getSettingsModal();
    }

    private static FlowLayout swatch(int argb) {
        FlowLayout s = Containers.horizontalFlow(Sizing.fixed(16), Sizing.fixed(16));
        s.surface(swatchSurface(argb));
        return s;
    }

    static Surface swatchSurface(int argb) {
        return Surface.flat(argb).and(Surface.outline(EditorStyle.get(Token.BORDER)));
    }

    static String formatHex(int argb) {
        return String.format("#%06X", (0xFFFFFF & argb));
    }

    /** {@code #RRGGBB} / {@code RRGGBB} (or with alpha) to opaque-or-given ARGB, else null. */
    static Integer parseHex(String val) {
        try {
            String clean = val.replace("#", "").trim();
            if (clean.length() != 6 && clean.length() != 8) return null;
            long parsed = Long.parseLong(clean, 16);
            return clean.length() == 6 ? (int) (0xFF000000L | parsed) : (int) parsed;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
