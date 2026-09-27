package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import io.wispforest.owo.ui.container.FlowLayout;

import java.util.function.Consumer;

/**
 * Studio & tool modal lifecycle coordinator (BuildPaliStudioModalCoordinator).
 * Coordinates creative and utility studio modals by delegating to
 * {@link CreativeStudioModalCoordinator} and {@link UtilityStudioModalCoordinator}.
 */
public class BuildPaliStudioModalCoordinator {

    private final CreativeStudioModalCoordinator creative = new CreativeStudioModalCoordinator();
    private final UtilityStudioModalCoordinator utility = new UtilityStudioModalCoordinator();

    public CreativeStudioModalCoordinator getCreativeCoordinator() {
        return creative;
    }

    public UtilityStudioModalCoordinator getUtilityCoordinator() {
        return utility;
    }

    // ── RadialMenuModal ──
    public void openRadialMenuModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        utility.openRadialMenuModal(mainScreen, rootComponent);
    }

    public void closeRadialMenuModal() {
        utility.closeRadialMenuModal();
    }

    public boolean isRadialMenuModalOpen() {
        return utility.isRadialMenuModalOpen();
    }

    public FlowLayout getRadialMenuOverlay() {
        return utility.getRadialMenuOverlay();
    }

    // ── ClipboardHistoryModal ──
    public void openClipboardHistoryModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        utility.openClipboardHistoryModal(mainScreen, rootComponent);
    }

    public void closeClipboardHistoryModal() {
        utility.closeClipboardHistoryModal();
    }

    public boolean isClipboardHistoryModalOpen() {
        return utility.isClipboardHistoryModalOpen();
    }

    public FlowLayout getClipboardHistoryOverlay() {
        return utility.getClipboardHistoryOverlay();
    }

    // ── ActionStudioModal ──
    public void openActionStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        creative.openActionStudioModal(mainScreen, rootComponent);
    }

    public void closeActionStudioModal() {
        creative.closeActionStudioModal();
    }

    public boolean isActionStudioModalOpen() {
        return creative.isActionStudioModalOpen();
    }

    public FlowLayout getActionStudioOverlay() {
        return creative.getActionStudioOverlay();
    }

    // ── MultiGradientModal ──
    public void openMultiGradientModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        creative.openMultiGradientModal(mainScreen, rootComponent);
    }

    public void closeMultiGradientModal() {
        creative.closeMultiGradientModal();
    }

    public boolean isMultiGradientModalOpen() {
        return creative.isMultiGradientModalOpen();
    }

    public FlowLayout getMultiGradientOverlay() {
        return creative.getMultiGradientOverlay();
    }

    // ── DeformStudioModal ──
    public void openDeformStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        creative.openDeformStudioModal(mainScreen, rootComponent);
    }

    public void closeDeformStudioModal() {
        creative.closeDeformStudioModal();
    }

    public boolean isDeformStudioModalOpen() {
        return creative.isDeformStudioModalOpen();
    }

    public FlowLayout getDeformStudioOverlay() {
        return creative.getDeformStudioOverlay();
    }

    // ── JobMonitorModal ──
    public void openJobMonitorModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        utility.openJobMonitorModal(mainScreen, rootComponent);
    }

    public void closeJobMonitorModal() {
        utility.closeJobMonitorModal();
    }

    public boolean isJobMonitorModalOpen() {
        return utility.isJobMonitorModalOpen();
    }

    public FlowLayout getJobMonitorOverlay() {
        return utility.getJobMonitorOverlay();
    }

    // ── EntityPoseModal ──
    public void openEntityPoseModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        creative.openEntityPoseModal(mainScreen, rootComponent);
    }

    public void closeEntityPoseModal() {
        creative.closeEntityPoseModal();
    }

    public boolean isEntityPoseModalOpen() {
        return creative.isEntityPoseModalOpen();
    }

    public FlowLayout getEntityPoseOverlay() {
        return creative.getEntityPoseOverlay();
    }

    // ── ScatterStudioModal ──
    public void openScatterStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        creative.openScatterStudioModal(mainScreen, rootComponent);
    }

    public void closeScatterStudioModal() {
        creative.closeScatterStudioModal();
    }

    public boolean isScatterStudioModalOpen() {
        return creative.isScatterStudioModalOpen();
    }

    public FlowLayout getScatterStudioOverlay() {
        return creative.getScatterStudioOverlay();
    }

    // ── ColorPickerModal ──
    public void openColorPickerModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            int initialColor,
            Consumer<Integer> onColorSelected
    ) {
        utility.openColorPickerModal(mainScreen, rootComponent, initialColor, onColorSelected);
    }

    public void closeColorPickerModal() {
        utility.closeColorPickerModal();
    }

    public boolean isColorPickerModalOpen() {
        return utility.isColorPickerModalOpen();
    }

    public FlowLayout getColorPickerOverlay() {
        return utility.getColorPickerOverlay();
    }

    // ── NbtEditorModal ──
    public void openNbtEditorModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            String initialNbt,
            Consumer<String> onApply
    ) {
        utility.openNbtEditorModal(mainScreen, rootComponent, initialNbt, onApply);
    }

    public void closeNbtEditorModal() {
        utility.closeNbtEditorModal();
    }

    public boolean isNbtEditorModalOpen() {
        return utility.isNbtEditorModalOpen();
    }

    public FlowLayout getNbtEditorOverlay() {
        return utility.getNbtEditorOverlay();
    }

    // ── BlockReplaceModal ──
    public void openBlockReplaceModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        utility.openBlockReplaceModal(mainScreen, rootComponent);
    }

    public void closeBlockReplaceModal() {
        utility.closeBlockReplaceModal();
    }

    public boolean isBlockReplaceModalOpen() {
        return utility.isBlockReplaceModalOpen();
    }

    public FlowLayout getBlockReplaceOverlay() {
        return utility.getBlockReplaceOverlay();
    }

    // ── ExportModal ──
    public void openExportModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        utility.openExportModal(mainScreen, rootComponent);
    }

    public void closeExportModal() {
        utility.closeExportModal();
    }

    public boolean isExportModalOpen() {
        return utility.isExportModalOpen();
    }

    public FlowLayout getExportOverlay() {
        return utility.getExportOverlay();
    }

    // ── Aggregate Helpers ──

    public FlowLayout getActiveStudioOverlay() {
        FlowLayout creativeOverlay = creative.getActiveStudioOverlay();
        if (creativeOverlay != null) return creativeOverlay;
        return utility.getActiveStudioOverlay();
    }

    public boolean isAnyStudioModalOpen() {
        return creative.isAnyStudioModalOpen() || utility.isAnyStudioModalOpen();
    }

    public boolean closeTransientStudioModal() {
        return creative.closeTransientStudioModal() || utility.closeTransientStudioModal();
    }
}
