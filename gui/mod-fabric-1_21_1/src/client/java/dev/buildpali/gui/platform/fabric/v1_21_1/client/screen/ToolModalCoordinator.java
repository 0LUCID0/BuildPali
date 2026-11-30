package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.container.FlowLayout;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Manages lifecycle and overlays for utility and tool studio modals:
 * Clipboard History, Job Monitor, NBT Editor, Block Replace, and Export.
 */
public class ToolModalCoordinator {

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

    // ── NbtEditorModal ──
    private BuildPaliNbtEditorModal nbtEditorModal;
    private FlowLayout nbtEditorOverlay;

    public void openNbtEditorModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            String initialNbt,
            Consumer<String> onApply
    ) {
        openNbtEditorModal(mainScreen, rootComponent, initialNbt, null, s -> {
            if (onApply != null) onApply.accept(s);
            return true;
        });
    }

    public void openNbtEditorModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            String initialNbt,
            String targetLabel,
            Predicate<String> onApply
    ) {
        if (rootComponent == null) return;
        closeNbtEditorModal();

        nbtEditorModal = new BuildPaliNbtEditorModal(mainScreen, initialNbt, targetLabel, onApply, this::closeNbtEditorModal);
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

    // ── MaskBuilderModal ──
    private BuildPaliMaskBuilderModal maskBuilderModal;
    private FlowLayout maskBuilderOverlay;

    /** The mask builder, opened with {@code initial} (a field's mask text); Apply hands the text made to {@code onApply}. */
    public void openMaskBuilderModal(FlowLayout rootComponent, String initial, java.util.function.Consumer<String> onApply) {
        if (rootComponent == null) return;
        closeMaskBuilderModal();
        maskBuilderModal = new BuildPaliMaskBuilderModal(initial, onApply, this::closeMaskBuilderModal);
        maskBuilderOverlay = maskBuilderModal.buildModal();
        rootComponent.child(maskBuilderOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeMaskBuilderModal() {
        maskBuilderModal = null;
        BuildPaliModalCoordinator.cleanupModalOverlay(maskBuilderOverlay);
        maskBuilderOverlay = null;
    }

    public boolean isMaskBuilderModalOpen() {
        return maskBuilderModal != null;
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
        if (clipboardHistoryOverlay != null) return clipboardHistoryOverlay;
        if (jobMonitorOverlay != null) return jobMonitorOverlay;
        if (maskBuilderOverlay != null) return maskBuilderOverlay;
        if (nbtEditorOverlay != null) return nbtEditorOverlay;
        if (blockReplaceOverlay != null) return blockReplaceOverlay;
        if (exportOverlay != null) return exportOverlay;
        return null;
    }

    public void collectActiveOverlays(java.util.List<FlowLayout> out) {
        for (FlowLayout ov : new FlowLayout[]{clipboardHistoryOverlay, jobMonitorOverlay,
                nbtEditorOverlay, blockReplaceOverlay, exportOverlay, maskBuilderOverlay}) {
            if (ov != null && ov.parent() != null) out.add(ov);
        }
    }

    public boolean isAnyOpen() {
        return isClipboardHistoryModalOpen()
                || isJobMonitorModalOpen()
                || isNbtEditorModalOpen()
                || isBlockReplaceModalOpen()
                || isMaskBuilderModalOpen()
                || isExportModalOpen();
    }

    public boolean closeOverlay(FlowLayout target) {
        if (target == null) return false;
        if (target == clipboardHistoryOverlay) { closeClipboardHistoryModal(); return true; }
        if (target == jobMonitorOverlay) { closeJobMonitorModal(); return true; }
        if (target == nbtEditorOverlay) { closeNbtEditorModal(); return true; }
        if (target == blockReplaceOverlay) { closeBlockReplaceModal(); return true; }
        if (target == maskBuilderOverlay) { closeMaskBuilderModal(); return true; }
        if (target == exportOverlay) { closeExportModal(); return true; }
        return false;
    }

    public boolean closeTransient() {
        if (clipboardHistoryOverlay != null && clipboardHistoryOverlay.parent() != null) {
            closeClipboardHistoryModal();
            return true;
        }
        if (jobMonitorOverlay != null && jobMonitorOverlay.parent() != null) {
            closeJobMonitorModal();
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
