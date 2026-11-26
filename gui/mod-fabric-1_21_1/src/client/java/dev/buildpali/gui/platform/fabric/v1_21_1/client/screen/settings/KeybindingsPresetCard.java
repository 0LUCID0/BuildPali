package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/** Builds and refreshes the built-in 4 keymap presets plus the persistent 5th custom user slot. */
final class KeybindingsPresetCard {

    private final Runnable onCancelListening;
    private final Runnable onRefreshView;
    private final Consumer<Float> onPlayClick;
    private final Map<KeymapPresetManager.Preset, ButtonComponent> presetButtons =
            new EnumMap<>(KeymapPresetManager.Preset.class);
    private LabelComponent presetStatusLbl;
    private ButtonComponent userSlotBtn;
    private ButtonComponent clearSlotBtn;

    KeybindingsPresetCard(Runnable onCancelListening, Runnable onRefreshView, Consumer<Float> onPlayClick) {
        this.onCancelListening = onCancelListening;
        this.onRefreshView = onRefreshView;
        this.onPlayClick = onPlayClick;
    }

    FlowLayout build(int detailW) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.gap(4);
        card.surface(EditorStyle.modalSectionSurface()).padding(Insets.of(5, 5, 6, 6));

        FlowLayout headerRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        headerRow.gap(6);
        headerRow.verticalAlignment(VerticalAlignment.CENTER);
        var titleLbl = Components.label(Text.translatable("gui.settings.keys.preset_switcher"));
        titleLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        presetStatusLbl = Components.label(Text.empty());
        presetStatusLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        headerRow.child(w(titleLbl)).child(Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1))).child(w(presetStatusLbl));
        card.child(headerRow);

        KeymapPresetManager.Preset[] order = {
            KeymapPresetManager.Preset.BUILDPALI, KeymapPresetManager.Preset.BLENDER,
            KeymapPresetManager.Preset.WORLDEDIT_AXIOM, KeymapPresetManager.Preset.VS_CODE
        };
        if (detailW >= 340) {
            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
            row.gap(3);
            for (KeymapPresetManager.Preset p : order) row.child(w(presetBtn(p, Sizing.expand(25))));
            card.child(row);
        } else {
            for (int r = 0; r < 2; r++) {
                FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
                row.gap(3);
                row.child(w(presetBtn(order[r * 2], Sizing.expand(50))))
                        .child(w(presetBtn(order[r * 2 + 1], Sizing.expand(50))));
                card.child(row);
            }
        }

        card.child(buildUserSlotRow());
        refresh();
        return card;
    }

    private FlowLayout buildUserSlotRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.gap(3);
        row.verticalAlignment(VerticalAlignment.CENTER);

        userSlotBtn = Components.button(Text.empty(), b -> {
            onCancelListening.run();
            if (!KeymapPresetManager.hasUserSlot()) {
                onPlayClick.accept(1.2f);
                KeymapPresetManager.saveCurrentToUserSlot();
            } else {
                onPlayClick.accept(1.15f);
                KeymapPresetManager.applyUserSlot();
            }
            onRefreshView.run();
        });
        w(userSlotBtn).mouseDown().subscribe((mx, my, btn) -> {
            if (btn != 1 || !KeymapPresetManager.hasUserSlot()) return false;
            onCancelListening.run();
            onPlayClick.accept(0.85f);
            KeymapPresetManager.clearUserSlot();
            onRefreshView.run();
            return true;
        });
        size(userSlotBtn, Sizing.expand(), Sizing.fixed(18));

        var saveSlotBtn = Components.button(Text.empty(), b -> {
            onCancelListening.run();
            onPlayClick.accept(1.2f);
            KeymapPresetManager.saveCurrentToUserSlot();
            onRefreshView.run();
        });
        size(saveSlotBtn, Sizing.fixed(18), Sizing.fixed(18));
        GuiIconResources.styleSquareIconButton(saveSlotBtn, GuiIconResources.SAVE);
        tooltip(saveSlotBtn, Text.translatable("gui.settings.keys.user_slot.save_tooltip"));

        clearSlotBtn = Components.button(Text.empty(), b -> {
            if (!KeymapPresetManager.hasUserSlot()) return;
            onCancelListening.run();
            onPlayClick.accept(0.85f);
            KeymapPresetManager.clearUserSlot();
            onRefreshView.run();
        });
        size(clearSlotBtn, Sizing.fixed(18), Sizing.fixed(18));
        GuiIconResources.styleSquareIconButton(clearSlotBtn, GuiIconResources.CLEAR);
        tooltip(clearSlotBtn, Text.translatable("gui.settings.keys.user_slot.clear_tooltip"));

        return row.child(w(userSlotBtn)).child(w(saveSlotBtn)).child(w(clearSlotBtn));
    }

    private ButtonComponent presetBtn(KeymapPresetManager.Preset preset, Sizing horizontalSizing) {
        var btn = Components.button(preset.getTitleText(), b -> {
            onCancelListening.run();
            onPlayClick.accept(1.15f);
            KeymapPresetManager.applyPreset(preset);
            onRefreshView.run();
        });
        size(btn, horizontalSizing, Sizing.fixed(18));
        tooltip(btn, preset.getDescText());
        presetButtons.put(preset, btn);
        return btn;
    }

    void refresh() {
        KeymapPresetManager.Preset active = KeymapPresetManager.detectActivePreset();
        boolean hasSlot = KeymapPresetManager.hasUserSlot();
        boolean slotActive = active == null && KeymapPresetManager.matchesUserSlot();

        if (presetStatusLbl != null) {
            if (active != null) presetStatusLbl.text(active.getTitleText());
            else if (slotActive) presetStatusLbl.text(Text.translatable("gui.settings.keys.user_slot.saved"));
            else presetStatusLbl.text(Text.translatable("gui.settings.keys.preset_custom"));
        }

        presetButtons.forEach((p, btn) ->
                styleButton(btn, EditorStyle.styledButtonText(p.getTitleText(), p == active), EditorStyle.chip(p == active)));

        if (userSlotBtn != null) {
            if (!hasSlot) {
                Text emptyMsg = Text.literal(Text.translatable("gui.settings.keys.user_slot.empty").getString())
                        .styled(s -> s.withColor(EditorStyle.get(Token.TEXT_MUTED)));
                styleButton(userSlotBtn, emptyMsg, EditorStyle.button());
                tooltip(userSlotBtn, Text.translatable("gui.settings.keys.user_slot.empty_tooltip"));
            } else {
                Text savedText = Text.translatable("gui.settings.keys.user_slot.saved");
                styleButton(userSlotBtn, EditorStyle.styledButtonText(savedText, slotActive), EditorStyle.chip(slotActive));
                tooltip(userSlotBtn, Text.translatable("gui.settings.keys.user_slot.saved_tooltip"));
            }
        }
        if (clearSlotBtn != null) {
            clearSlotBtn.active(hasSlot);
        }
    }

    private static void styleButton(ButtonComponent btn, Text message, ButtonComponent.Renderer renderer) {
        btn.setMessage(message);
        btn.renderer(renderer);
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
    }
}
