package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color.BuildPaliColorPickerModal;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.container.FlowLayout;

import java.util.function.Consumer;

/**
 * Manages lifecycle and overlays for utility and tool studio modals:
 * Radial Menu, Clipboard History, Job Monitor, Color Picker, NBT Editor, Block Replace, and Export.
 */
public class ToolModalCoordinator {

    // ── RadialMenuModal ──
    private BuildPaliRadialMenuModal radialMenuModal;
    private FlowLayout radialMenuOverlay;

    public void openRadialMenuModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeRadialMenuModal();

        radialMenuModal = new BuildPaliRadialMenuModal(mainScreen, this::closeRadialMenuModal);
        radialMenuOverlay = radialMenuModal.buildModal();
        rootComponent.child(radialMenuOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeRadialMenuModal() {
        radialMenuModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(radialMenuOverlay);
        radialMenuOverlay = null;
    }

    public boolean isRadialMenuModalOpen() {
        return radialMenuModal != null;
    }

    public FlowLayout getRadialMenuOverlay() {
        return radialMenuOverlay;
    }

    // ── ClipboardHistoryModal ──
    private BuildPaliClipboardHistoryModal clipboardHistoryModal;
    private FlowLayout clipboardHistoryOverlay;

    public void openClipboardHistoryModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeClipboardHistoryModal();

        clipboardHistoryModal = new BuildPaliClipboardHistoryModal(mainScreen, this::closeClipboardHistoryModal);
        clipboardHistoryOverlay = clipboardHistoryModal.buildModal();
        rootComponent.child(clipboardHistoryOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeClipboardHistoryModal() {
        clipboardHistoryModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(clipboardHistoryOverlay);
        clipboardHistoryOverlay = null;
    }

    public boolean isClipboardHistoryModalOpen() {
        return clipboardHistoryModal != null;
    }

    public FlowLayout getClipboardHistoryOverlay() {
        return clipboardHistoryOverlay;
    }

    // ── JobMonitorModal ──
    private BuildPaliJobMonitorModal jobMonitorModal;
    private FlowLayout jobMonitorOverlay;

    public void openJobMonitorModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeJobMonitorModal();

        jobMonitorModal = new BuildPaliJobMonitorModal(mainScreen, this::closeJobMonitorModal);
        jobMonitorOverlay = jobMonitorModal.buildModal();
        rootComponent.child(jobMonitorOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeJobMonitorModal() {
        jobMonitorModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(jobMonitorOverlay);
        jobMonitorOverlay = null;
    }

    public boolean isJobMonitorModalOpen() {
        return jobMonitorModal != null;
    }

    public FlowLayout getJobMonitorOverlay() {
        return jobMonitorOverlay;
    }

    // ── ColorPickerModal ──
    private BuildPaliColorPickerModal colorPickerModal;
    private FlowLayout colorPickerOverlay;

    public void openColorPickerModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            int initialColor,
            Consumer<Integer> onColorSelected
    ) {
        if (rootComponent == null) return;
        closeColorPickerModal();

        colorPickerModal = new BuildPaliColorPickerModal(
                mainScreen,
                initialColor,
                onColorSelected,
                this::closeColorPickerModal
        );
        colorPickerOverlay = colorPickerModal.buildModal();
        rootComponent.child(colorPickerOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeColorPickerModal() {
        colorPickerModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(colorPickerOverlay);
        colorPickerOverlay = null;
    }

    public boolean isColorPickerModalOpen() {
        return colorPickerModal != null;
    }

    public FlowLayout getColorPickerOverlay() {
        return colorPickerOverlay;
    }

    // ── NbtEditorModal ──
    private BuildPaliNbtEditorModal nbtEditorModal;
    private FlowLayout nbtEditorOverlay;

    public void openNbtEditorModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            String initialNbt,
            Consumer<String> onApply
    ) {
        if (rootComponent == null) return;
        closeNbtEditorModal();

        nbtEditorModal = new BuildPaliNbtEditorModal(mainScreen, initialNbt, onApply, this::closeNbtEditorModal);
        nbtEditorOverlay = nbtEditorModal.buildModal();
        rootComponent.child(nbtEditorOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeNbtEditorModal() {
        nbtEditorModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(nbtEditorOverlay);
        nbtEditorOverlay = null;
    }

    public boolean isNbtEditorModalOpen() {
        return nbtEditorModal != null;
    }

    public FlowLayout getNbtEditorOverlay() {
        return nbtEditorOverlay;
    }

    // ── BlockReplaceModal ──
    private BuildPaliBlockReplaceModal blockReplaceModal;
    private FlowLayout blockReplaceOverlay;

    public void openBlockReplaceModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeBlockReplaceModal();

        blockReplaceModal = new BuildPaliBlockReplaceModal(mainScreen, this::closeBlockReplaceModal);
        blockReplaceOverlay = blockReplaceModal.buildModal();
        rootComponent.child(blockReplaceOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeBlockReplaceModal() {
        blockReplaceModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(blockReplaceOverlay);
        blockReplaceOverlay = null;
    }

    public boolean isBlockReplaceModalOpen() {
        return blockReplaceModal != null;
    }

    public FlowLayout getBlockReplaceOverlay() {
        return blockReplaceOverlay;
    }

    // ── ExportModal ──
    private BuildPaliExportModal exportModal;
    private FlowLayout exportOverlay;

    public void openExportModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeExportModal();

        exportModal = new BuildPaliExportModal(mainScreen, this::closeExportModal);
        exportOverlay = exportModal.buildModal();
        rootComponent.child(exportOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeExportModal() {
        exportModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(exportOverlay);
        exportOverlay = null;
    }

    public boolean isExportModalOpen() {
        return exportModal != null;
    }

    public FlowLayout getExportOverlay() {
        return exportOverlay;
    }

    // ── Aggregate Helpers ──

    public FlowLayout getActiveOverlay() {
        if (radialMenuOverlay != null) return radialMenuOverlay;
        if (clipboardHistoryOverlay != null) return clipboardHistoryOverlay;
        if (jobMonitorOverlay != null) return jobMonitorOverlay;
        if (colorPickerOverlay != null) return colorPickerOverlay;
        if (nbtEditorOverlay != null) return nbtEditorOverlay;
        if (blockReplaceOverlay != null) return blockReplaceOverlay;
        if (exportOverlay != null) return exportOverlay;
        return null;
    }

    public void collectActiveOverlays(java.util.List<FlowLayout> out) {
        for (FlowLayout ov : new FlowLayout[]{radialMenuOverlay, clipboardHistoryOverlay, jobMonitorOverlay,
                colorPickerOverlay, nbtEditorOverlay, blockReplaceOverlay, exportOverlay}) {
            if (ov != null && ov.parent() != null) out.add(ov);
        }
    }

    public boolean isAnyOpen() {
        return isRadialMenuModalOpen()
                || isClipboardHistoryModalOpen()
                || isJobMonitorModalOpen()
                || isColorPickerModalOpen()
                || isNbtEditorModalOpen()
                || isBlockReplaceModalOpen()
                || isExportModalOpen();
    }

    public boolean closeTransient() {
        if (radialMenuOverlay != null && radialMenuOverlay.parent() != null) {
            closeRadialMenuModal();
            return true;
        }
        if (clipboardHistoryOverlay != null && clipboardHistoryOverlay.parent() != null) {
            closeClipboardHistoryModal();
            return true;
        }
        if (jobMonitorOverlay != null && jobMonitorOverlay.parent() != null) {
            closeJobMonitorModal();
            return true;
        }
        if (colorPickerOverlay != null && colorPickerOverlay.parent() != null) {
            closeColorPickerModal();
            return true;
        }
        if (nbtEditorOverlay != null && nbtEditorOverlay.parent() != null) {
            closeNbtEditorModal();
            return true;
        }
        if (blockReplaceOverlay != null && blockReplaceOverlay.parent() != null) {
            closeBlockReplaceModal();
            return true;
        }
        if (exportOverlay != null && exportOverlay.parent() != null) {
            closeExportModal();
            return true;
        }
        return false;
    }
}
