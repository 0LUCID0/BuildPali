package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.UpdateNotice;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;

import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders the editor top bar, classic/compact header menus, centered command center pill, and right-side actions.
 */
final class EditorTopBarRenderer {

    /** The five icons at the right end of the top bar. */
    private static final float HEADER_RIGHT_W = 5 * 18f + 4 * 2f + 3f;

    interface Host {
        boolean isLeftCollapsed();
        void setLeftCollapsed(boolean collapsed);
        boolean isRightCollapsed();
        void setRightCollapsed(boolean collapsed);
        void openScreen(String screenId);
        boolean isScreenOpen(String screenId);
        String keyHint(String action);
        void drawVersionNotice(UpdateNotice.Notice notice, float width);
        void drawSavedViewList();
        void requestGameMenu();
    }

    private enum HeaderMenu {
        FILE("gui.header.file"), EDIT("gui.header.edit"), SELECT("gui.header.select"), VIEW("gui.header.view");

        private final String key;
        HeaderMenu(String key) { this.key = key; }
        String label() { return tr(key); }
    }

    private EditorTopBarRenderer() {}

    static void draw(ImGuiLayoutState.Rect r, ImGuiLayoutState layoutState, Set<String> visibleControlIds, Host host) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TOOLBAR_BG)));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 3f, 3f);
        if (ImGui.begin("##BPTopBar", flags)) {
            visibleControlIds.add("header.toggle_left");
            if (iconTile("##tb_tl",
                GuiIconResources.icon16(layoutState.isLeftCollapsed() ? "chevrons_right" : "chevrons_left"), 18f,
                tr("gui.dock.toggle_left"), null, false)) {
                host.setLeftCollapsed(!host.isLeftCollapsed());
            }
            ImGui.sameLine(0, 2f);
            drawHeaderMenus(r.width(), host);
            ImGui.sameLine(0, 8f);
            visibleControlIds.add("header.undo");
            if (iconTile("##tb_undo", GuiIconResources.icon16("undo"), 18f,
                tr("gui.panel.actions.undo"), "/bp history undo", false)) {
                GuiEditorPackets.op("undo");
            }
            ImGui.sameLine(0, 2f);
            visibleControlIds.add("header.redo");
            if (iconTile("##tb_redo", GuiIconResources.icon16("redo"), 18f,
                tr("gui.panel.actions.redo"), "/bp history redo", false)) {
                GuiEditorPackets.op("redo");
            }

            // Centered Command Center pill (symmetric 3:3 groups left & right)
            UpdateNotice.Notice notice = UpdateNotice.current();
            float noticeW = notice == null ? 0f : ImGui.calcTextSize(tr("gui.version.new")).x + 10f + 8f;
            float reserved = Math.max(HEADER_RIGHT_W + noticeW + 8f, ImGui.getItemRectMaxX() + 8f - r.x());
            float searchW = Math.max(1f, Math.min(Math.min(260f, r.width() * 0.32f), r.width() - 2f * reserved));
            float searchX = Math.max(reserved, (r.width() - searchW) * 0.5f);
            ImGui.sameLine(searchX);
            ImVec2 sPos = ImGui.getCursorScreenPos();
            if (ImGui.invisibleButton("##tb_cmd_center", searchW, 18f)) {
                host.openScreen(EditorScreenId.COMMAND_PALETTE.id);
            }
            boolean sHov = ImGui.isItemHovered();
            ImDrawList dl = ImGui.getWindowDrawList();
            int pillBg = EditorStyle.get(sHov ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.ACTIVITY_BAR);
            dl.addRectFilled(sPos.x, sPos.y, sPos.x + searchW, sPos.y + 18f, ImGuiThemeBridge.abgr(pillBg), 3.0f);
            if (EditorStyle.outlined()) {
                dl.addRect(sPos.x, sPos.y, sPos.x + searchW, sPos.y + 18f,
                    ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.BORDER)), 3.0f);
            }
            ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("search"), sPos.x + 2f, sPos.y, 18f, 18f,
                EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
            float pillTextH = ImGui.getTextLineHeight();
            float pillTy = sPos.y + (float) Math.floor((18f - pillTextH) * 0.5f);
            String ctrlP = host.keyHint("command_palette");
            ImVec2 ctrlSz = ImGui.calcTextSize(ctrlP);
            float ctrlX = sPos.x + searchW - ctrlSz.x - 6f;
            // the words first, then the key; in a narrow window the hover text has what is left out
            String searchName = tr("gui.palette.search_short");
            float searchNameEnd = sPos.x + 21f + ImGui.calcTextSize(searchName).x;
            if (searchNameEnd <= sPos.x + searchW - 6f) {
                dl.addText(sPos.x + 21f, pillTy, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)), searchName);
            }
            if (sHov) ImGuiWidgets.tooltip(searchName, ctrlP);
            if (searchNameEnd + 8f <= ctrlX) dl.addText(ctrlX, pillTy, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)), ctrlP);

            float rightX = Math.max(searchX + searchW + 8f, r.width() - HEADER_RIGHT_W);
            if (notice != null && rightX - noticeW >= searchX + searchW + 8f) {
                ImGui.sameLine(rightX - noticeW);
                host.drawVersionNotice(notice, noticeW - 8f);
            }
            ImGui.sameLine(rightX);
            host.drawSavedViewList();
            ImGui.sameLine(0, 2f);
            if (iconTile("##tb_pattern", GuiIconResources.icon16("palette"), 18f,
                tr(EditorScreenId.PATTERN.langKey), null, host.isScreenOpen(EditorScreenId.PATTERN.id))) {
                host.openScreen(EditorScreenId.PATTERN.id);
            }
            ImGui.sameLine(0, 2f);
            if (iconTile("##tb_keys", GuiIconResources.icon16("help"), 18f,
                tr(EditorScreenId.KEYBIND_SHEET.langKey), host.keyHint("cheat_sheet"), host.isScreenOpen(EditorScreenId.KEYBIND_SHEET.id))) {
                host.openScreen(EditorScreenId.KEYBIND_SHEET.id);
            }
            ImGui.sameLine(0, 2f);
            if (iconTile("##tb_settings", GuiIconResources.icon16("settings"), 18f,
                tr("gui.menu.settings"), null, host.isScreenOpen(EditorScreenId.SETTINGS.id))) {
                host.openScreen(EditorScreenId.SETTINGS.id);
            }
            ImGui.sameLine(0, 2f);
            visibleControlIds.add("header.toggle_right");
            if (iconTile("##tb_tr",
                GuiIconResources.icon16(layoutState.isRightCollapsed() ? "chevrons_left" : "chevrons_right"), 18f,
                tr("gui.dock.toggle_right"), null, false)) {
                host.setRightCollapsed(!host.isRightCollapsed());
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    private static void drawHeaderMenus(float width, Host host) {
        boolean classic = EditorState.get().classicMenuBar;
        float labelsWidth = 0;
        for (HeaderMenu menu : HeaderMenu.values()) labelsWidth += ImGui.calcTextSize(menu.label()).x + 16f;
        if (classic && width >= 2 * (labelsWidth + 64f) + 88f) {
            for (HeaderMenu menu : HeaderMenu.values()) {
                if (menu.ordinal() > 0) ImGui.sameLine(0, 2f);
                if (ImGuiWidgets.smallButton(menu.label())) ImGui.openPopup(menu.name());
                if (ImGuiFit.beginPopup(menu.name())) {
                    drawHeaderActions(menu, host);
                    ImGuiFit.endPopup();
                }
            }
        } else {
            if (iconTile("##main_menu", GuiIconResources.icon16("list_view"), 18f,
                    tr("gui.header.main"), null, false)) ImGui.openPopup("##main_menu_popup");
            if (ImGuiFit.beginPopup("##main_menu_popup")) {
                for (HeaderMenu menu : HeaderMenu.values()) {
                    if (ImGui.beginMenu(menu.label())) {
                        drawHeaderActions(menu, host);
                        ImGui.endMenu();
                    }
                }
                ImGuiFit.endPopup();
            }
        }
    }

    private static void drawHeaderActions(HeaderMenu menu, Host host) {
        switch (menu) {
            case FILE -> {
                headerScreenItem(EditorScreenId.IO, host);
                headerScreenItem(EditorScreenId.SETTINGS, host);
                if (ImGui.menuItem(tr("menu.game"))) host.requestGameMenu();
            }
            case EDIT -> {
                if (ImGui.menuItem(tr("gui.panel.actions.undo"))) GuiEditorPackets.op("undo");
                if (ImGui.menuItem(tr("gui.panel.actions.redo"))) GuiEditorPackets.op("redo");
                headerScreenItem(EditorScreenId.PATTERN, host);
            }
            case SELECT -> {
                headerScreenItem(EditorScreenId.QUICK_SELECT, host);
                headerScreenItem(EditorScreenId.SELECTION, host);
            }
            case VIEW -> {
                if (ImGui.menuItem(tr("gui.dock.toggle_left"))) host.setLeftCollapsed(!host.isLeftCollapsed());
                if (ImGui.menuItem(tr("gui.dock.toggle_right"))) host.setRightCollapsed(!host.isRightCollapsed());
                if (ImGui.menuItem(tr("gui.layout.edit_workspace"))) host.openScreen("workspace_layout");
                headerScreenItem(EditorScreenId.COMMAND_PALETTE, host);
            }
        }
    }

    private static void headerScreenItem(EditorScreenId id, Host host) {
        if (ImGui.menuItem(tr(id.langKey))) host.openScreen(id.id);
    }
}
