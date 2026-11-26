package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.pattern;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Custom 4-slot user pattern presets storage and auto-save bar.
 */
public final class PatternPresetStorageBar {

    private final BlockPatternModel model;
    private final Runnable onPlayClickSound;
    private final Runnable onEntriesRebuild;

    public PatternPresetStorageBar(
            BlockPatternModel model,
            Runnable onPlayClickSound,
            Runnable onEntriesRebuild
    ) {
        this.model = model;
        this.onPlayClickSound = onPlayClickSound;
        this.onEntriesRebuild = onEntriesRebuild;
    }

    public FlowLayout buildStorageRow() {
        FlowLayout myPresetsRow = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());   // wraps in a half-width column
        myPresetsRow.verticalAlignment(VerticalAlignment.CENTER);
        myPresetsRow.gap(3);
        var hdrLbl = Components.label(Text.translatable("gui.pattern.storage.header"));
        hdrLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        myPresetsRow.child(w(hdrLbl));

        ButtonComponent[] slotBtns = new ButtonComponent[4];
        String[] userPresets = EditorConfigPersistenceManager.getUserPatternPresets();
        for (int slot = 0; slot < 4; slot++) {
            final int slotIdx = slot;
            String saved = userPresets[slotIdx];

            ButtonComponent slotBtn = Components.button(Text.empty(), b -> {
                String[] currentPresets = EditorConfigPersistenceManager.getUserPatternPresets();
                if (currentPresets[slotIdx] != null && !currentPresets[slotIdx].isBlank()) {
                    model.loadFromPatternString(currentPresets[slotIdx]);
                    if (onPlayClickSound != null) onPlayClickSound.run();
                    if (onEntriesRebuild != null) onEntriesRebuild.run();
                    EditorState.get().showToast(GuiText.tr("gui.pattern.storage.loaded", slotIdx + 1).getString(), false);
                } else {
                    String pat = model.toPatternString();
                    EditorConfigPersistenceManager.setUserPatternPreset(slotIdx, pat);
                    if (onPlayClickSound != null) onPlayClickSound.run();
                    syncSlotButton(b, slotIdx, pat);
                    EditorState.get().showToast(GuiText.tr("gui.pattern.storage.saved", slotIdx + 1).getString(), false);
                }
            });
            w(slotBtn).id("pattern.preset." + (slotIdx + 1));
            size(slotBtn, Sizing.fixed(22), Sizing.fixed(18));
            syncSlotButton(slotBtn, slotIdx, saved);
            slotBtns[slotIdx] = slotBtn;
            myPresetsRow.child(w(slotBtn));
        }

        // 현재 조합 즉시 저장 버튼
        var saveBtn = BPViewBuilder.squarePrimaryBtn(
                GuiIconResources.SAVE, 18, "pattern.preset.save",
                Text.translatable("gui.pattern.storage.btn_save"),
                b -> {
                    String[] currentPresets = EditorConfigPersistenceManager.getUserPatternPresets();
                    int target = 0;
                    for (int i = 0; i < 4; i++) {
                        if (currentPresets[i] == null || currentPresets[i].isBlank()) {
                            target = i;
                            break;
                        }
                    }
                    String pat = model.toPatternString();
                    EditorConfigPersistenceManager.setUserPatternPreset(target, pat);
                    syncSlotButton(slotBtns[target], target, pat);
                    if (onPlayClickSound != null) onPlayClickSound.run();
                    EditorState.get().showToast(GuiText.tr("gui.pattern.storage.saved_auto", target + 1).getString(), false);
                    if (onEntriesRebuild != null) onEntriesRebuild.run();
                });
        myPresetsRow.child(w(saveBtn));

        return myPresetsRow;
    }

    private static void syncSlotButton(ButtonComponent btn, int slotIdx, String saved) {
        boolean hasData = saved != null && !saved.isBlank();
        btn.setMessage(EditorStyle.styledButtonText(Text.literal("#" + (slotIdx + 1)), hasData));
        btn.renderer(EditorStyle.chip(hasData));
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
        Text tip = hasData
                ? GuiText.tr("gui.pattern.storage.tip_saved", slotIdx + 1, saved.replace(",", "\n• "))
                : GuiText.tr("gui.pattern.storage.tip_empty", slotIdx + 1);
        tooltip(btn, tip);
    }
}
