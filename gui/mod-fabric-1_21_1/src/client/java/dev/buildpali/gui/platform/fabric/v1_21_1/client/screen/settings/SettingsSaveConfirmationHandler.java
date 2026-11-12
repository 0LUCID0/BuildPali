package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSubModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Handles confirmation dialogs for unsaved keybinding changes and conflict resolution during settings save/close.
 */
public final class SettingsSaveConfirmationHandler {

    private SettingsSaveConfirmationHandler() {}

    public static void requestCloseModal(
            Map<String, BuildPaliKeybindingManager.KeySnapshot> originalKeySnapshot,
            BuildPaliSubModal subModalHelper,
            Consumer<SubModalRequest> subModalOpener,
            Runnable onSaveAndComplete,
            Runnable onCloseModal
    ) {
        boolean isDirty = BuildPaliKeybindingManager.get().isDirty(originalKeySnapshot);
        if (!isDirty) {
            EditorConfigPersistenceManager.autoSaveSettings();
            onCloseModal.run();
            return;
        }

        FlowLayout content = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        content.gap(8);
        content.child(Components.label(Text.translatable("gui.settings.unsaved_keys_warn")).color(Color.ofArgb(0xFFFFAA00)));
        content.child(Components.label(Text.translatable("gui.settings.unsaved_keys_ask")).color(Color.ofArgb(0xFFCCCCCC)));

        FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        btnRow.horizontalAlignment(HorizontalAlignment.RIGHT);
        btnRow.gap(6);

        var cancelBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.BACK, 20, "settings.confirm.continue",
                Text.translatable("gui.settings.btn_continue_edit"),
                b -> subModalHelper.closeSubModal());
        btnRow.child(w(cancelBtn));

        var discardBtn = BPViewBuilder.squareSemanticBtn(
                GuiIconResources.CLOSE, 20, "settings.confirm.discard",
                Text.translatable("gui.settings.btn_discard"),
                0xFF991B1B, 0xFFDC2626, 0xFF7F1D1D,
                b -> {
                    BuildPaliKeybindingManager.get().restoreSnapshot(originalKeySnapshot);
                    EditorConfigPersistenceManager.autoSaveSettings();
                    subModalHelper.closeSubModal();
                    onCloseModal.run();
                });
        btnRow.child(w(discardBtn));

        var saveBtn = BPViewBuilder.squareSemanticBtn(
                GuiIconResources.CHECK, 20, "settings.confirm.save",
                Text.translatable("gui.settings.btn_save_close"),
                0xFF1D4ED8, 0xFF3B82F6, 0xFF60A5FA,
                b -> {
                    subModalHelper.closeSubModal();
                    onSaveAndComplete.run();
                });
        btnRow.child(w(saveBtn));

        content.child(btnRow);
        subModalOpener.accept(new SubModalRequest(Text.translatable("gui.settings.title_unsaved").getString(), content));
    }

    public static void saveAndComplete(
            BuildPaliSubModal subModalHelper,
            Consumer<SubModalRequest> subModalOpener,
            Consumer<Integer> onSwitchCategory,
            Runnable onExecuteFinalSave
    ) {
        BuildPaliKeybindingManager keyManager = BuildPaliKeybindingManager.get();
        if (keyManager.hasAnyConflict()) {
            List<String> conflicts = keyManager.getConflictDescriptions();
            FlowLayout content = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            content.gap(6);
            content.child(Components.label(Text.translatable("gui.settings.conflict_warn")).color(Color.ofArgb(0xFFFF5555)));
            for (int i = 0; i < Math.min(conflicts.size(), 4); i++) {
                content.child(Components.label(Text.literal(" • " + conflicts.get(i))).color(Color.ofArgb(0xFFFFAA00)));
            }
            if (conflicts.size() > 4) {
                content.child(Components.label(Text.translatable("gui.settings.conflict_more", (conflicts.size() - 4))).color(Color.ofArgb(0xFF888888)));
            }
            content.child(Components.label(Text.translatable("gui.settings.conflict_desc")).color(Color.ofArgb(0xFFCCCCCC)));

            FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            btnRow.horizontalAlignment(HorizontalAlignment.RIGHT);
            btnRow.gap(6);

            var fixBtn = BPViewBuilder.squareIconBtn(
                    GuiIconResources.KEYBOARD, 20, "settings.conflict.fix",
                    Text.translatable("gui.settings.btn_fix_conflict"),
                    b -> {
                        subModalHelper.closeSubModal();
                        KeybindingsSettingsPanel.setShowOnlyConflicts(true);
                        onSwitchCategory.accept(0);
                    });
            btnRow.child(w(fixBtn));

            var forceSaveBtn = BPViewBuilder.squareSemanticBtn(
                    GuiIconResources.SAVE, 20, "settings.conflict.force_save",
                    Text.translatable("gui.settings.btn_force_save"),
                    0xFF991B1B, 0xFFDC2626, 0xFF7F1D1D,
                    b -> {
                        subModalHelper.closeSubModal();
                        onExecuteFinalSave.run();
                    });
            btnRow.child(w(forceSaveBtn));

            content.child(btnRow);
            subModalOpener.accept(new SubModalRequest(Text.translatable("gui.settings.title_conflict").getString(), content));
            return;
        }

        onExecuteFinalSave.run();
    }

    public static void executeFinalSave(Runnable onCloseModal, Consumer<Map<String, BuildPaliKeybindingManager.KeySnapshot>> onSnapshotUpdated) {
        EditorConfigPersistenceManager.saveSettings();
        onSnapshotUpdated.accept(BuildPaliKeybindingManager.get().takeSnapshot());
        MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        EditorState.get().showToast(Text.translatable("gui.settings.toast_saved").getString(), false);
        onCloseModal.run();
    }

    public record SubModalRequest(String title, FlowLayout content) {}
}
