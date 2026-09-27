package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.container.FlowLayout;
import com.mojang.blaze3d.systems.RenderSystem;

/**
 * 모달 오버레이 생명주기 관리자 (BuildPaliModalCoordinator)
 * SRP 원칙에 따라 환경설정 모달 및 커맨드 팔레트 모달의 생성, 마운트, 닫기 및 ESC 키 닫기 라이프사이클을 전담하며,
 * 유틸리티 모달(UtilityModalCoordinator)과 스튜디오 모달(StudioModalCoordinator)을 총괄 조정한다.
 */
public class BuildPaliModalCoordinator {

    private final BuildPaliStudioModalCoordinator studioCoordinator = new BuildPaliStudioModalCoordinator();
    private final BuildPaliUtilityModalCoordinator utilityCoordinator = new BuildPaliUtilityModalCoordinator();

    private BuildPaliSettingsModal settingsModal;
    private FlowLayout settingsModalOverlay;
    private BuildPaliCommandPaletteModal commandPaletteModal;
    private FlowLayout commandPaletteOverlay;

    public void openSettingsModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        openSettingsModal(mainScreen, rootComponent, 0);
    }

    public void openSettingsModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent, int initialCategory) {
        if (rootComponent == null) return;
        closeCommandPaletteModal();
        closeSettingsModal();

        settingsModal = new BuildPaliSettingsModal(mainScreen, this::closeSettingsModal, initialCategory);
        settingsModalOverlay = settingsModal.buildModal();
        rootComponent.child(settingsModalOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    /**
     * The open settings modal laid out again for a new window size: the same modal, so its page,
     * search, scroll position, open sections and key baseline stay (closing and opening a new one
     * went back to the first page with everything reset).
     */
    public void relayoutSettingsModal(FlowLayout rootComponent) {
        if (settingsModal == null || rootComponent == null) return;
        double scrolled = settingsModal.detailScrollOffset();
        java.util.Map<String, Boolean> open = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection.expandedByTitle();
        cleanupModalOverlay(settingsModalOverlay);
        settingsModalOverlay = settingsModal.buildModal();
        rootComponent.child(settingsModalOverlay);
        UIButtonStyler.apply(rootComponent);
        dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection.restoreExpanded(open);
        settingsModal.restoreDetailScroll(scrolled);
    }

    /**
     * 모달 오버레이를 부모 UI 트리에서 안전하게 언마운트하고,
     * 모달 닫힘 후 마인크래프트 OpenGL 렌더 상태(DepthTest, Blend 등)를 확실히 복원합니다.
     */
    public static void cleanupModalOverlay(FlowLayout overlay) {
        if (overlay != null && overlay.parent() != null) {
            overlay.parent().removeChild(overlay);
        }
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public void closeSettingsModal() {
        BuildPaliSettingsModal modal = settingsModal;
        settingsModal = null;
        if (modal != null) {
            modal.closeModal();
        }
        cleanupModalOverlay(settingsModalOverlay);
        settingsModalOverlay = null;
    }

    public void openCommandPaletteModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent, String initialQuery) {
        if (rootComponent == null) return;
        if (settingsModalOverlay != null && settingsModalOverlay.parent() != null) return;

        closeCommandPaletteModal();
        String normalizedQuery = initialQuery == null ? "" : initialQuery.trim();
        commandPaletteModal = new BuildPaliCommandPaletteModal(mainScreen, normalizedQuery, () -> {
            commandPaletteModal = null;
            commandPaletteOverlay = null;
        });
        commandPaletteOverlay = commandPaletteModal.buildModal();
        rootComponent.child(commandPaletteOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeCommandPaletteModal() {
        if (commandPaletteModal != null) {
            commandPaletteModal.closeModal();
            commandPaletteModal = null;
        }
        cleanupModalOverlay(commandPaletteOverlay);
        commandPaletteOverlay = null;
    }

    public boolean isCommandPaletteOpen() {
        return commandPaletteModal != null;
    }

    public FlowLayout getSettingsOverlay() { return settingsModalOverlay; }

    public FlowLayout getPatternOverlay() { return utilityCoordinator.getPatternOverlay(); }

    public FlowLayout getActiveModalOverlay() {
        if (commandPaletteOverlay != null) return commandPaletteOverlay;
        return getActiveDimModalOverlay();
    }

    public FlowLayout getActiveDimModalOverlay() {
        FlowLayout studioOverlay = studioCoordinator.getActiveStudioOverlay();
        if (studioOverlay != null) return studioOverlay;
        FlowLayout utilityOverlay = utilityCoordinator.getActiveUtilityOverlay();
        if (utilityOverlay != null) return utilityOverlay;
        if (settingsModalOverlay != null) return settingsModalOverlay;
        return null;
    }

    public boolean isModalDimActive() {
        return studioCoordinator.isAnyStudioModalOpen()
                || utilityCoordinator.isAnyUtilityModalOpen()
                || isSettingsOpen();
    }

    public void rebuildSettingsDetail() { if (settingsModal != null) settingsModal.rebuildDetail(); }

    public boolean isSettingsOpen() {
        return settingsModal != null;
    }

    // ── Utility Modals (delegated to utilityCoordinator) ──

    public void openPatternModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        utilityCoordinator.openPatternModal(mainScreen, rootComponent, () -> {
            closeCommandPaletteModal();
            closeSettingsModal();
        });
    }

    public void closePatternModal() {
        utilityCoordinator.closePatternModal();
    }

    public boolean isPatternModalOpen() {
        return utilityCoordinator.isPatternModalOpen();
    }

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
        utilityCoordinator.openDecisionModal(
                mainScreen, rootComponent, title, headline,
                detailLine1, detailLine2, confirmLabel, cancelLabel,
                accentColor, onConfirm, onCancel
        );
    }

    public void closeDecisionModal() {
        utilityCoordinator.closeDecisionModal();
    }

    public boolean isDecisionModalOpen() {
        return utilityCoordinator.isDecisionModalOpen();
    }

    public void openSchematicBrowserModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        utilityCoordinator.openSchematicBrowserModal(mainScreen, rootComponent, () -> {
            closeCommandPaletteModal();
            closeSettingsModal();
            closePatternModal();
        });
    }

    public void closeSchematicBrowserModal() {
        utilityCoordinator.closeSchematicBrowserModal();
    }

    public boolean isSchematicBrowserModalOpen() {
        return utilityCoordinator.isSchematicBrowserModalOpen();
    }

    public void openKeybindCheatSheetModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        utilityCoordinator.openKeybindCheatSheetModal(mainScreen, rootComponent, this::closeCommandPaletteModal);
    }

    public void closeKeybindCheatSheetModal() {
        utilityCoordinator.closeKeybindCheatSheetModal();
    }

    public boolean isKeybindCheatSheetModalOpen() {
        return utilityCoordinator.isKeybindCheatSheetModalOpen();
    }

    // ── Studio Modals (delegated to studioCoordinator) ──

    public void openColorPickerModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            int initialColor,
            java.util.function.Consumer<Integer> onColorSelected
    ) {
        studioCoordinator.openColorPickerModal(mainScreen, rootComponent, initialColor, onColorSelected);
    }

    public void closeColorPickerModal() {
        studioCoordinator.closeColorPickerModal();
    }

    public boolean isColorPickerModalOpen() {
        return studioCoordinator.isColorPickerModalOpen();
    }

    public void openNbtEditorModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            String initialNbt,
            java.util.function.Consumer<String> onApply
    ) {
        studioCoordinator.openNbtEditorModal(mainScreen, rootComponent, initialNbt, onApply);
    }

    public void closeNbtEditorModal() {
        studioCoordinator.closeNbtEditorModal();
    }

    public boolean isNbtEditorModalOpen() {
        return studioCoordinator.isNbtEditorModalOpen();
    }

    public void openBlockReplaceModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        studioCoordinator.openBlockReplaceModal(mainScreen, rootComponent);
    }

    public void closeBlockReplaceModal() {
        studioCoordinator.closeBlockReplaceModal();
    }

    public boolean isBlockReplaceModalOpen() {
        return studioCoordinator.isBlockReplaceModalOpen();
    }

    public void openExportModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        studioCoordinator.openExportModal(mainScreen, rootComponent);
    }

    public void closeExportModal() {
        studioCoordinator.closeExportModal();
    }

    public boolean isExportModalOpen() {
        return studioCoordinator.isExportModalOpen();
    }

    public BuildPaliStudioModalCoordinator getStudioCoordinator() {
        return studioCoordinator;
    }

    public BuildPaliUtilityModalCoordinator getUtilityCoordinator() {
        return utilityCoordinator;
    }

    public void openRadialMenuModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        studioCoordinator.openRadialMenuModal(mainScreen, rootComponent);
    }

    public void closeRadialMenuModal() {
        studioCoordinator.closeRadialMenuModal();
    }

    public boolean isRadialMenuModalOpen() {
        return studioCoordinator.isRadialMenuModalOpen();
    }

    public void openClipboardHistoryModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        studioCoordinator.openClipboardHistoryModal(mainScreen, rootComponent);
    }

    public void closeClipboardHistoryModal() {
        studioCoordinator.closeClipboardHistoryModal();
    }

    public boolean isClipboardHistoryModalOpen() {
        return studioCoordinator.isClipboardHistoryModalOpen();
    }

    public void openActionStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        studioCoordinator.openActionStudioModal(mainScreen, rootComponent);
    }

    public void closeActionStudioModal() {
        studioCoordinator.closeActionStudioModal();
    }

    public boolean isActionStudioModalOpen() {
        return studioCoordinator.isActionStudioModalOpen();
    }

    public void openMultiGradientModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        studioCoordinator.openMultiGradientModal(mainScreen, rootComponent);
    }

    public void closeMultiGradientModal() {
        studioCoordinator.closeMultiGradientModal();
    }

    public boolean isMultiGradientModalOpen() {
        return studioCoordinator.isMultiGradientModalOpen();
    }

    public void openDeformStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        studioCoordinator.openDeformStudioModal(mainScreen, rootComponent);
    }

    public void closeDeformStudioModal() {
        studioCoordinator.closeDeformStudioModal();
    }

    public boolean isDeformStudioModalOpen() {
        return studioCoordinator.isDeformStudioModalOpen();
    }

    public void openJobMonitorModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        studioCoordinator.openJobMonitorModal(mainScreen, rootComponent);
    }

    public void closeJobMonitorModal() {
        studioCoordinator.closeJobMonitorModal();
    }

    public boolean isJobMonitorModalOpen() {
        return studioCoordinator.isJobMonitorModalOpen();
    }

    public void openEntityPoseModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        studioCoordinator.openEntityPoseModal(mainScreen, rootComponent);
    }

    public void closeEntityPoseModal() {
        studioCoordinator.closeEntityPoseModal();
    }

    public boolean isEntityPoseModalOpen() {
        return studioCoordinator.isEntityPoseModalOpen();
    }

    public void openScatterStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        studioCoordinator.openScatterStudioModal(mainScreen, rootComponent);
    }

    public void closeScatterStudioModal() {
        studioCoordinator.closeScatterStudioModal();
    }

    public boolean isScatterStudioModalOpen() {
        return studioCoordinator.isScatterStudioModalOpen();
    }

    public boolean isAnyModalOpen() {
        return isCommandPaletteOpen()
                || isSettingsOpen()
                || utilityCoordinator.isAnyUtilityModalOpen()
                || studioCoordinator.isAnyStudioModalOpen();
    }

    public void runCommandPaletteQuery() {
        if (commandPaletteModal != null) {
            commandPaletteModal.runQuery();
        }
    }

    public boolean closeTransientModals() {
        if (studioCoordinator.closeTransientStudioModal()) {
            return true;
        }
        if (utilityCoordinator.closeTransientUtilityModal()) {
            return true;
        }
        if (commandPaletteOverlay != null && commandPaletteOverlay.parent() != null) {
            closeCommandPaletteModal();
            return true;
        }
        if (settingsModalOverlay != null && settingsModalOverlay.parent() != null && settingsModal != null) {
            closeSettingsModal();
            return true;
        }
        return false;
    }
}