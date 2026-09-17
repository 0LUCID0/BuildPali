package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.container.FlowLayout;
import com.mojang.blaze3d.systems.RenderSystem;

/**
 * 모달 오버레이 생명주기 관리자 (BuildPaliModalCoordinator)
 * SRP 원칙에 따라 환경설정 모달 및 커맨드 팔레트 모달의 생성, 마운트, 닫기 및 ESC 키 닫기 라이프사이클을 전담한다.
 */
public class BuildPaliModalCoordinator {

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

    public void closeSettingsModal() {
        // 재진입 가드: 필드를 먼저 비워, 모달의 onClose 콜백이 다시 이 메서드를 호출해도 재귀하지 않게 한다.
        BuildPaliSettingsModal modal = settingsModal;
        settingsModal = null;
        if (modal != null) {
            modal.closeModal();
        }
        if (settingsModalOverlay != null && settingsModalOverlay.parent() != null) {
            settingsModalOverlay.parent().removeChild(settingsModalOverlay);
        }
        settingsModalOverlay = null;

        // 모달 닫힘 시 OpenGL 상태 확실히 복원
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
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
        if (commandPaletteOverlay != null && commandPaletteOverlay.parent() != null) {
            commandPaletteOverlay.parent().removeChild(commandPaletteOverlay);
        }
        commandPaletteOverlay = null;
    }

    public boolean isCommandPaletteOpen() {
        return commandPaletteModal != null;
    }

    public FlowLayout getSettingsOverlay() { return settingsModalOverlay; }

    public FlowLayout getPatternOverlay() { return patternModalOverlay; }

    public FlowLayout getActiveModalOverlay() {
        if (commandPaletteOverlay != null) return commandPaletteOverlay;
        return getActiveDimModalOverlay();
    }

    public FlowLayout getActiveDimModalOverlay() {
        if (actionStudioOverlay != null) return actionStudioOverlay;
        if (multiGradientOverlay != null) return multiGradientOverlay;
        if (deformStudioOverlay != null) return deformStudioOverlay;
        if (jobMonitorOverlay != null) return jobMonitorOverlay;
        if (entityPoseOverlay != null) return entityPoseOverlay;
        if (scatterStudioOverlay != null) return scatterStudioOverlay;
        if (decisionModalOverlay != null) return decisionModalOverlay;
        if (colorPickerOverlay != null) return colorPickerOverlay;
        if (keybindCheatSheetOverlay != null) return keybindCheatSheetOverlay;
        if (schematicBrowserOverlay != null) return schematicBrowserOverlay;
        if (nbtEditorOverlay != null) return nbtEditorOverlay;
        if (blockReplaceOverlay != null) return blockReplaceOverlay;
        if (exportOverlay != null) return exportOverlay;
        if (radialMenuOverlay != null) return radialMenuOverlay;
        if (clipboardHistoryOverlay != null) return clipboardHistoryOverlay;
        if (settingsModalOverlay != null) return settingsModalOverlay;
        if (patternModalOverlay != null) return patternModalOverlay;
        return null;
    }

    public boolean isModalDimActive() {
        return isActionStudioModalOpen()
                || isMultiGradientModalOpen()
                || isDeformStudioModalOpen()
                || isJobMonitorModalOpen()
                || isEntityPoseModalOpen()
                || isScatterStudioModalOpen()
                || isDecisionModalOpen()
                || isColorPickerModalOpen()
                || isKeybindCheatSheetModalOpen()
                || isSchematicBrowserModalOpen()
                || isNbtEditorModalOpen()
                || isBlockReplaceModalOpen()
                || isExportModalOpen()
                || isRadialMenuModalOpen()
                || isClipboardHistoryModalOpen()
                || isSettingsOpen()
                || isPatternModalOpen();
    }

    public void rebuildSettingsDetail() { if (settingsModal != null) settingsModal.rebuildDetail(); }

    public boolean isSettingsOpen() {
        return settingsModal != null;
    }

    private BuildPaliBlockPatternModal patternModal;
    private FlowLayout patternModalOverlay;

    public void openPatternModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        if (patternModal != null && patternModalOverlay != null && patternModalOverlay.parent() != null) {
            return;
        }
        closeCommandPaletteModal();
        closeSettingsModal();
        closePatternModal();

