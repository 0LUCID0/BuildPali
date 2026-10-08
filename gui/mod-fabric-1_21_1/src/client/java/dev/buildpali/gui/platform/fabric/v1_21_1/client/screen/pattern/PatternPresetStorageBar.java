package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.pattern;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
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
        myPresetsRow.child(w(Components.label(Text.translatable("gui.pattern.storage.header"))));

        String[] userPresets = EditorConfigPersistenceManager.getUserPatternPresets();
        for (int slot = 0; slot < 4; slot++) {
            final int slotIdx = slot;
            String saved = userPresets[slotIdx];
            boolean hasData = saved != null && !saved.isBlank();
            String label = hasData ? ("★#" + (slotIdx + 1)) : ("＋#" + (slotIdx + 1));

            var slotBtn = Components.button(Text.literal(label), b -> {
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
                    b.setMessage(Text.literal("★#" + (slotIdx + 1)));
                    tooltip(b, GuiText.tr("gui.pattern.storage.tip_saved", slotIdx + 1, pat.replace(",", "\n• ")));
                    EditorState.get().showToast(GuiText.tr("gui.pattern.storage.saved", slotIdx + 1).getString(), false);
                }
            });
            size(slotBtn, Sizing.content(), Sizing.fixed(18));
            slotBtn.renderer(ButtonComponent.Renderer.flat(
                    hasData ? 0xFF2A3A4A : 0xFF222228,
                    hasData ? 0xFF3D566E : 0xFF33333E,
                    0xFF141418
            ));

            Text tip = hasData
                    ? GuiText.tr("gui.pattern.storage.tip_saved", slotIdx + 1, saved.replace(",", "\n• "))
                    : GuiText.tr("gui.pattern.storage.tip_empty", slotIdx + 1);
            tooltip(slotBtn, tip);
            myPresetsRow.child(w(slotBtn));
        }

        // 현재 조합 즉시 저장 버튼
        var saveBtn = Components.button(Text.empty(), b -> {   // the save icon is drawn by the renderer
            String[] currentPresets = EditorConfigPersistenceManager.getUserPatternPresets();
            int target = 0;
            for (int i = 0; i < 4; i++) {
                if (currentPresets[i] == null || currentPresets[i].isBlank()) {
                    target = i;
                    break;
                }
            }
            EditorConfigPersistenceManager.setUserPatternPreset(target, model.toPatternString());
            if (onPlayClickSound != null) onPlayClickSound.run();
            EditorState.get().showToast(GuiText.tr("gui.pattern.storage.saved_auto", target + 1).getString(), false);
            if (onEntriesRebuild != null) onEntriesRebuild.run();
        });
        size(saveBtn, Sizing.fixed(18), Sizing.fixed(18));
        saveBtn.renderer(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.flatWithIcon(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.icon16("save"), 0xFF283828, 0xFF3D563D, 0xFF141C14));
        tooltip(saveBtn, Text.translatable("gui.pattern.storage.btn_save"));
        myPresetsRow.child(w(saveBtn));

        return myPresetsRow;
    }
}
