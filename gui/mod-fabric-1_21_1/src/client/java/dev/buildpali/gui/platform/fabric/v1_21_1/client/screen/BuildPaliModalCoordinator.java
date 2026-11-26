package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command.BuildPaliCommandPaletteModal;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.container.FlowLayout;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.KeybindingsSettingsPanel;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 모달 오버레이 생명주기 관리자 (BuildPaliModalCoordinator)
 * 환경설정 모달과 커맨드 팔레트를 직접 관리하고, 나머지 모달은 세 묶음의 코디네이터가 맡는다:
 * {@link #creative()} (창작 스튜디오), {@link #tools()} (도구 모달), {@link #dialogs()} (대화 상자).
 * 여기에는 여러 묶음에 걸친 일만 남긴다 — 전체 열림 여부, 활성 오버레이, ESC 닫기, 그리고 다른 모달을 먼저
 * 닫아야 하는 열기. 한 모달만의 열기/닫기는 해당 코디네이터를 바로 부른다.
 */
public class BuildPaliModalCoordinator {

    private final CreativeStudioModalCoordinator creative = new CreativeStudioModalCoordinator();
    private final ToolModalCoordinator tools = new ToolModalCoordinator();
    private final DialogModalCoordinator dialogs = new DialogModalCoordinator();

    /** Action Studio, Multi-Gradient, Mesh Deform, Scatter Studio, Entity Pose. */
    public CreativeStudioModalCoordinator creative() { return creative; }

    /** Radial menu, clipboard history, job monitor, colour picker, NBT editor, block replace, export. */
    public ToolModalCoordinator tools() { return tools; }

    /** Block pattern, decision, schematic browser, keybind cheat sheet. */
    public DialogModalCoordinator dialogs() { return dialogs; }

    private BuildPaliSettingsModal settingsModal;
    private FlowLayout settingsModalOverlay;
    private BuildPaliCommandPaletteModal commandPaletteModal;
    private FlowLayout commandPaletteOverlay;

    public void openSettingsModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent, int initialCategory) {
        openSettingsModal(mainScreen, rootComponent, initialCategory, null);
    }

    public void openSettingsModal(BuildPaliOwoMainScreen mainScreen, FlowLayout rootComponent, int initialCategory, String sectionFocus) {
        if (rootComponent == null) return;
        closeCommandPaletteModal();
        closeSettingsModal();

        settingsModal = new BuildPaliSettingsModal(mainScreen, this::closeSettingsModal, initialCategory, sectionFocus);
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
        Map<String, Boolean> open = AccordionSection.expandedByTitle();
        cleanupModalOverlay(settingsModalOverlay);
        settingsModalOverlay = settingsModal.buildModal();
        rootComponent.child(settingsModalOverlay);
        UIButtonStyler.apply(rootComponent);
        AccordionSection.restoreExpanded(open);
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

    /** The open command palette's backdrop, or null. */
    public FlowLayout getCommandPaletteOverlay() {
        return commandPaletteOverlay;
    }

    public boolean isCommandPaletteOpen() {
        return commandPaletteModal != null;
    }

    public FlowLayout getSettingsOverlay() { return settingsModalOverlay; }

    public FlowLayout getActiveModalOverlay() {
        if (commandPaletteOverlay != null) return commandPaletteOverlay;
        FlowLayout top = getActiveDimModalOverlay();
        if (top == settingsModalOverlay && settingsModal != null && settingsModal.hasOpenSubModal()) {
            return settingsModal.getActiveFocusScope();
        }
        return top;
    }

    /**
     * All currently attached modal overlays ordered bottom-to-top by their mount order in {@code rootComponent}.
     * Keeping the full stack ensures stacked modals are all excluded from the dimmed background FBO and
     * rendered sequentially in exact z-order without flipping child indices.
     */
    public List<FlowLayout> getActiveDimModalOverlays(FlowLayout rootComponent) {
        List<FlowLayout> active = new ArrayList<>();
        if (commandPaletteOverlay != null && commandPaletteOverlay.parent() != null) active.add(commandPaletteOverlay);
        creative.collectActiveOverlays(active);
        tools.collectActiveOverlays(active);
        dialogs.collectActiveOverlays(active);
        if (settingsModalOverlay != null && settingsModalOverlay.parent() != null) active.add(settingsModalOverlay);
        if (active.size() > 1 && rootComponent != null) {
            List<?> children = rootComponent.children();
            active.sort(Comparator.comparingInt(children::indexOf));
        }
        return active;
    }

    /**
     * The topmost modal overlay still in the tree (or null). A modal that took its overlay
     * off itself (or was closed another way) could leave its field set, and drawing a detached overlay crashed
     * ("focusHandler is null", found by the layout audit opening and closing every modal in turn).
     */
    public FlowLayout getActiveDimModalOverlay() {
        FlowLayout root = null;
        for (FlowLayout candidate : new FlowLayout[]{commandPaletteOverlay, creative.getActiveOverlay(),
                tools.getActiveOverlay(), dialogs.getActiveOverlay(), settingsModalOverlay}) {
            if (candidate != null && candidate.parent() instanceof FlowLayout flow) {
                root = flow;
                break;
            }
        }
        List<FlowLayout> stack = getActiveDimModalOverlays(root);
        return stack.isEmpty() ? null : stack.get(stack.size() - 1);
    }

    public boolean isModalDimActive() {
        return (isCommandPaletteOpen() || creative.isAnyOpen() || tools.isAnyOpen() || dialogs.isAnyOpen() || isSettingsOpen())
            && getActiveDimModalOverlay() != null;
    }

    public void rebuildSettingsDetail() { if (settingsModal != null) settingsModal.rebuildDetail(); }

    public boolean isSettingsOpen() {
        return settingsModal != null;
    }

    /** The open settings modal, or null. */
    public BuildPaliSettingsModal getSettingsModal() {
        return settingsModal;
    }

    public boolean isAnyModalOpen() {
        return isCommandPaletteOpen()
                || isSettingsOpen()
                || creative.isAnyOpen() || tools.isAnyOpen() || dialogs.isAnyOpen();
    }

    /** A key for the open palette: true when it used it (arrows, Tab, Enter, Esc). */
    public boolean commandPaletteKey(int keyCode) {
        return commandPaletteModal != null && commandPaletteModal.handleKey(keyCode);
    }

    public void runCommandPaletteQuery() {
        if (commandPaletteModal != null) {
            commandPaletteModal.runQuery();
        }
    }

    public boolean handleEscape(FlowLayout rootComponent) {
        if (isSettingsOpen() && KeybindingsSettingsPanel.isListening()) {
            KeybindingsSettingsPanel.handleRebindKey(GLFW.GLFW_KEY_ESCAPE, 0);
            return true;
        }
        List<FlowLayout> stack = getActiveDimModalOverlays(rootComponent);
        if (stack.isEmpty()) {
            return closeTransientModals();
        }
        FlowLayout top = stack.get(stack.size() - 1);
        if (top == settingsModalOverlay && settingsModal != null) {
            if (settingsModal.hasOpenSubModal()) {
                settingsModal.closeSubModal();
            } else {
                settingsModal.requestCloseModal();
            }
            return true;
        }
        if (top == dialogs.getDecisionModalOverlay()) {
            dialogs.cancelDecisionModal();
            return true;
        }
        if (top == dialogs.getPickerOverlay()) {
            dialogs.closePickerModal();
            return true;
        }
        if (top == commandPaletteOverlay) {
            closeCommandPaletteModal();
            return true;
        }
        return closeOverlayByRef(top);
    }

    private boolean closeOverlayByRef(FlowLayout target) {
        if (target == null) return false;
        if (target == commandPaletteOverlay) {
            closeCommandPaletteModal();
            return true;
        }
        if (target == settingsModalOverlay) {
            closeSettingsModal();
            return true;
        }
        return creative.closeOverlay(target) || tools.closeOverlay(target) || dialogs.closeOverlay(target);
    }

    public boolean closeTransientModals() {
        FlowLayout top = getActiveDimModalOverlay();
        if (top != null && closeOverlayByRef(top)) {
            return true;
        }
        if (dialogs.closeTransient() || creative.closeTransient() || tools.closeTransient()) {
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