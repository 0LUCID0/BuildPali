package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

public final class BuildPaliCommandPaletteModal {

    private static final int TOOLBAR_HEIGHT = 28;
    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;
    private FlowLayout overlay;
    private boolean ignoreFirstBackdropClick;
    private String query;

    public BuildPaliCommandPaletteModal(BuildPaliOwoMainScreen mainScreen, String initialQuery, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        this.query = initialQuery == null ? "" : initialQuery;
    }

    public FlowLayout buildModal() {
        overlay = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        overlay.surface(Surface.BLANK);
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.TOP);
        overlay.padding(Insets.of(TOOLBAR_HEIGHT + 6, 0, 0, 0));
        ignoreFirstBackdropClick = true;

        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            closeModal();
            return true;
        });

        FlowLayout card = Containers.verticalFlow(Sizing.fixed(360), Sizing.content());
        card.surface(Surface.flat(0xFF1E1E20));
        card.padding(Insets.of(8));
        card.gap(6);
        card.mouseDown().subscribe((x, y, btn) -> true);

        FlowLayout inputRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        inputRow.verticalAlignment(VerticalAlignment.CENTER);
        inputRow.gap(6);

        var icon = Components.label(Text.literal("🔍"));
        icon.color(Color.ofArgb(0xFF9A9A9A));
        inputRow.child(icon);

        TextBoxComponent queryBox = Components.textBox(Sizing.fixed(250), this.query);
        queryBox.onChanged().subscribe(value -> this.query = value == null ? "" : value.trim());
        inputRow.child((Component) (Object) queryBox);

        var runBtn = Components.button(Text.literal("실행"), b -> runQuery());
        size(runBtn, Sizing.fixed(42), Sizing.fixed(18));
        runBtn.renderer(ButtonComponent.Renderer.flat(0xFF2E7D32, 0xFF388E3C, 0xFF1A1A1A));
        inputRow.child(w(runBtn));

        var closeBtn = Components.button(Text.literal("✖"), b -> closeModal());
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        closeBtn.renderer(ButtonComponent.Renderer.flat(0xFF2A2A2D, 0xFF3A3A3C, 0xFF141416));
        inputRow.child(w(closeBtn));

        card.child(inputRow);
        card.child(Components.label(Text.literal("명령어를 입력하고 실행하세요. 예: bp edit set stone")).color(Color.ofArgb(0xFF9A9A9A)));

        FlowLayout quickRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        quickRow.gap(4);
        quickRow.child(w(quickAction("bp ai ", "AI")));
        quickRow.child(w(quickAction("bp terrain ", "Terrain")));
        quickRow.child(w(quickAction("bp schem ", "Schem")));
        overlay.child(card);
        card.child(quickRow);

        return overlay;
    }

    private ButtonComponent quickAction(String prefill, String label) {
        var btn = Components.button(Text.literal(label), b -> {
            this.query = prefill;
            mainScreen.openChatWithPrefill(prefill);
            closeModal();
        });
        size(btn, Sizing.fixed(62), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF141416));
        return btn;
    }

    private void runQuery() {
        if (mainScreen == null) {
            return;
        }
        String input = this.query == null ? "" : this.query.trim();
        if (input.isEmpty()) {
            mainScreen.openChatWithPrefill("bp ");
        } else if (input.startsWith("bp ") || input.startsWith("/bp ")) {
            String command = input.startsWith("/bp ") ? input.substring(1) : input;
            mainScreen.sendPaletteCommand(command);
        } else {
            mainScreen.openChatWithPrefill(input);
        }
        closeModal();
    }

    public void closeModal() {
        if (overlay != null && overlay.parent() != null) {
            overlay.parent().removeChild(overlay);
        }
        if (onClose != null) {
            onClose.run();
        }
    }
}
