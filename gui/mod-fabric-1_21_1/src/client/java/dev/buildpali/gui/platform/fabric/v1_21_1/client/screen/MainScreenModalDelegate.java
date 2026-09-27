package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import io.wispforest.owo.ui.container.FlowLayout;

import java.util.function.Consumer;

/**
 * BuildPaliOwoMainScreen의 모달 열기/닫기 라이프사이클을 전담하는 델리게이트 (MainScreenModalDelegate)
 */
public class MainScreenModalDelegate {

    private final BuildPaliOwoMainScreen mainScreen;
    private final BuildPaliModalCoordinator modalCoordinator;
    private final BuildPaliCommandDropdownManager dropdownManager;

    public MainScreenModalDelegate(
            BuildPaliOwoMainScreen mainScreen,
            BuildPaliModalCoordinator modalCoordinator,
            BuildPaliCommandDropdownManager dropdownManager
    ) {
        this.mainScreen = mainScreen;
        this.modalCoordinator = modalCoordinator;
        this.dropdownManager = dropdownManager;
    }

    private FlowLayout getRoot() {
        return mainScreen != null ? mainScreen.getRootComponent() : null;
    }

    private void openModal(Consumer<FlowLayout> opener) {
        if (dropdownManager != null) dropdownManager.closeDropdown();
        FlowLayout root = getRoot();
        opener.accept(root);
        if (mainScreen != null) {
            mainScreen.inflateAndMountRoot();
        }
    }

    public void openCommandPalette(String initialQuery) {
        if (dropdownManager != null) dropdownManager.closeDropdown();
        modalCoordinator.openCommandPaletteModal(mainScreen, getRoot(), initialQuery);
    }

    public void openSettingsModal(int categoryIndex) {
        openModal(root -> modalCoordinator.openSettingsModal(mainScreen, root, categoryIndex));
    }

    public void closeSettingsModal() {
        modalCoordinator.closeSettingsModal();
    }

    public void openPatternModal() {
        openModal(root -> modalCoordinator.openPatternModal(mainScreen, root));
    }

    public void closePatternModal() {
        modalCoordinator.closePatternModal();
    }

    public void openDecisionModal(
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
        openModal(root -> modalCoordinator.openDecisionModal(
                mainScreen, root, title, headline, detailLine1, detailLine2,
                confirmLabel, cancelLabel, accentColor, onConfirm, onCancel
        ));
    }

    public void closeDecisionModal() {
        modalCoordinator.closeDecisionModal();
    }

    public void openSchematicBrowserModal() {
        openModal(root -> modalCoordinator.openSchematicBrowserModal(mainScreen, root));
    }

    public void closeSchematicBrowserModal() {
        modalCoordinator.closeSchematicBrowserModal();
    }

    public void openKeybindCheatSheetModal() {
        openModal(root -> modalCoordinator.openKeybindCheatSheetModal(mainScreen, root));
    }

    public void closeKeybindCheatSheetModal() {
        modalCoordinator.closeKeybindCheatSheetModal();
    }

    public void openColorPickerModal(int initialColor, java.util.function.Consumer<Integer> onColorSelected) {
        openModal(root -> modalCoordinator.openColorPickerModal(mainScreen, root, initialColor, onColorSelected));
    }

    public void closeColorPickerModal() {
        modalCoordinator.closeColorPickerModal();
    }

    public void openNbtEditorModal(String initialNbt, java.util.function.Consumer<String> onApply) {
        openModal(root -> modalCoordinator.openNbtEditorModal(mainScreen, root, initialNbt, onApply));
    }

    public void closeNbtEditorModal() {
        modalCoordinator.closeNbtEditorModal();
    }

    public void openBlockReplaceModal() {
        openModal(root -> modalCoordinator.openBlockReplaceModal(mainScreen, root));
    }

    public void closeBlockReplaceModal() {
        modalCoordinator.closeBlockReplaceModal();
    }

    public void openExportModal() {
        openModal(root -> modalCoordinator.openExportModal(mainScreen, root));
    }

    public void closeExportModal() {
        modalCoordinator.closeExportModal();
    }

    public void openRadialMenuModal() {
        openModal(root -> modalCoordinator.openRadialMenuModal(mainScreen, root));
    }

    public void closeRadialMenuModal() {
        modalCoordinator.closeRadialMenuModal();
    }

    public void openClipboardHistoryModal() {
        openModal(root -> modalCoordinator.openClipboardHistoryModal(mainScreen, root));
    }

    public void closeClipboardHistoryModal() {
        modalCoordinator.closeClipboardHistoryModal();
    }

    public void openActionStudioModal() {
        openModal(root -> modalCoordinator.openActionStudioModal(mainScreen, root));
    }

    public void closeActionStudioModal() {
        modalCoordinator.closeActionStudioModal();
    }

    public void openMultiGradientModal() {
        openModal(root -> modalCoordinator.openMultiGradientModal(mainScreen, root));
    }

    public void closeMultiGradientModal() {
        modalCoordinator.closeMultiGradientModal();
    }

    public void openDeformStudioModal() {
        openModal(root -> modalCoordinator.openDeformStudioModal(mainScreen, root));
    }

    public void closeDeformStudioModal() {
        modalCoordinator.closeDeformStudioModal();
    }

    public void openJobMonitorModal() {
        openModal(root -> modalCoordinator.openJobMonitorModal(mainScreen, root));
    }

    public void closeJobMonitorModal() {
        modalCoordinator.closeJobMonitorModal();
    }

    public void openEntityPoseModal() {
        openModal(root -> modalCoordinator.openEntityPoseModal(mainScreen, root));
    }

    public void closeEntityPoseModal() {
        modalCoordinator.closeEntityPoseModal();
    }

    public void openScatterStudioModal() {
        openModal(root -> modalCoordinator.openScatterStudioModal(mainScreen, root));
    }

    public void closeScatterStudioModal() {
        modalCoordinator.closeScatterStudioModal();
    }
}
