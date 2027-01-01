package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import imgui.ImGui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders and persists the customizable Right Dock pinned quick bar for world time, weather, capabilities, and gamerules.
 */
final class ImGuiQuickBar {

    private static final List<String> QUICK_BAR_PRESET_IDS = List.of(
        "time", "weather", "noclip", "reach", "force_place", "grid_snap",
        "rule:keepInventory", "rule:doMobSpawning", "rule:doFireTick",
        "rule:doDaylightCycle", "rule:doWeatherCycle", "rule:buildpaliDoBlockGravity"
    );

    private int quickTimeIdx = 0;
    private int quickWeatherIdx = 0;

    private static List<String> parseItems(EditorState st) {
        String raw = st != null && st.rightQuickBarItems != null
            ? st.rightQuickBarItems
            : EditorSettingsState.DEFAULT_RIGHT_QUICK_BAR_ITEMS;
        LinkedHashSet<String> items = new LinkedHashSet<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) items.add(trimmed);
        }
        return new ArrayList<>(items);
    }

    private static void saveItems(EditorState st, List<String> items) {
        if (st == null) return;
        st.rightQuickBarItems = String.join(",", items);
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    private static boolean hasRule(EditorState st, String rule) {
        return parseItems(st).contains("rule:" + rule);
    }

    private static void toggleRule(EditorState st, String rule) {
        if (st == null) return;
        String id = "rule:" + rule;
        List<String> items = parseItems(st);
        if (items.contains(id)) items.remove(id);
        else items.add(id);
        saveItems(st, items);
    }

    static void drawRulePinContextMenu(EditorState st, String rule) {
        if (ImGuiFit.beginPopupContextItem("##ctx_qr_" + rule)) {
            boolean pinned = hasRule(st, rule);
            if (ImGui.menuItem(tr(pinned ? "gui.quickbar.unpin_from_bar" : "gui.quickbar.pin_to_bar"))) {
                toggleRule(st, rule);
            }
            ImGuiFit.endPopup();
        }
    }

    private static String itemLabel(String id) {
        return switch (id) {
            case "time" -> tr("gui.quickbar.time");
            case "weather" -> tr("gui.quickbar.weather");
            case "noclip" -> tr("gui.cap.noclip");
            case "reach" -> tr("gui.cap.reach");
            case "force_place" -> tr("gui.cap.force_place");
            case "grid_snap" -> tr("gui.quickbar.grid_snap");
            default -> id.startsWith("rule:") ? ImGuiWorldPanel.ruleName(id.substring(5)) : id;
        };
    }

    void draw(EditorState st) {
        List<String> items = parseItems(st);
        float availW = Math.max(80f, ImGui.getContentRegionAvail().x);
        int cols = Math.max(4, (int) Math.floor((availW + 2f) / 20f));
        String removeId = null;

        for (int i = 0; i < items.size(); i++) {
            String id = items.get(i);
            if (i % cols != 0) ImGui.sameLine(0, 2f);
            String tipDetail = tr("gui.quickbar.unpin_hint");
            switch (id) {
                case "time" -> {
                    String[] times = {"1000", "6000", "13000"};
                    String[] timeKeys = {"gui.panel.world.sunrise", "gui.panel.world.noon", "gui.panel.world.midnight"};
                    if (iconTile("##qb_" + i + "_time", GuiIconResources.icon16("sun"), 18f,
                        tr("gui.quickbar.time") + ": " + tr(timeKeys[quickTimeIdx]),
                        "/time set " + times[(quickTimeIdx + 1) % times.length], false)) {
                        quickTimeIdx = (quickTimeIdx + 1) % times.length;
                        GuiEditorPackets.world("time", times[quickTimeIdx]);
                    }
                }
                case "weather" -> {
                    String[] weathers = {"clear", "rain", "thunder"};
                    String[] weatherKeys = {"gui.panel.world.clear", "gui.panel.world.rain", "gui.panel.world.thunder"};
                    if (iconTile("##qb_" + i + "_weather", GuiIconResources.icon16("droplet"), 18f,
                        tr("gui.quickbar.weather") + ": " + tr(weatherKeys[quickWeatherIdx]),
                        "/weather " + weathers[(quickWeatherIdx + 1) % weathers.length], false)) {
                        quickWeatherIdx = (quickWeatherIdx + 1) % weathers.length;
                        GuiEditorPackets.world("weather", weathers[quickWeatherIdx]);
                    }
                }
                case "noclip" -> {
                    if (iconTile("##qb_" + i + "_noclip", GuiIconResources.icon16("wall_pass_arrow"), 18f,
                        tr("gui.cap.noclip"), tipDetail, CapabilityState.noClip)) {
                        CapabilityState.setNoClip(!CapabilityState.noClip);
                    }
                }
                case "reach" -> {
                    if (iconTile("##qb_" + i + "_reach", GuiIconResources.icon16("expand"), 18f,
                        tr("gui.cap.reach"), tipDetail, CapabilityState.infiniteReach)) {
                        CapabilityState.setInfiniteReach(!CapabilityState.infiniteReach);
                    }
                }
                case "force_place" -> {
                    if (iconTile("##qb_" + i + "_force", GuiIconResources.icon16("place"), 18f,
                        tr("gui.cap.force_place"), tipDetail, CapabilityState.forcePlace)) {
                        CapabilityState.forcePlace = !CapabilityState.forcePlace;
                    }
                }
                case "grid_snap" -> {
                    if (st != null && iconTile("##qb_" + i + "_snap", GuiIconResources.icon16("grid"), 18f,
                        tr("gui.quickbar.grid_snap"), tipDetail, st.selectedGridSnap > 0)) {
                        st.selectedGridSnap = st.selectedGridSnap > 0 ? 0 : 1;
                    }
                }
                default -> {
                    if (id.startsWith("rule:")) {
                        String rule = id.substring(5);
                        boolean on = Boolean.TRUE.equals(WorldRuleStore.on(rule));
                        if (iconTile("##qb_" + i + "_" + rule, GuiIconResources.icon16(ImGuiWorldPanel.quickRuleIcon(rule)), 18f,
                            ImGuiWorldPanel.ruleName(rule), tr(on ? "gui.common.on" : "gui.common.off") + " | " + tipDetail, on)) {
                            ImGuiWorldPanel.setBooleanRule(rule, !on);
                        }
                    }
                }
            }
            if (ImGuiFit.beginPopupContextItem("##qb_ctx_" + i)) {
                if (ImGui.menuItem(tr("gui.layout.unpin"))) {
                    removeId = id;
                }
                ImGuiFit.endPopup();
            }
        }
        if (removeId != null) {
            items.remove(removeId);
            saveItems(st, items);
        }

        if (items.size() % cols != 0) ImGui.sameLine(0, 2f);
        if (iconTile("##qb_add", GuiIconResources.icon16("plus"), 18f, tr("gui.quickbar.customize"), null, false)) {
            ImGui.openPopup("##BPQuickBarAddPopup");
        }
        if (ImGuiFit.beginPopup("##BPQuickBarAddPopup")) {
            for (String candidate : QUICK_BAR_PRESET_IDS) {
                boolean pinned = items.contains(candidate);
                if (ImGui.menuItem(txt((pinned ? "* " : "") + itemLabel(candidate)) + "##qba_" + candidate)) {
                    List<String> updated = new ArrayList<>(items);
                    if (pinned) updated.remove(candidate);
                    else updated.add(candidate);
                    saveItems(st, updated);
                }
            }
            ImGui.separator();
            if (ImGui.menuItem(tr("gui.quickbar.reset_defaults"))) {
                saveItems(st, Arrays.asList(EditorSettingsState.DEFAULT_RIGHT_QUICK_BAR_ITEMS.split(",")));
            }
            ImGuiFit.endPopup();
        }
    }
}
