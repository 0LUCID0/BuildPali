package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.pattern.BuildPaliBlockPatternModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.schematic.BuildPaliSchematicBrowserModal;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.container.FlowLayout;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.text.Text;

/**
 * Coordinator for utility dialog modals: DecisionModal, SchematicBrowserModal,
 * KeybindCheatSheetModal, and BlockPatternModal.
 */
public final class DialogModalCoordinator {

    // ── BlockPatternModal ──
    private BuildPaliBlockPatternModal patternModal;
    private FlowLayout patternModalOverlay;

    public void openPatternModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent, Runnable onBeforeOpen) {
        openPatternModal(mainScreen, rootComponent, null, null, onBeforeOpen);
    }

    public void openPatternModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent,
                                 String initialPattern, Consumer<String> onApply, Runnable onBeforeOpen) {
        if (rootComponent == null) return;
        if (patternModal != null && patternModalOverlay != null && patternModalOverlay.parent() != null) {
            return;
        }
        if (onBeforeOpen != null) onBeforeOpen.run();
        closePatternModal();

        patternModal = new BuildPaliBlockPatternModal(mainScreen, this::closePatternModal, initialPattern, onApply);
        patternModalOverlay = patternModal.buildModal();
        rootComponent.child(patternModalOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closePatternModal() {
        patternModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(patternModalOverlay);
        patternModalOverlay = null;
    }

    public boolean isPatternModalOpen() {
        return patternModal != null;
    }

    public FlowLayout getPatternOverlay() {
        return patternModalOverlay;
    }

    // ── DecisionModal ──
    private BuildPaliDecisionModal decisionModal;
    private FlowLayout decisionModalOverlay;

    public void openDecisionModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            String title,
            String headline,
            String detailLine1,
            String detailLine2,
            String confirmLabel,
            String cancelLabel,
            int accentColor,
            Runnable onConfirm,
            Runnable onCancel
    ) {
        if (rootComponent == null) return;
        closeDecisionModal();

        decisionModal = new BuildPaliDecisionModal(
                mainScreen,
                title,
                headline,
                detailLine1,
                detailLine2,
                confirmLabel,
                cancelLabel,
                accentColor,
                onConfirm,
                onCancel,
                this::closeDecisionModal
        );
        decisionModalOverlay = decisionModal.buildModal();
        rootComponent.child(decisionModalOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void cancelDecisionModal() {
        if (decisionModal != null) {
            decisionModal.handleCancel();
        } else {
            closeDecisionModal();
        }
    }

    public void closeDecisionModal() {
        decisionModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(decisionModalOverlay);
        decisionModalOverlay = null;
    }

    public boolean isDecisionModalOpen() {
        return decisionModal != null;
    }

    public FlowLayout getDecisionModalOverlay() {
        return decisionModalOverlay;
    }

    // ── SchematicBrowserModal ──
    private BuildPaliSchematicBrowserModal schematicBrowserModal;
    private FlowLayout schematicBrowserOverlay;

    public void openSchematicBrowserModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent, Runnable onBeforeOpen) {
        if (rootComponent == null) return;
        if (schematicBrowserModal != null && schematicBrowserOverlay != null && schematicBrowserOverlay.parent() != null) {
            return;
        }
        if (onBeforeOpen != null) onBeforeOpen.run();
        closeSchematicBrowserModal();

        schematicBrowserModal = new BuildPaliSchematicBrowserModal(mainScreen, this::closeSchematicBrowserModal);
        schematicBrowserOverlay = schematicBrowserModal.buildModal();
        rootComponent.child(schematicBrowserOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeSchematicBrowserModal() {
        schematicBrowserModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(schematicBrowserOverlay);
        schematicBrowserOverlay = null;
    }

    public boolean isSchematicBrowserModalOpen() {
        return schematicBrowserModal != null;
    }

    public FlowLayout getSchematicBrowserOverlay() {
        return schematicBrowserOverlay;
    }

    // ── KeybindCheatSheetModal ──
    private BuildPaliKeybindCheatSheetModal keybindCheatSheetModal;
    private FlowLayout keybindCheatSheetOverlay;

    public void openKeybindCheatSheetModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent, Runnable onBeforeOpen) {
        if (rootComponent == null) return;
        if (keybindCheatSheetModal != null && keybindCheatSheetOverlay != null && keybindCheatSheetOverlay.parent() != null) {
            return;
        }
        if (onBeforeOpen != null) onBeforeOpen.run();
        closeKeybindCheatSheetModal();

        keybindCheatSheetModal = new BuildPaliKeybindCheatSheetModal(mainScreen, this::closeKeybindCheatSheetModal);
        keybindCheatSheetOverlay = keybindCheatSheetModal.buildModal();
        rootComponent.child(keybindCheatSheetOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeKeybindCheatSheetModal() {
        keybindCheatSheetModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(keybindCheatSheetOverlay);
        keybindCheatSheetOverlay = null;
    }

    public boolean isKeybindCheatSheetModalOpen() {
        return keybindCheatSheetModal != null;
    }

    public FlowLayout getKeybindCheatSheetOverlay() {
        return keybindCheatSheetOverlay;
    }

    // ── SectionModal ──
    private SectionModal sectionModal;
    private FlowLayout sectionOverlay;

    public void openSectionModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent, String title, Runnable onBeforeOpen) {
        if (rootComponent == null) return;
        if (onBeforeOpen != null) onBeforeOpen.run();
        closeSectionModal();
        sectionModal = new SectionModal(mainScreen, title, this::closeSectionModal);
        sectionOverlay = sectionModal.buildModal();
        rootComponent.child(sectionOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeSectionModal() {
        sectionModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(sectionOverlay);
        sectionOverlay = null;
    }

    public boolean isSectionModalOpen() {
        return sectionModal != null;
    }

    public FlowLayout getSectionOverlay() {
        return sectionOverlay;
    }

    // ── PickerModal ──
    private BuildPaliPickerModal pickerModal;
    private FlowLayout pickerOverlay;

    public void openPickerModal(FlowLayout rootComponent, String key, Text title,
                                List<BuildPaliPickerModal.Group> groups, List<BuildPaliPickerModal.Entry> entries,
                                String current, Consumer<String> onPick, Runnable onBeforeOpen) {
        if (rootComponent == null) return;
        if (onBeforeOpen != null) onBeforeOpen.run();
        closePickerModal();
        pickerModal = new BuildPaliPickerModal(key, title, groups, entries, current, onPick, this::closePickerModal);
        pickerOverlay = pickerModal.buildModal();
        rootComponent.child(pickerOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closePickerModal() {
        BuildPaliPickerModal p = pickerModal;
        pickerModal = null;
        if (p != null) {
            p.clearOpenReference();
        }
        BuildPaliModalCoordinator.cleanupModalOverlay(pickerOverlay);
        pickerOverlay = null;
    }

    public boolean isPickerModalOpen() {
        return pickerModal != null;
    }

    public FlowLayout getPickerOverlay() {
        return pickerOverlay;
    }

    // ── Aggregate Helpers ──
    public FlowLayout getActiveOverlay() {
        if (decisionModalOverlay != null) return decisionModalOverlay;
        if (pickerOverlay != null) return pickerOverlay;
        if (sectionOverlay != null) return sectionOverlay;
        if (keybindCheatSheetOverlay != null) return keybindCheatSheetOverlay;
        if (schematicBrowserOverlay != null) return schematicBrowserOverlay;
        if (patternModalOverlay != null) return patternModalOverlay;
        return null;
    }

    public void collectActiveOverlays(List<FlowLayout> out) {
        for (FlowLayout ov : new FlowLayout[]{decisionModalOverlay, pickerOverlay,
                sectionOverlay, keybindCheatSheetOverlay, schematicBrowserOverlay, patternModalOverlay}) {
            if (ov != null && ov.parent() != null) out.add(ov);
        }
    }

    public boolean isAnyOpen() {
        return isDecisionModalOpen()
                || isPickerModalOpen()
                || isSectionModalOpen()
                || isKeybindCheatSheetModalOpen()
                || isSchematicBrowserModalOpen()
                || isPatternModalOpen();
    }

    public boolean closeOverlay(FlowLayout target) {
        if (target == null) return false;
        if (target == sectionOverlay) { closeSectionModal(); return true; }
        if (target == pickerOverlay) { closePickerModal(); return true; }
        if (target == decisionModalOverlay) { closeDecisionModal(); return true; }
        if (target == keybindCheatSheetOverlay) { closeKeybindCheatSheetModal(); return true; }
        if (target == schematicBrowserOverlay) { closeSchematicBrowserModal(); return true; }
        if (target == patternModalOverlay) { closePatternModal(); return true; }
        return false;
    }

    public boolean closeTransient() {
        if (sectionOverlay != null && sectionOverlay.parent() != null) {
            closeSectionModal();
            return true;
        }
        if (pickerOverlay != null && pickerOverlay.parent() != null) {
            closePickerModal();
            return true;
        }
        if (decisionModalOverlay != null && decisionModalOverlay.parent() != null) {
            closeDecisionModal();
            return true;
        }
        if (keybindCheatSheetOverlay != null && keybindCheatSheetOverlay.parent() != null) {
            closeKeybindCheatSheetModal();
            return true;
        }
        if (schematicBrowserOverlay != null && schematicBrowserOverlay.parent() != null) {
            closeSchematicBrowserModal();
            return true;
        }
        if (patternModalOverlay != null && patternModalOverlay.parent() != null) {
            closePatternModal();
            return true;
        }
        return false;
    }
}
