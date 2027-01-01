package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiWindowManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiRightPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.CommandAssist;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Routes screen/overlay opening, palette command execution, and semantic control text/visibility queries.
 */
final class EditorScreenRouter {

    interface Host {
        BuildPaliEditorScreen screen();
        int width();
        int height();
        void setLeftCollapsed(boolean collapsed);
        void revealActivityPanel();
        boolean activityPanelVisible();
        boolean blockVisible(BlockId block);
        EditorActivityDockController activityDock();
        ImGuiLayoutState layoutState();
        ImGuiLayoutState.LayoutFrame lastLayout();
        ImGuiWindowManager windowManager();
        ImGuiOverlayPanels overlayPanels();
        ImGuiRightPanels rightPanels();
        EditorWorkspaceLayout workspaceLayout();
        Set<String> visibleControlIds();
        Map<String, String> controlTexts();
        String settingsCategory();
        MinecraftClient client();
    }

    private final ImString paletteSearch = new ImString("", 256);
    private final ImString materialInput = new ImString("", 256);
    private EditorScreenId activeSectionPopupTarget = EditorScreenId.OPERATIONS;
    private boolean sectionOpenAsPopup = false;
    private String lastCommandHint = "";
    private String lastCommandError = "";
    private boolean paletteFocusPending = false;
    private int paletteInputEpoch = 0;
    private int paletteSelectedIdx = 0;

    ImString paletteSearch() { return paletteSearch; }
    int paletteInputEpoch() { return paletteInputEpoch; }
    int paletteSelectedIdx() { return paletteSelectedIdx; }
    EditorScreenId activeSectionPopupTarget() { return activeSectionPopupTarget; }
    boolean sectionOpenAsPopup() { return sectionOpenAsPopup; }
    void setSectionOpenAsPopup(boolean popup) { this.sectionOpenAsPopup = popup; }

    boolean consumePaletteFocusPending() {
        if (!paletteFocusPending) return false;
        paletteFocusPending = false;
        return true;
    }

    void recordCommandAssist(String error, String hint) {
        this.lastCommandError = error;
        this.lastCommandHint = hint;
    }

    void applyPaletteCompletion(String completedText, Host host) {
        paletteSearch.set(completedText);
        paletteInputEpoch++;
        paletteFocusPending = true;
        refreshCommandAssistState(host);
    }

    void openSection(EditorScreenId sectionId, Host host) {
        if (sectionId == EditorScreenId.MASK) {
            openScreen(EditorScreenId.MASK_BUILDER.id, host);
            return;
        }
        if (sectionOpenAsPopup) {
            activeSectionPopupTarget = sectionId;
            host.windowManager().openPopup(EditorScreenId.SECTION_POPUP);
        } else {
            EditorState.get().setEntityWorkspace(false);
            if (sectionId == EditorScreenId.OPERATIONS) host.activityDock().setDockSection(sectionId);
            host.layoutState().setLeftCollapsed(false, host.width());
        }
    }

    void executePaletteEntry(PaletteEntry entry, Host host) {
        ImGuiWindowManager windowManager = host.windowManager();
        if (entry == null) {
            windowManager.closePopup();
            return;
        }
        String reqNode = ClientPermissionStore.requiredNodeForPaletteEntry(entry);
        if (!ClientPermissionStore.has(reqNode)) {
            ClientPermissionStore.notifyDenied(reqNode);
            windowManager.closePopup();
            return;
        }
        if (entry.id() != null && entry.id().startsWith("section:")) {
            windowManager.closePopup();
            openSection(EditorScreenId.OPERATIONS, host);
            return;
        }
        if (entry.run() != null) {
            windowManager.closePopup();
            entry.run().run();
            return;
        }
        if (entry.command() != null) {
            if (entry.command().endsWith(" ")) {
                setControlText("palette.input", entry.command(), host);
                return;
            }
            windowManager.closePopup();
            MainScreenCommandRouter.sendPaletteCommand(host.client(), entry.command());
        } else {
            windowManager.closePopup();
        }
    }

    boolean openScreen(String screenId, Host host) {
        ImGuiOverlayPanels overlayPanels = host.overlayPanels();
        ImGuiWindowManager windowManager = host.windowManager();
        if ("workspace_layout".equalsIgnoreCase(screenId)) {
            overlayPanels.editingWorkspace = true;
            return true;
        }
        if ("workspace.entities".equals(screenId)) {
            EditorState.get().setEntityWorkspace(true);
            host.setLeftCollapsed(false);
            return true;
        }
        if ("tutorial".equalsIgnoreCase(screenId)) {
            EditorTutorialManager.openPartList();
            return true;
        }
        if (screenId != null && (screenId.toLowerCase(Locale.ROOT).startsWith("tutorial.")
                || screenId.toLowerCase(Locale.ROOT).startsWith("tutorial:"))) {
            EditorTutorialManager.startPart(screenId.substring(9));
            return true;
        }
        EditorScreenId id = EditorScreenId.find(screenId);
        if (id == null) return false;
        switch (id.presentation) {
            case TOOL -> {
                QuickToolRegistry.toggle(id.id, EditorState.get());
                host.layoutState().setLeftCollapsed(false, host.width());
                return true;
            }
            case SECTION -> {
                openSection(id, host);
                return true;
            }
            case RIGHT_PANEL -> {
                if (id.rightGroup != null) host.activityDock().setActiveRightGroup(id.rightGroup);
                host.activityDock().setActiveRightPanel(id);
                host.revealActivityPanel();
                return true;
            }
            case POPUP -> {
                if (id == EditorScreenId.COMMAND_PALETTE) {
                    paletteFocusPending = true;
                    paletteInputEpoch++;
                } else if (id == EditorScreenId.PICKER) {
                    overlayPanels.setPickerModeBrush();
                }
                windowManager.openPopup(id);
                return true;
            }
            case MODAL -> {
                if (id == EditorScreenId.MASK_BUILDER) overlayPanels.openMaskBuilder("mask_builder.brush".equalsIgnoreCase(screenId));
                windowManager.openModal(id);
                return true;
            }
            case WINDOW -> {
                if (id == EditorScreenId.BLOCK_ENTITY_EDITOR) overlayPanels.openBlockEntity(ViewportRaycastManager.getCurrentHit());
                ImGuiLayoutState.LayoutFrame lastLayout = host.lastLayout();
                ImGuiLayoutState.Rect vp = lastLayout != null
                    ? lastLayout.viewport()
                    : new ImGuiLayoutState.Rect(0, 32, Math.max(160, host.width()), Math.max(120, host.height() - 56));
                windowManager.openWindowInViewport(id, vp.x(), vp.y(), vp.width(), vp.height());
                return true;
            }
        }
        return false;
    }

