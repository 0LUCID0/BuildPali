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

    public FlowLayout getActiveDimModalOverlay() {
        if (settingsModalOverlay != null) return settingsModalOverlay;
        if (patternModalOverlay != null) return patternModalOverlay;
        return null;
    }

    public boolean isModalDimActive() {
        return isSettingsOpen() || isPatternModalOpen();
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

    public boolean isAnyModalOpen() {
        return isCommandPaletteOpen() || isSettingsOpen() || isPatternModalOpen();
    }

    public void runCommandPaletteQuery() {
        if (commandPaletteModal != null) {
            commandPaletteModal.runQuery();
        }
    }

    public boolean closeTransientModals() {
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