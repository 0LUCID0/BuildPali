package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command.BuildPaliCommandDropdownManager;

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

    public void openCommandPalette() {
        openCommandPalette("");
    }

    public void openCommandPalette(String initialQuery) {
        if (dropdownManager != null) dropdownManager.closeDropdown();
        modalCoordinator.openCommandPaletteModal(mainScreen, getRoot(), initialQuery);
    }

    public void openSettingsModal() {
        openSettingsModal(0);
    }

    public void openSettingsModal(int categoryIndex) {
        openSettingsModal(categoryIndex, null);
    }

    public void openSettingsModal(int categoryIndex, String sectionFocus) {
        openModal(root -> modalCoordinator.openSettingsModal(mainScreen, root, categoryIndex, sectionFocus));
    }

    public void closeSettingsModal() {
        modalCoordinator.closeSettingsModal();
    }

    public void openPatternModal() {
        openModal(root -> modalCoordinator.dialogs().openPatternModal(mainScreen, root, () -> {
            modalCoordinator.closeCommandPaletteModal();
            modalCoordinator.closeSettingsModal();
        }));
    }

    public void closePatternModal() {
        modalCoordinator.dialogs().closePatternModal();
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
        openModal(root -> modalCoordinator.dialogs().openDecisionModal(
                mainScreen, root, title, headline, detailLine1, detailLine2,
                confirmLabel, cancelLabel, accentColor, onConfirm, onCancel
        ));
    }

    public void closeDecisionModal() {
        modalCoordinator.dialogs().closeDecisionModal();
    }

    public void openSchematicBrowserModal() {
        openModal(root -> modalCoordinator.dialogs().openSchematicBrowserModal(mainScreen, root, () -> {
            modalCoordinator.closeCommandPaletteModal();
            modalCoordinator.closeSettingsModal();
            modalCoordinator.dialogs().closePatternModal();
        }));
    }

    public void closeSchematicBrowserModal() {
        modalCoordinator.dialogs().closeSchematicBrowserModal();
    }

    /** One section of the work on the selection (replace, fill, mask...) in a small window: {@link SectionModal}. */
    /** The gizmo's menu at (x, y), acting along the handle right-clicked. */
    public void openGizmoMenu(int x, int y) {
        String[] t = dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.handleTarget();
        openModal(root -> modalCoordinator.dialogs().openGizmoMenu(root, new GizmoMenu.Target(t[0], t[1]), x, y));
    }

    public void openSection(String title) {
        openModal(root -> modalCoordinator.dialogs().openSectionModal(mainScreen, root, title, modalCoordinator::closeCommandPaletteModal));
    }

    /** A long list to pick one thing from (a brush, a shape, a biome...): {@link BuildPaliPickerModal}. */
    public void openPicker(String key, net.minecraft.text.Text title, java.util.List<BuildPaliPickerModal.Group> groups,
                           java.util.List<BuildPaliPickerModal.Entry> entries, String current, java.util.function.Consumer<String> onPick) {
        openModal(root -> modalCoordinator.dialogs().openPickerModal(root, key, title, groups, entries, current, onPick,
            modalCoordinator::closeCommandPaletteModal));
    }

    public void openKeybindCheatSheetModal() {
        openModal(root -> modalCoordinator.dialogs().openKeybindCheatSheetModal(mainScreen, root, modalCoordinator::closeCommandPaletteModal));
    }

    public void closeKeybindCheatSheetModal() {
        modalCoordinator.dialogs().closeKeybindCheatSheetModal();
    }

    public void openColorPickerModal(int initialColor, java.util.function.Consumer<Integer> onColorSelected) {
        openModal(root -> modalCoordinator.tools().openColorPickerModal(mainScreen, root, initialColor, onColorSelected));
    }

    public void closeColorPickerModal() {
        modalCoordinator.tools().closeColorPickerModal();
    }

    public void openNbtEditorModal(String initialNbt, java.util.function.Consumer<String> onApply) {
        openModal(root -> modalCoordinator.tools().openNbtEditorModal(mainScreen, root, initialNbt, onApply));
    }

    public void closeNbtEditorModal() {
        modalCoordinator.tools().closeNbtEditorModal();
    }

    public void openBlockReplaceModal() {
        openModal(root -> modalCoordinator.tools().openBlockReplaceModal(mainScreen, root));
    }

    public void closeBlockReplaceModal() {
        modalCoordinator.tools().closeBlockReplaceModal();
    }

    public void openExportModal() {
        openModal(root -> modalCoordinator.tools().openExportModal(mainScreen, root));
    }

    public void closeExportModal() {
        modalCoordinator.tools().closeExportModal();
    }

    public void openRadialMenuModal() {
        openModal(root -> modalCoordinator.tools().openRadialMenuModal(mainScreen, root));
    }

    public void closeRadialMenuModal() {
        modalCoordinator.tools().closeRadialMenuModal();
    }

    public void openClipboardHistoryModal() {
        openModal(root -> modalCoordinator.tools().openClipboardHistoryModal(mainScreen, root));
    }

    public void closeClipboardHistoryModal() {
        modalCoordinator.tools().closeClipboardHistoryModal();
    }

    public void openActionStudioModal() {
        openModal(root -> modalCoordinator.creative().openActionStudioModal(mainScreen, root));
    }

    public void closeActionStudioModal() {
        modalCoordinator.creative().closeActionStudioModal();
    }

    public void openMultiGradientModal() {
        openModal(root -> modalCoordinator.creative().openMultiGradientModal(mainScreen, root));
    }

    public void closeMultiGradientModal() {
        modalCoordinator.creative().closeMultiGradientModal();
    }

    public void openDeformStudioModal() {
        openModal(root -> modalCoordinator.creative().openDeformStudioModal(mainScreen, root));
    }

    public void closeDeformStudioModal() {
        modalCoordinator.creative().closeDeformStudioModal();
    }

    public void openJobMonitorModal() {
        openModal(root -> modalCoordinator.tools().openJobMonitorModal(mainScreen, root));
    }

    public void closeJobMonitorModal() {
        modalCoordinator.tools().closeJobMonitorModal();
    }

    public void openEntityPoseModal() {
        openModal(root -> modalCoordinator.creative().openEntityPoseModal(mainScreen, root));
    }

    public void closeEntityPoseModal() {
        modalCoordinator.creative().closeEntityPoseModal();
    }

    public void openScatterStudioModal() {
        openModal(root -> modalCoordinator.creative().openScatterStudioModal(mainScreen, root));
    }

    public void closeScatterStudioModal() {
        modalCoordinator.creative().closeScatterStudioModal();
    }
}
