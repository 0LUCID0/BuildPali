package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutKind;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiContextManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiLayoutBoard;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiToolOptionsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiToolsetLauncher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog.ToolItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImString;

import java.util.List;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders workspace action tiles, the viewport selection bar, the pinned material bar, and user shortcut tiles.
 */
final class WorkspaceBlockWidgets {

    interface Host {
        boolean onViewportBar(BlockId action);
        boolean isScreenOpen(String screenId);
        void openScreen(String screenId);
        void openSection(EditorScreenId sectionId);
        void saveWorkspaceLayout();
        void executeShortcut(ShortcutItem shortcut, EditorState st);
        void setLastViewportSelectionBarRect(float[] rect);
        EditorWorkspaceLayout workspaceLayout();
        ImGuiLayoutBoard layoutBoard();
        boolean editingWorkspace();
        ImGuiToolOptionsPanel toolOptionsPanel();
        Set<String> visibleControlIds();
        ImString shortcutLabelInput();
        ImString shortcutCmdInput();
    }

    private WorkspaceBlockWidgets() {}

    static void drawWorkspaceAction(BlockId id, float size, EditorState st, Host host) {
        String permission = switch (id) {
            case COPY, CUT, PASTE, ROTATE, FLIP -> "buildpali.clipboard";
            case EXPAND, CLEAR_SELECTION -> "buildpali.selection";
            default -> "buildpali.edit";
        };
        String hint = switch (id) {
            case COPY -> "/bp clipboard copy";
            case CUT -> "/bp clipboard cut";
            case PASTE -> "/bp clipboard paste";
            case CLEAR_SELECTION -> "/bp selection clear";
            case FILL -> "/bp edit set " + CurrentMaterial.get();
            case REPLACE -> "/bp edit replace";
            case HOLLOW -> "/bp edit hollow";
            case WALLS -> "/bp edit walls";
            case EXPAND -> "/bp selection expand";
            case ROTATE -> "/bp clipboard rotate 90";
            case FLIP -> "/bp clipboard flip";
            default -> null;
        };
        boolean needsSelection = id.parent == BlockId.SELECTION_ACTIONS || id == BlockId.COPY || id == BlockId.CUT;
        boolean unavailable = needsSelection && (st == null || st.selectionPos1 == null || st.selectionPos2 == null);
        boolean locked = !ClientPermissionStore.has(permission);
        if (unavailable) ImGui.beginDisabled();
        boolean clicked = ImGuiWidgets.iconTileLocked("##action_" + id.name(), GuiIconResources.icon16(id.icon),
            size, tr(id.langKey), hint, false, locked, permission);
        if (unavailable) ImGui.endDisabled();
        ImGuiLayoutBoard layoutBoard = host.layoutBoard();
        if (layoutBoard != null && host.editingWorkspace()) layoutBoard.recordBlock(id);
        if (!clicked || unavailable) return;
        if (locked) {
            ClientPermissionStore.notifyDenied(permission);
            return;
        }
        switch (id) {
            case FILL -> GuiEditorPackets.op("set", CurrentMaterial.get());
            case REPLACE -> host.openSection(EditorScreenId.OPERATIONS);
            case HOLLOW -> EditCommandHelper.sendHollowCommand(1);
            case WALLS -> EditCommandHelper.sendWallsCommand(CurrentMaterial.get());
            case EXPAND -> SelectionCommandHelper.sendExpandCommand(1);
            case CLEAR_SELECTION -> SelectionCommandHelper.sendClearSelectionCommand();
            case COPY -> ClipboardCommandHelper.sendCopyCommandWithTracking();
            case CUT -> ClipboardCommandHelper.sendCutCommand();
            case PASTE -> st.armPastePlacement();
            case ROTATE -> GuiEditorPackets.op("rotate", 90);
            case FLIP -> GuiEditorPackets.op("flip");
            case GLOBAL_MASK -> host.openScreen(EditorScreenId.MASK_BUILDER.id);
            default -> throw new IllegalArgumentException(id.name());
        }
    }

