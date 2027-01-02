package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import java.util.Map;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutKind;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiContextManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiEntityPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiLayoutBoard;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiPatternBar;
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
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;

import java.util.List;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders workspace blocks (actions, shortcuts, material bar, tool launcher) and the viewport selection bar.
 * <p>Parts: block dispatch · workspace action tiles and viewport selection bar · pinned material bar · user shortcuts
 * and tool catalog dispatch
 */
final class WorkspaceBlockWidgets {

    private static final List<BlockId> VIEWPORT_ACTIONS = List.of(BlockId.FILL, BlockId.REPLACE, BlockId.HOLLOW,
        BlockId.WALLS, BlockId.CUT, BlockId.COPY, BlockId.PASTE, BlockId.CLEAR_SELECTION);

    interface Host {
        boolean blockVisible(BlockId block);
        boolean isScreenOpen(String screenId);
        boolean openScreen(String screenId);
        boolean invokeAction(String actionId);
        void openSection(EditorScreenId sectionId);
        void drawActivityPanel(EditorState st, boolean horizontal);
        void drawPanelComponent(EditorScreenId panel, EditorState st);
        void saveWorkspaceLayout();
        void setLastViewportSelectionBarRect(float[] rect);
        EditorWorkspaceLayout workspaceLayout();
        ImGuiLayoutBoard layoutBoard();
        boolean editingWorkspace();
        ImGuiToolsetLauncher toolsetLauncher();
        ImGuiToolOptionsPanel toolOptionsPanel();
        Set<String> visibleControlIds();

        Map<String, String> controlTexts();
        MinecraftClient client();
    }

    private final ImString shortcutLabelInput = new ImString("", 48);
    private final ImString shortcutCmdInput = new ImString("/bp ", 128);

    void renderBlock(BlockId id, float availW, boolean horizontal, EditorState st, Host host) {
        ImGuiLayoutBoard layoutBoard = host.layoutBoard();
        boolean measure = layoutBoard != null && host.editingWorkspace();
        if (measure) ImGui.beginGroup();
        switch (id) {
            case SELECTION_ACTIONS, GLOBAL_ACTIONS -> {
                float rowEnd = ImGui.getCursorScreenPos().x + availW;
                boolean first = true;
                for (BlockId action : BlockId.values()) {
                    if (action.parent != id || host.workspaceLayout().placementOf(action) != null) continue;
                    if (!first && (horizontal || ImGui.getItemRectMax().x + 27f <= rowEnd)) ImGui.sameLine(0, 4f);
                    drawWorkspaceAction(action, horizontal ? 20f : 24f, st, host);
                    first = false;
                }
            }
            case ACTIVITY_PANEL -> host.drawActivityPanel(st, horizontal);
            case MATERIAL_BAR -> drawPinnedMaterialSlot(availW, horizontal, host);
            case CATEGORIES -> host.toolsetLauncher().draw(host.workspaceLayout(), availW, horizontal, st,
                host.visibleControlIds(), (item, state) -> executeToolCatalogItem(item, state, host),
                host::saveWorkspaceLayout);
            case SHORTCUTS -> drawDynamicShortcutsBlock(availW, horizontal, st, host);
            case TOOL_OPTIONS -> host.toolOptionsPanel().drawActiveToolOptions(st, horizontal,
                host.visibleControlIds(), host::openScreen, host::invokeAction, host.controlTexts());
            default -> {
                if (id.panel == null) drawWorkspaceAction(id, horizontal ? 20f : 24f, st, host);
                else if (!horizontal) host.drawPanelComponent(id.panel, st);
                else {
                    if (smallButton(tr(id.langKey))) ImGui.openPopup(id.name());
                    if (ImGuiFit.beginPopup(id.name())) {
                        host.drawPanelComponent(id.panel, st);
                        ImGuiFit.endPopup();
                    }
                }
            }
        }
        if (measure) {
            ImGui.endGroup();
            layoutBoard.recordBlock(id);
        }
    }

    private static boolean onViewportBar(BlockId action, Host host) {
        return host.workspaceLayout().placementOf(action) == null && !host.blockVisible(action.parent);
    }