        patternModal = new BuildPaliBlockPatternModal(mainScreen, this::closePatternModal);
        patternModalOverlay = patternModal.buildModal();
        rootComponent.child(patternModalOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closePatternModal() {
        patternModal = null;
        if (patternModalOverlay != null && patternModalOverlay.parent() != null) {
            patternModalOverlay.parent().removeChild(patternModalOverlay);
        }
        patternModalOverlay = null;

        // 모달 닫힘 시 OpenGL 상태 확실히 복원
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isPatternModalOpen() {
        return patternModal != null;
    }

    // ── 1순위: BuildPaliDecisionModal (인스크린 확인/결정 모달) ──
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

    public void closeDecisionModal() {
        decisionModal = null;
        if (decisionModalOverlay != null && decisionModalOverlay.parent() != null) {
            decisionModalOverlay.parent().removeChild(decisionModalOverlay);
        }
        decisionModalOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isDecisionModalOpen() {
        return decisionModal != null;
    }

    // ── 2순위: BuildPaliSchematicBrowserModal (블루프린트 & 스키매틱 브라우저 스튜디오) ──
    private BuildPaliSchematicBrowserModal schematicBrowserModal;
    private FlowLayout schematicBrowserOverlay;

    public void openSchematicBrowserModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        if (schematicBrowserModal != null && schematicBrowserOverlay != null && schematicBrowserOverlay.parent() != null) {
            return;
        }
        closeCommandPaletteModal();
        closeSettingsModal();
        closePatternModal();
        closeSchematicBrowserModal();

        schematicBrowserModal = new BuildPaliSchematicBrowserModal(mainScreen, this::closeSchematicBrowserModal);
        schematicBrowserOverlay = schematicBrowserModal.buildModal();
        rootComponent.child(schematicBrowserOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeSchematicBrowserModal() {
        schematicBrowserModal = null;
        if (schematicBrowserOverlay != null && schematicBrowserOverlay.parent() != null) {
            schematicBrowserOverlay.parent().removeChild(schematicBrowserOverlay);
        }
        schematicBrowserOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isSchematicBrowserModalOpen() {
        return schematicBrowserModal != null;
    }

    // ── 3순위: BuildPaliKeybindCheatSheetModal (단축키 퀵 레퍼런스 치트시트) ──
    private BuildPaliKeybindCheatSheetModal keybindCheatSheetModal;
    private FlowLayout keybindCheatSheetOverlay;

    public void openKeybindCheatSheetModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        if (keybindCheatSheetModal != null && keybindCheatSheetOverlay != null && keybindCheatSheetOverlay.parent() != null) {
            return;
        }
        closeCommandPaletteModal();
        closeKeybindCheatSheetModal();

        keybindCheatSheetModal = new BuildPaliKeybindCheatSheetModal(mainScreen, this::closeKeybindCheatSheetModal);
        keybindCheatSheetOverlay = keybindCheatSheetModal.buildModal();
        rootComponent.child(keybindCheatSheetOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeKeybindCheatSheetModal() {
        keybindCheatSheetModal = null;
        if (keybindCheatSheetOverlay != null && keybindCheatSheetOverlay.parent() != null) {
            keybindCheatSheetOverlay.parent().removeChild(keybindCheatSheetOverlay);
        }
        keybindCheatSheetOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isKeybindCheatSheetModalOpen() {
        return keybindCheatSheetModal != null;
    }

    // ── 4순위: BuildPaliColorPickerModal (고급 HSV 스펙트럼 컬러 피커) ──
    private BuildPaliColorPickerModal colorPickerModal;
    private FlowLayout colorPickerOverlay;

    public void openColorPickerModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            int initialColor,
            java.util.function.Consumer<Integer> onColorSelected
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
        if (colorPickerOverlay != null && colorPickerOverlay.parent() != null) {
            colorPickerOverlay.parent().removeChild(colorPickerOverlay);
        }
        colorPickerOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isColorPickerModalOpen() {
        return colorPickerModal != null;
    }

    // ── 5순위: BuildPaliNbtEditorModal (NBT & BlockState 심층 인스펙터 & 편집기) ──
    private BuildPaliNbtEditorModal nbtEditorModal;
    private FlowLayout nbtEditorOverlay;

    public void openNbtEditorModal(
            BuildPaliOwoMainScreen mainScreen,
            FlowLayout rootComponent,
            String initialNbt,
            java.util.function.Consumer<String> onApply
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
        if (nbtEditorOverlay != null && nbtEditorOverlay.parent() != null) {
            nbtEditorOverlay.parent().removeChild(nbtEditorOverlay);
        }
        nbtEditorOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isNbtEditorModalOpen() {
        return nbtEditorModal != null;
    }

    // ── 6순위: BuildPaliBlockReplaceModal (시각적 블록 치환 & 마스크 스튜디오) ──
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
        if (blockReplaceOverlay != null && blockReplaceOverlay.parent() != null) {
            blockReplaceOverlay.parent().removeChild(blockReplaceOverlay);
        }
        blockReplaceOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isBlockReplaceModalOpen() {
        return blockReplaceModal != null;
    }

    // ── 7순위: BuildPaliExportModal (통합 3D & 스키매틱 다중 포맷 익스포터) ──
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
        if (exportOverlay != null && exportOverlay.parent() != null) {
            exportOverlay.parent().removeChild(exportOverlay);
        }
        exportOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isExportModalOpen() {
        return exportModal != null;
    }

    // ── 8순위: BuildPaliRadialMenuModal (인스크린 방사형 파이 메뉴) ──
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
        if (radialMenuOverlay != null && radialMenuOverlay.parent() != null) {
            radialMenuOverlay.parent().removeChild(radialMenuOverlay);
        }
        radialMenuOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isRadialMenuModalOpen() {
        return radialMenuModal != null;
    }

    // ── 9순위: BuildPaliClipboardHistoryModal (클립보드 스냅샷 히스토리) ──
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
        if (clipboardHistoryOverlay != null && clipboardHistoryOverlay.parent() != null) {
            clipboardHistoryOverlay.parent().removeChild(clipboardHistoryOverlay);
        }
        clipboardHistoryOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isClipboardHistoryModalOpen() {
        return clipboardHistoryModal != null;
    }

    // ── Modal 10: BuildPaliActionStudioModal (GUI 액션 시퀀스 & 매크로 스튜디오) ──
    private BuildPaliActionStudioModal actionStudioModal;
    private FlowLayout actionStudioOverlay;

    public void openActionStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeActionStudioModal();

        actionStudioModal = new BuildPaliActionStudioModal(mainScreen, this::closeActionStudioModal);
        actionStudioOverlay = actionStudioModal.buildModal();
        rootComponent.child(actionStudioOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeActionStudioModal() {
        actionStudioModal = null;
        if (actionStudioOverlay != null && actionStudioOverlay.parent() != null) {
            actionStudioOverlay.parent().removeChild(actionStudioOverlay);
        }
        actionStudioOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isActionStudioModalOpen() {
        return actionStudioModal != null;
    }

    // ── Modal 11: BuildPaliMultiGradientModal (다단계 컬러 램프 그라디언트 믹서) ──
    private BuildPaliMultiGradientModal multiGradientModal;
    private FlowLayout multiGradientOverlay;

    public void openMultiGradientModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeMultiGradientModal();

        multiGradientModal = new BuildPaliMultiGradientModal(mainScreen, this::closeMultiGradientModal);
        multiGradientOverlay = multiGradientModal.buildModal();
        rootComponent.child(multiGradientOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeMultiGradientModal() {
        multiGradientModal = null;
        if (multiGradientOverlay != null && multiGradientOverlay.parent() != null) {
            multiGradientOverlay.parent().removeChild(multiGradientOverlay);
        }
        multiGradientOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isMultiGradientModalOpen() {
        return multiGradientModal != null;
    }

    // ── Modal 12: BuildPaliDeformStudioModal (기하 수식 변형 & 메쉬 디폼) ──
    private BuildPaliDeformStudioModal deformStudioModal;
    private FlowLayout deformStudioOverlay;

    public void openDeformStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeDeformStudioModal();

        deformStudioModal = new BuildPaliDeformStudioModal(mainScreen, this::closeDeformStudioModal);
        deformStudioOverlay = deformStudioModal.buildModal();
        rootComponent.child(deformStudioOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeDeformStudioModal() {
        deformStudioModal = null;
        if (deformStudioOverlay != null && deformStudioOverlay.parent() != null) {
            deformStudioOverlay.parent().removeChild(deformStudioOverlay);
        }
        deformStudioOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isDeformStudioModalOpen() {
        return deformStudioModal != null;
    }

    // ── Modal 13: BuildPaliJobMonitorModal (비동기 작업 큐 & 성능 모니터) ──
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
        if (jobMonitorOverlay != null && jobMonitorOverlay.parent() != null) {
            jobMonitorOverlay.parent().removeChild(jobMonitorOverlay);
        }
        jobMonitorOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isJobMonitorModalOpen() {
        return jobMonitorModal != null;
    }

    // ── Modal 14: BuildPaliEntityPoseModal (아머스탠드 3축 관절 포징 스튜디오) ──
    private BuildPaliEntityPoseModal entityPoseModal;
    private FlowLayout entityPoseOverlay;

    public void openEntityPoseModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeEntityPoseModal();

        entityPoseModal = new BuildPaliEntityPoseModal(mainScreen, this::closeEntityPoseModal);
        entityPoseOverlay = entityPoseModal.buildModal();
        rootComponent.child(entityPoseOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeEntityPoseModal() {
        entityPoseModal = null;
        if (entityPoseOverlay != null && entityPoseOverlay.parent() != null) {
            entityPoseOverlay.parent().removeChild(entityPoseOverlay);
        }
        entityPoseOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isEntityPoseModalOpen() {
        return entityPoseModal != null;
    }

    // ── Modal 15: BuildPaliScatterStudioModal (식생 & 절차적 스캐터 스튜디오) ──
    private BuildPaliScatterStudioModal scatterStudioModal;
    private FlowLayout scatterStudioOverlay;

    public void openScatterStudioModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent) {
        if (rootComponent == null) return;
        closeScatterStudioModal();

        scatterStudioModal = new BuildPaliScatterStudioModal(mainScreen, this::closeScatterStudioModal);
        scatterStudioOverlay = scatterStudioModal.buildModal();
        rootComponent.child(scatterStudioOverlay);
        UIButtonStyler.apply(rootComponent);
    }

    public void closeScatterStudioModal() {
        scatterStudioModal = null;
        if (scatterStudioOverlay != null && scatterStudioOverlay.parent() != null) {
            scatterStudioOverlay.parent().removeChild(scatterStudioOverlay);
        }
        scatterStudioOverlay = null;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    public boolean isScatterStudioModalOpen() {
        return scatterStudioModal != null;
    }

    public boolean isAnyModalOpen() {
        return isCommandPaletteOpen()
                || isSettingsOpen()
                || isPatternModalOpen()
                || isDecisionModalOpen()
                || isSchematicBrowserModalOpen()
                || isKeybindCheatSheetModalOpen()
                || isColorPickerModalOpen()
                || isNbtEditorModalOpen()
                || isBlockReplaceModalOpen()
                || isExportModalOpen()
                || isRadialMenuModalOpen()
                || isClipboardHistoryModalOpen()
                || isActionStudioModalOpen()
                || isMultiGradientModalOpen()
                || isDeformStudioModalOpen()
                || isJobMonitorModalOpen()
                || isEntityPoseModalOpen()
                || isScatterStudioModalOpen();
    }

    public void runCommandPaletteQuery() {
        if (commandPaletteModal != null) {
            commandPaletteModal.runQuery();
        }
    }

    public boolean closeTransientModals() {
        if (actionStudioOverlay != null && actionStudioOverlay.parent() != null) {
            closeActionStudioModal();
            return true;
        }
        if (multiGradientOverlay != null && multiGradientOverlay.parent() != null) {
            closeMultiGradientModal();
            return true;
        }
        if (deformStudioOverlay != null && deformStudioOverlay.parent() != null) {
            closeDeformStudioModal();
            return true;
        }
        if (jobMonitorOverlay != null && jobMonitorOverlay.parent() != null) {
            closeJobMonitorModal();
            return true;
        }
        if (entityPoseOverlay != null && entityPoseOverlay.parent() != null) {
            closeEntityPoseModal();
            return true;
        }
        if (scatterStudioOverlay != null && scatterStudioOverlay.parent() != null) {
            closeScatterStudioModal();
            return true;
        }
        if (radialMenuOverlay != null && radialMenuOverlay.parent() != null) {
            closeRadialMenuModal();
            return true;
        }
        if (decisionModalOverlay != null && decisionModalOverlay.parent() != null) {
            closeDecisionModal();
            return true;
        }
        if (clipboardHistoryOverlay != null && clipboardHistoryOverlay.parent() != null) {
            closeClipboardHistoryModal();
            return true;
        }
        if (exportOverlay != null && exportOverlay.parent() != null) {
            closeExportModal();
            return true;
        }
        if (blockReplaceOverlay != null && blockReplaceOverlay.parent() != null) {
            closeBlockReplaceModal();
            return true;
        }
        if (nbtEditorOverlay != null && nbtEditorOverlay.parent() != null) {
            closeNbtEditorModal();
            return true;
        }
        if (colorPickerOverlay != null && colorPickerOverlay.parent() != null) {
            closeColorPickerModal();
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