    static void drawViewportSelectionBar(ImGuiLayoutState.Rect vp, EditorState st, List<BlockId> viewportActions, Host host) {
        if (st == null || st.selectionPos1 == null || st.selectionPos2 == null) return;
        int count = 2;
        for (BlockId action : viewportActions) if (host.onViewportBar(action)) count++;
        float barW = count * 20f + 10f;
        if (vp.width() - 8f < barW) return;
        float barH = 26f;
        float bx = vp.x() + (vp.width() - barW) * 0.5f;
        float by = vp.y() + vp.height() - barH - 6f;
        host.setLastViewportSelectionBarRect(new float[]{bx, by, barW, barH});

        ImGui.setNextWindowPos(bx, by, ImGuiCond.Always);
        ImGui.setNextWindowSize(barW, barH, ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.POPUP_BG)));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 4f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 6f, 4f);
        if (ImGui.begin("##BPVpSelBar", flags)) {
            boolean editLocked = !ClientPermissionStore.has("buildpali.edit");
            if (host.onViewportBar(BlockId.FILL)) {
                drawWorkspaceAction(BlockId.FILL, 18f, st, host);
                ImGui.sameLine(0, 2f);
            }
            if (ImGuiWidgets.iconTileLocked("##vp_air", GuiIconResources.icon16("air"), 18f,
                    tr("gui.panel.actions.air"), "/bp edit set air", false, editLocked, "buildpali.edit")) {
                if (editLocked) ClientPermissionStore.notifyDenied("buildpali.edit");
                else EditCommandHelper.sendSetCommand("air");
            }
            for (BlockId action : viewportActions) {
                if (action == BlockId.FILL || !host.onViewportBar(action)) continue;
                ImGui.sameLine(0, 2f);
                drawWorkspaceAction(action, 18f, st, host);
            }
            ImGui.sameLine(0, 2f);
            if (ImGuiWidgets.iconTileLocked("##vp_more", GuiIconResources.icon16("list_view"), 18f,
                    tr("gui.sel.more"), null, false, editLocked, "buildpali.edit")) {
                if (editLocked) ClientPermissionStore.notifyDenied("buildpali.edit");
                else ImGui.openPopup("##vp_sel_more");
            }
            if (ImGuiFit.beginPopup("##vp_sel_more")) {
                host.toolOptionsPanel().drawSelectionMore(st);
                ImGuiFit.endPopup();
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor();
    }

    static void drawPinnedMaterialSlot(float availW, boolean horizontal, Host host) {
        String mat = CurrentMaterial.get();
        ImGuiContextManager.ensureText(mat);
        host.visibleControlIds().add("material.bar");
        float barH = 18f;
        float patBtnW = horizontal ? 86f : Math.max(76f, availW - 21f);
        String editedMat = ImGuiWidgets.editablePatternBar("##mat_bar", mat, patBtnW, barH);
        if (editedMat != null) {
            CurrentMaterial.set(editedMat);
        }
        ImGui.sameLine(0, 2f);
        if (iconTile("##mat_pat", GuiIconResources.icon16("palette"), barH,
            tr(EditorScreenId.PATTERN.langKey), null, host.isScreenOpen(EditorScreenId.PATTERN.id))) {
            host.openScreen(EditorScreenId.PATTERN.id);
        }
    }

    static void drawDynamicShortcutsBlock(float availW, boolean horizontal, EditorState st, Host host) {
        EditorWorkspaceLayout workspaceLayout = host.workspaceLayout();
        List<ShortcutItem> list = workspaceLayout.shortcuts();
        float tileSz = horizontal ? 18f : 19f;
        float gap = 2f;
        int perRow = horizontal ? Integer.MAX_VALUE : Math.max(4, (int) Math.floor((availW + gap) / (tileSz + gap)));
        for (int i = 0; i < list.size(); i++) {
            ShortcutItem sc = list.get(i);
            if (horizontal ? (i > 0) : (i % perRow != 0)) {
                ImGui.sameLine(0, gap);
            }
            ToolItem toolMatch = sc.kind() == ShortcutKind.TOOL ? LeftToolCatalog.find(sc.target()) : null;
            String icName = toolMatch != null ? toolMatch.iconName() : (sc.kind() == ShortcutKind.COMMAND ? "command" : "pin");
            if (iconTile("##sc_" + i, GuiIconResources.icon16(icName), tileSz,
                toolMatch != null ? ImGuiToolsetLauncher.toolTitle(toolMatch) : sc.label(),
                toolMatch != null ? toolMatch.commandHint() : sc.target(), toolMatch != null && LeftToolCatalog.isItemActive(toolMatch, st))) {
                host.executeShortcut(sc, st);
            }
            if (ImGuiFit.beginPopupContextItem("ctx_sc_" + i)) {
                if (ImGui.menuItem(tr("gui.layout.move_prev"))) {
                    workspaceLayout.moveShortcut(i, -1);
                    host.saveWorkspaceLayout();
                }
                if (ImGui.menuItem(tr("gui.layout.move_next"))) {
                    workspaceLayout.moveShortcut(i, 1);
                    host.saveWorkspaceLayout();
                }
                if (ImGui.menuItem(tr("gui.layout.unpin"))) {
                    workspaceLayout.removeShortcutByTarget(sc.target());
                    host.saveWorkspaceLayout();
                }
                ImGuiFit.endPopup();
            }
        }
        int totalCount = list.size();
        if (horizontal ? (totalCount > 0) : (totalCount % perRow != 0)) {
            ImGui.sameLine(0, gap);
        }
        if (iconTile("##sc_add_btn", GuiIconResources.icon16("plus"), tileSz,
            tr("gui.layout.add_shortcut"), null, false)) {
            ImGui.openPopup("##BPShortcutAddPopup");
        }
        if (ImGuiFit.beginPopup("##BPShortcutAddPopup")) {
            ImString labelInput = host.shortcutLabelInput();
            ImString cmdInput = host.shortcutCmdInput();
            ImGui.setNextItemWidth(100f);
            ImGui.inputTextWithHint("##sc_lbl", tr("gui.layout.shortcut_label_hint"), labelInput);
            ImGui.setNextItemWidth(140f);
            ImGui.inputTextWithHint("##sc_cmd", txt("/bp ..."), cmdInput);
            if (smallButton(tr("gui.common.add") + "##sc_add_confirm")) {
                String cmd = cmdInput.get().trim();
                if (!cmd.isEmpty()) {
                    String lbl = labelInput.get().trim();
                    if (lbl.isEmpty()) lbl = cmd;
                    workspaceLayout.addShortcut(new ShortcutItem("cmd:" + cmd, lbl, ShortcutKind.COMMAND, cmd));
                    host.saveWorkspaceLayout();
                    labelInput.set("");
                    cmdInput.set("/bp ");
                    ImGui.closeCurrentPopup();
                }
            }
            ImGuiFit.endPopup();
        }
    }
}