    void openPaletteWithCommand(String cmd, Host host) {
        paletteSearch.set(cmd == null ? "" : cmd);
        paletteFocusPending = true;
        paletteInputEpoch++;
        host.windowManager().openPopup(EditorScreenId.COMMAND_PALETTE);
    }

    boolean closeOverlay(String screenId, Host host) {
        if ("tutorial".equalsIgnoreCase(screenId)) {
            EditorTutorialManager.close();
            return true;
        }
        if (screenId == null) {
            EditorTutorialManager.close();
            host.windowManager().close(null);
            return true;
        }
        EditorScreenId id = EditorScreenId.find(screenId);
        if (id == null) return false;
        host.windowManager().close(id);
        return true;
    }

    boolean isScreenOpen(String screenId, Host host) {
        if ("tutorial".equalsIgnoreCase(screenId)) {
            return EditorTutorialManager.isOpen();
        }
        EditorScreenId id = EditorScreenId.find(screenId);
        if (id == null) return false;
        if (id.presentation == EditorScreenId.Presentation.RIGHT_PANEL) {
            BlockId detached = BlockId.forPanel(id);
            if (detached != null && host.workspaceLayout().placementOf(detached) != null) return host.blockVisible(detached);
            return host.activityPanelVisible() && host.activityDock().activeRightPanel() == id;
        }
        return host.windowManager().isOpen(id);
    }

    boolean setControlText(String controlId, String text, Host host) {
        if ("palette.input".equals(controlId)) {
            paletteSearch.set(text == null ? "" : text);
            paletteInputEpoch++;
            paletteFocusPending = true;
            host.controlTexts().put(controlId, paletteSearch.get());
            refreshCommandAssistState(host);
            return true;
        }
        ImGuiOverlayPanels overlayPanels = host.overlayPanels();
        if (overlayPanels.setReplaceText(controlId, text)) return true;
        if ("catalog.search".equals(controlId)) {
            overlayPanels.pattern.search().set(text == null ? "" : text);
            return true;
        }
        if ("pattern.share".equals(controlId)) {
            return text != null && overlayPanels.pattern.setShare(text);
        }
        if ("material.input".equals(controlId)) {
            materialInput.set(text == null ? "" : text);
            CurrentMaterial.set(materialInput.get());
            return true;
        }
        return false;
    }

    void refreshCommandAssistState(Host host) {
        String q = paletteSearch.get();
        if (q.startsWith("/")) {
            CommandAssist.Hint hint = CommandAssist.of(q);
            if (hint != null) {
                lastCommandError = hint.error() == null ? "" : hint.error();
                lastCommandHint = hint.next() + (hint.rest().isEmpty() ? "" : " " + hint.rest());
                host.controlTexts().put("palette.error", lastCommandError);
                host.controlTexts().put("palette.hint", lastCommandHint);
                if (!hint.choices().isEmpty()) {
                    host.visibleControlIds().add("palette.completion");
                }
            }
        } else {
            lastCommandError = "";
            lastCommandHint = "";
        }
    }

    String controlText(String controlId, Host host) {
        if ("palette.input".equals(controlId)) return paletteSearch.get();
        if ("palette.error".equals(controlId)) return lastCommandError;
        if ("palette.hint".equals(controlId)) return lastCommandHint;
        if ("settings.active_category".equals(controlId)) return host.settingsCategory();
        if (controlId != null && controlId.startsWith("entity.")) {
            return host.rightPanels().entities.shown(controlId.substring("entity.".length()));
        }
        String window = host.overlayPanels().valueShown(controlId);
        if (window != null) return window;
        return host.controlTexts().getOrDefault(controlId, "");
    }

    boolean isControlVisible(String controlId, Host host) {
        if (host.visibleControlIds().contains(controlId)) return true;
        if (controlId != null && controlId.startsWith("palette.row.")
                && host.windowManager().activePopup() == EditorScreenId.COMMAND_PALETTE) {
            String targetId = controlId.substring("palette.row.".length());
            List<PaletteEntry> hits = PaletteCatalog.search(PaletteCatalog.entries(host.screen()), paletteSearch.get(), null, 12);
            for (PaletteEntry e : hits) {
                if (e.id().equals(targetId)) return true;
            }
            return false;
        }
        if ("palette.completion".equals(controlId) && paletteSearch.get().startsWith("/")) {
            CommandAssist.Hint h = CommandAssist.of(paletteSearch.get());
            return h != null && !h.choices().isEmpty();
        }
        return false;
    }
}