    private void drawWorkspaceAction(BlockId id, float size, EditorState st, Host host) {
        String permission = switch (id) {
            case COPY, CUT, PASTE, ROTATE, FLIP -> "buildpali.clipboard";
            case EXPAND, CLEAR_SELECTION -> "buildpali.selection";
            default -> "buildpali.edit";
        };
        String hint = switch (id) {
            case COPY -> "/bp clipboard copy" + ClipboardCommandHelper.copyOptions(false);
            case CUT -> "/bp clipboard cut" + ClipboardCommandHelper.copyOptions(true);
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

    void drawViewportSelectionBar(ImGuiLayoutState.Rect vp, EditorState st, Host host) {
        if (st == null) return;
        Entity selectedEntity = EntityGizmoController.getSelectedEntity();
        boolean hasBlockSelection = st.selectionPos1 != null && st.selectionPos2 != null;
        if (selectedEntity != null && (st.entityWorkspace || !hasBlockSelection)) {
            drawViewportEntityBar(vp, selectedEntity, st, host);
            return;
        }
        if (!hasBlockSelection) return;
        int count = 2;
        for (BlockId action : VIEWPORT_ACTIONS) if (onViewportBar(action, host)) count++;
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
            if (onViewportBar(BlockId.FILL, host)) {
                drawWorkspaceAction(BlockId.FILL, 18f, st, host);
                ImGui.sameLine(0, 2f);
            }
            if (ImGuiWidgets.iconTileLocked("##vp_air", GuiIconResources.icon16("air"), 18f,
                    tr("gui.panel.actions.air"), "/bp edit set air", false, editLocked, "buildpali.edit")) {
                if (editLocked) ClientPermissionStore.notifyDenied("buildpali.edit");
                else EditCommandHelper.sendSetCommand("air");
            }
            for (BlockId action : VIEWPORT_ACTIONS) {
                if (action == BlockId.FILL || !onViewportBar(action, host)) continue;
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

    private void drawViewportEntityBar(ImGuiLayoutState.Rect vp, Entity selected, EditorState st, Host host) {
        int count = EntityGizmoController.getSelected().size();
        int buttons = count == 1 ? 5 : 3;
        float barW = buttons * 20f + 10f;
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
        if (ImGui.begin("##BPVpEntBar", flags)) {
            ImGuiEntityPanels.drawActionBar(selected, st, count, 18f, 2f, host::openScreen);
        }
        ImGuiFit.end();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor();
    }

    private void drawPinnedMaterialSlot(float availW, boolean horizontal, Host host) {
        String mat = CurrentMaterial.get();
        ImGuiContextManager.ensureText(mat);
        host.visibleControlIds().add("material.bar");
        float barH = 18f;
        float patBtnW = horizontal ? 86f : Math.max(76f, availW - 21f);
        String editedMat = ImGuiPatternBar.drawEditable("##mat_bar", mat, patBtnW, barH);
        if (editedMat != null) {
            CurrentMaterial.set(editedMat);
        }
        ImGui.sameLine(0, 2f);
        if (iconTile("##mat_pat", GuiIconResources.icon16("palette"), barH,
            tr(EditorScreenId.PATTERN.langKey), null, host.isScreenOpen(EditorScreenId.PATTERN.id))) {
            host.openScreen(EditorScreenId.PATTERN.id);
        }
    }

    private void drawDynamicShortcutsBlock(float availW, boolean horizontal, EditorState st, Host host) {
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
                executeShortcut(sc, st, host);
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
            ImGui.setNextItemWidth(100f);
            ImGui.inputTextWithHint("##sc_lbl", tr("gui.layout.shortcut_label_hint"), shortcutLabelInput);
            ImGui.setNextItemWidth(140f);
            ImGui.inputTextWithHint("##sc_cmd", txt("/bp ..."), shortcutCmdInput);
            if (smallButton(tr("gui.common.add") + "##sc_add_confirm")) {
                String cmd = shortcutCmdInput.get().trim();
                if (!cmd.isEmpty()) {
                    String lbl = shortcutLabelInput.get().trim();
                    if (lbl.isEmpty()) lbl = cmd;
                    workspaceLayout.addShortcut(new ShortcutItem("cmd:" + cmd, lbl, ShortcutKind.COMMAND, cmd));
                    host.saveWorkspaceLayout();
                    shortcutLabelInput.set("");
                    shortcutCmdInput.set("/bp ");
                    ImGui.closeCurrentPopup();
                }
            }
            ImGuiFit.endPopup();
        }
    }

    private static void executeToolCatalogItem(ToolItem item, EditorState st, Host host) {
        if (item == null) return;
        switch (item.kind()) {
            case TOOL_ACTION -> host.invokeAction(item.target());
            case SECTION -> {
                EditorScreenId sid = EditorScreenId.find(item.target());
                if (sid != null) host.openSection(sid);
            }
            case PICKER -> host.openScreen(EditorScreenId.PICKER.id);
            default -> LeftToolCatalog.executeNonUi(item, st);
        }
    }

    private static void executeShortcut(ShortcutItem sc, EditorState st, Host host) {
        if (sc == null) return;
        switch (sc.kind()) {
            case TOOL -> {
                ToolItem ti = LeftToolCatalog.find(sc.target());
                if (ti != null) {
                    executeToolCatalogItem(ti, st, host);
                } else {
                    host.invokeAction(sc.target());
                }
            }
            case COMMAND -> MainScreenCommandRouter.sendPaletteCommand(host.client(), sc.target());
            case SCREEN -> host.openScreen(sc.target());
        }
    }
}
