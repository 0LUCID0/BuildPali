package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.common.ai.AiChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiProjectManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiRightPanels.WorldViewMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ControlDensity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.LayoutAudit.Target;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Every dock panel in each state it can be in (empty, filled, busy, failed, all options), for the layout audit to photograph. */
final class LayoutStates {

    private LayoutStates() {}

    private static final int LEFT = 170, RIGHT = 170, NARROWEST = 130;
    private static final ClientPermissionStore.Snapshot PERMISSIONS_WERE = ClientPermissionStore.snapshot();

    static List<Target> all() {
        List<Target> out = new ArrayList<>();
        boolean showAllWas = EditorState.get().alwaysShowAllOptions;
        ControlDensity densityWas = EditorState.get().controlDensity;
        int presetWas = EditorStyle.preset();
        List<AiChatMessage> chatWas = AiProjectManager.getInstance().getActiveSession() == null ? List.of()
            : List.copyOf(AiProjectManager.getInstance().getActiveSession().getMessages());

        right(out, "target-none", EditorScreenId.TARGET, scr -> { });
        right(out, "target-block", EditorScreenId.TARGET, scr -> aimDown());
        right(out, "target-block-all", EditorScreenId.TARGET, scr -> { aimDown(); EditorState.get().alwaysShowAllOptions = true; });
        right(out, "region-none", EditorScreenId.REGION_INFO, scr -> { });
        right(out, "region-selected", EditorScreenId.REGION_INFO, scr -> select());
        right(out, "entities", EditorScreenId.ENTITY_MANAGER, scr -> { });
        right(out, "entity-display", EditorScreenId.ENTITY_MANAGER, scr -> pick(true));
        right(out, "entity-display-all", EditorScreenId.ENTITY_MANAGER, scr -> { pick(true); EditorState.get().alwaysShowAllOptions = true; });
        right(out, "entity-stand", EditorScreenId.ENTITY_MANAGER, scr -> pick(false));
        right(out, "entities-several", EditorScreenId.ENTITY_MANAGER, scr -> { pick(false); EntityGizmoController.toggle(net.minecraft.client.MinecraftClient.getInstance().world.getEntityById(-901)); });
        right(out, "entity-text-all", EditorScreenId.ENTITY_MANAGER, scr -> { pickText(); EditorState.get().alwaysShowAllOptions = true; });
        left(out, "workspace-entities-text", scr -> { scr.openScreen("workspace.entities"); EditorState.get().displayContent = "BuildPali"; scr.invokeAction("entity.kind.text"); });
        left(out, "workspace-entities", scr -> { pick(true); scr.openScreen("workspace.entities"); });
        left(out, "workspace-entities-stand", scr -> { pick(false); scr.openScreen("workspace.entities"); scr.invokeAction("entity.kind.armor_stand"); });
        right(out, "io-empty", EditorScreenId.IO, scr -> { });
        right(out, "io-list", EditorScreenId.IO, scr -> {
            SchematicListStore.setEntries(blueprints());
            SchematicListStore.setSelected("castle/gatehouse_with_two_towers");
        });
        right(out, "clipboard-empty", EditorScreenId.CLIPBOARD, scr -> { });
        right(out, "clipboard-empty-selected", EditorScreenId.CLIPBOARD, scr -> select());
        right(out, "clipboard-filled", EditorScreenId.CLIPBOARD, scr -> ClipboardHistoryStore.set(
            List.of("12:01:22\t5\t4\t5\t96", "12:03:40\t64\t32\t64\t131072", "12:09:05\t512\t256\t512\t67108864"), 1, List.of(), -1));
        right(out, "clipboard-received", EditorScreenId.CLIPBOARD, scr -> ClipboardHistoryStore.set(
            List.of("12:01:22\t5\t4\t5\t96"), -1,
            List.of("12:09:05\t512\t256\t512\t67108864\tSixteenLetters16", "12:03:40\t5\t4\t5\t96\tAlex"), 0));
        left(out, "copy-options", scr -> { select(); EditorState.get().setEntityMode("decor"); });
        left(out, "copy-options-no-tool", scr -> { select(); EditorState.get().activeTool = ""; });
        left(out, "paste-options", scr -> { EditorState.get().activeTool = "paste_place"; EditorState.get().clipboardPreviewActive = true; });
        // the same at the narrowest dock
        left(out, "copy-options-narrow", scr -> { select(); EditorState.get().setEntityMode("decor"); scr.setLeftDockWidth(NARROWEST); });
        left(out, "paste-options-narrow", scr -> {
            EditorState.get().activeTool = "paste_place";
            EditorState.get().clipboardPreviewActive = true;
            scr.setLeftDockWidth(NARROWEST);
        });
        right(out, "clipboard-received-narrow", EditorScreenId.CLIPBOARD, scr -> {
            ClipboardHistoryStore.set(List.of("12:01:22\t64\t32\t64\t131072"), -1,
                List.of("12:09:05\t512\t256\t512\t67108864\tSixteenLetters16"), 0);
            scr.setRightDockWidth(NARROWEST);
        });
        left(out, "paste-options-empty", scr -> EditorState.get().activeTool = "paste_place");
        right(out, "history-empty", EditorScreenId.HISTORY, scr -> { });
        right(out, "history-filled", EditorScreenId.HISTORY, scr -> { history(); commands(); });
        right(out, "history-all", EditorScreenId.HISTORY, scr -> {
            history();
            commands();
            EditorState.get().alwaysShowAllOptions = true;
        });
        right(out, "world-slice", EditorScreenId.WORLD, scr -> world(scr, WorldViewMode.INTERACTIVE, null, false));
        right(out, "world-clock", EditorScreenId.WORLD, scr -> world(scr, WorldViewMode.INTERACTIVE, null, true));
        for (String detail : new String[]{"steve", "bed", "farm", "mobs", "server"}) {
            right(out, "world-detail-" + detail, EditorScreenId.WORLD, scr -> world(scr, WorldViewMode.INTERACTIVE, detail, false));
        }
        right(out, "world-icons", EditorScreenId.WORLD, scr -> world(scr, WorldViewMode.ICON, null, false));
        right(out, "world-list", EditorScreenId.WORLD, scr -> world(scr, WorldViewMode.LIST, null, false));
        right(out, "jobs-none", EditorScreenId.MONITORING, scr -> JobListStore.set(List.of(), 0, 2000));
        right(out, "jobs-running", EditorScreenId.MONITORING, scr -> JobListStore.set(List.of(
            "12\tedit set oak_planks\t43\t430000\t1000000\tfalse\t250000\t2300",
            "13\tgenerate mountain 128 noise(perlin,stone,andesite)\t7\t70000\t1000000\ttrue\t0\t-1"), 2, 4200,
            List.of("edit smooth 5\t2300\t9000")));
        chat(out, "ai-empty", List.of());
        chat(out, "ai-talk", List.of(AiChatMessage.user("Build a small oak house with a porch here"),
            AiChatMessage.assistant("I will clear the ground, put up the walls and add a roof with a porch facing south.",
                List.of("/bp edit walls oak_planks", "/bp edit set oak_stairs mask=air"))));
        chat(out, "ai-thinking", List.of(AiChatMessage.user("Make the roof steeper"), AiChatMessage.thinking(Text.translatable("gui.ai.chat.thinking").getString())));
        chat(out, "ai-error", List.of(AiChatMessage.user("Make the roof steeper"),
            AiChatMessage.assistantTurn("t", "[Orchestration Failed] Local LLM HTTP 404: {\"error\":\"model not found\"}", null, List.of(), false,
                null, null, null, 0, 0, true, false)));

        for (String all : new String[]{"", "-all"}) {
            boolean showAll = !all.isEmpty();
            left(out, "tool-none" + all, scr -> { EditorState.get().alwaysShowAllOptions = showAll; EditorState.get().activeTool = ""; });
            for (String tool : new String[]{"region_select", "magic_select", "freehand_select", "lasso_select", "ruler", "shape", "line",
                "path", "slope", "catenary", "gradient", "biome_paint", "clentaminator", "text_place", "tree_plant", "structure_place", "maze"}) {
                left(out, "tool-" + tool + all, scr -> {
                    EditorState.get().alwaysShowAllOptions = showAll;
                    EditorState.get().activeTool = tool;
                });
            }
            for (String[][] family : BrushToolLogic.BRUSH_GROUPS) {
                for (int i = 1; i < family.length; i++) {
                    String brush = family[i][0];
                    left(out, "brush-" + brush + all, scr -> {
                        EditorState.get().alwaysShowAllOptions = showAll;
                        EditorState.get().brushType = brush;
                        EditorState.get().activeTool = "left_brush";
                    });
                }
            }
        }
        left(out, "brush-scatter-narrow", scr -> {
            EditorState.get().alwaysShowAllOptions = true;
            EditorState.get().brushType = "scatter";
            EditorState.get().activeTool = "left_brush";
            scr.setLeftDockWidth(130);
        });
        for (ControlDensity density : ControlDensity.values()) {
            both(out, "density-" + density.name().toLowerCase(java.util.Locale.ROOT), scr -> EditorState.get().controlDensity = density);
        }
        for (int preset = 0; preset < EditorStyle.PRESET_KEYS.length; preset++) {
            int theme = preset;
            both(out, "theme-" + EditorStyle.PRESET_KEYS[preset], scr -> theme(theme));
        }
        for (String window : new String[]{"mask_builder.brush", "OPERATIONS", "deform", "scatter_studio", "entity_editor", "block_entity_editor"}) {
            both(out, "window-" + window, scr -> scr.openScreen(window));
        }
        material(out, "one", "oak_stairs[facing=east,half=top]");
        material(out, "one-plain", "stone");
        material(out, "mix", "weight(50,stone_bricks),weight(30,oak_stairs[facing=east]),weight(20,same())");
        material(out, "gradient", "gradient(y,deepslate,stone,calcite)");
        both(out, "docks-narrow", scr -> { scr.setLeftDockWidth(130); scr.setRightDockWidth(130); });
        both(out, "docks-wide", scr -> { scr.setLeftDockWidth(300); scr.setRightDockWidth(300); });
        both(out, "left-closed", scr -> scr.setLeftCollapsed(true));
        both(out, "right-closed", scr -> scr.setRightCollapsed(true));
        both(out, "docks-closed", scr -> { scr.setLeftCollapsed(true); scr.setRightCollapsed(true); });
        for (String page : ImGuiSettingsPanel.pageIds()) {
            out.add(new Target("S-" + page, scr -> {
                reset(scr);
                scr.openScreen(EditorScreenId.SETTINGS.id);
                scr.invokeAction("settings.cat." + page);
            }));
        }
        out.add(new Target("S-shortcut-sheet", scr -> {
            scr.closeOverlay(EditorScreenId.SETTINGS.id);
            scr.openScreen(EditorScreenId.KEYBIND_SHEET.id);
        }));
        pointedAt(out);
        locked(out);
        for (String folder : new String[]{"select", "sculpt", "terrain", "shape", "line", "biome", "edit_ops"}) {
            left(out, "folder-" + folder, scr -> scr.invokeAction("toolset.open_folder.folder:" + folder));
        }
        for (EditorScreenId.Presentation kind : new EditorScreenId.Presentation[]{EditorScreenId.Presentation.POPUP,
            EditorScreenId.Presentation.MODAL, EditorScreenId.Presentation.WINDOW}) {
            for (EditorScreenId s : EditorScreenId.byPresentation(kind)) {
                if (s != EditorScreenId.SETTINGS) both(out, "open-" + s.id, scr -> scr.openScreen(s.id));
            }
        }
        english(out);
        out.add(new Target("restore", scr -> {
            scr.closeOverlay(EditorScreenId.KEYBIND_SHEET.id);
            reset(scr);
            EditorState.get().alwaysShowAllOptions = showAllWas;
            EditorState.get().controlDensity = densityWas;
            theme(presetWas);
            say(chatWas);
        }));
        return out;
    }

    /** The mouse over one control of each kind; places are window pixels of the 1920x1080 photo. */
    private static void pointedAt(List<Target> out) {
        Object[][] places = {{"tool", 97, 171}, {"tool-in-hand", 138, 211}, {"slider", 160, 438}, {"top-bar", 1781, 18}, {"search", 960, 17},
            {"quick-row", 1680, 90}, {"panel-tab", 1693, 133}, {"rail", 1903, 151}, {"selection-bar", 915, 1023}, {"status-material", 1711, 1066}};
        for (Object[] place : places) {
            both(out, "hover-" + place[0], scr -> SelectionCases.moveCursor((int) place[1], (int) place[2]));
        }
    }

    /** What someone allowed to open the editor and nothing else sees. */
    private static void locked(List<Target> out) {
        both(out, "locked", scr -> onlyTheEditor());
        both(out, "locked-hover", scr -> { onlyTheEditor(); SelectionCases.moveCursor(97, 171); });
        for (EditorScreenId panel : new EditorScreenId[]{EditorScreenId.TARGET, EditorScreenId.IO, EditorScreenId.WORLD, EditorScreenId.AI}) {
            both(out, "locked-" + panel.id, scr -> { scr.openScreen(panel.id); onlyTheEditor(); });
        }
    }

    private static void onlyTheEditor() {
        ClientPermissionStore.set(Map.of("buildpali.editor", true), false, false);
    }

    /** The panels with the most text again in English, whose words are longer than the Korean ones. */
    private static void english(List<Target> out) {
        List<Target> again = List.copyOf(out);
        for (String name : new String[]{"R-region-none", "R-clipboard-filled", "R-history-all", "R-world-detail-bed", "R-world-list", "R-jobs-running",
            "L-tool-magic_select-all", "L-tool-biome_paint-all", "L-tool-maze-all", "L-brush-image-all", "L-brush-heightmap-all", "L-brush-scatter-narrow", "B-density-labels",
            "B-docks-narrow", "B-locked", "S-build", "S-camera", "S-keybinds", "S-theme", "S-layout", "S-ai", "S-perf"}) {
            for (Target t : again) {
                if (!t.name().equals(name)) continue;
                out.add(new Target("E-" + name, scr -> {
                    LayoutAudit.setLanguage(MinecraftClient.getInstance(), "en_us");
                    t.open().accept(scr);
                }));
            }
        }
    }

    /** Which part of the window a photo of this target needs. */
    private static void right(List<Target> out, String name, EditorScreenId panel, Consumer<EditorUiSurface> set) {
        out.add(new Target("R-" + name, scr -> {
            reset(scr);
            scr.openScreen(panel.id);
            set.accept(scr);
        }));
    }

    private static void left(List<Target> out, String name, Consumer<EditorUiSurface> set) {
        out.add(new Target("L-" + name, scr -> {
            reset(scr);
            set.accept(scr);
        }));
    }

    private static void both(List<Target> out, String name, Consumer<EditorUiSurface> set) {
        out.add(new Target("B-" + name, scr -> {
            reset(scr);
            select();
            history();
            scr.openScreen(EditorScreenId.HISTORY.id);
            EditorState.get().activeTool = "shape";
            set.accept(scr);
        }));
    }

    /** The material window on this material. */
    private static void material(List<Target> out, String name, String material) {
        both(out, "material-" + name, scr -> {
            CurrentMaterial.set(material);
            scr.openScreen(EditorScreenId.PATTERN.id);
        });
    }

    private static void chat(List<Target> out, String name, List<AiChatMessage> messages) {
        right(out, name, EditorScreenId.AI, scr -> say(messages));
    }

    /** Two entities only this client has, one of them picked. */
    private static void pick(boolean display) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc.world.getEntityById(-901) == null) {
            place(net.minecraft.entity.EntityType.BLOCK_DISPLAY.create(mc.world), -901, 2);
            place(net.minecraft.entity.EntityType.ARMOR_STAND.create(mc.world), -902, 5);
        }
        EntityGizmoController.select(mc.world.getEntityById(display ? -901 : -902));
    }

    private static void pickText() {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc.world.getEntityById(-903) == null) place(net.minecraft.entity.EntityType.TEXT_DISPLAY.create(mc.world), -903, 8);
        EntityGizmoController.select(mc.world.getEntityById(-903));
    }

    private static void place(net.minecraft.entity.Entity e, int id, int away) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        e.setId(id);
        e.refreshPositionAndAngles(mc.player.getX() + away, mc.player.getY(), mc.player.getZ(), 0f, 0f);
        mc.world.addEntity(e);
    }

    private static void reset(EditorUiSurface scr) {
        EntityGizmoController.clear();
        ClientPermissionStore.restore(PERMISSIONS_WERE);
        scr.invokeAction("toolset.close_folder");
        scr.invokeAction("section.close");
        scr.closeOverlay(null);
        SelectionCases.moveCursor(2, 2);
        EditorState st = EditorState.get();
        st.alwaysShowAllOptions = false;
        st.controlDensity = ControlDensity.ICONS;
        st.activeTool = "region_select";
        st.selectionPos1 = null;
        st.selectionPos2 = null;
        st.hasSelection = false;
        theme(EditorStyle.DARK);
        SchematicListStore.setEntries(List.of());
        ClipboardHistoryStore.set(List.of(), -1, List.of(), -1);
        st.setEntityMode("off");
        st.clipboardPreviewActive = false;
        HistoryListStore.set(List.of(), 0);
        JobListStore.set(List.of(), 0, 2000);
        GuiEditorPackets.clearCommandLog();
        ViewportRaycastManager.setTestRay(null, null);
        scr.setLeftCollapsed(false);
        scr.setRightCollapsed(false);
        scr.setLeftDockWidth(LEFT);
        scr.setRightDockWidth(RIGHT);
        world(scr, WorldViewMode.INTERACTIVE, null, false);
    }

    private static void theme(int preset) {
        if (EditorStyle.preset() == preset) return;
        EditorStyle.setPreset(preset);
        ImGuiThemeBridge.markDirty();
    }

    private static void world(EditorUiSurface scr, WorldViewMode mode, String detail, boolean clock) {
        if (scr instanceof BuildPaliEditorScreen editor) editor.rightPanels().world.showWorld(mode, detail, clock);
    }

    private static void aimDown() {
        var player = MinecraftClient.getInstance().player;
        if (player == null) return;
        ViewportRaycastManager.setTestRay(player.getEyePos(), new Vec3d(0, -1, 0));
    }

    private static void select() {
        EditorState st = EditorState.get();
        st.selectionPos1 = new BlockPos(-1200, 64, 3400);
        st.selectionPos2 = new BlockPos(-1137, 95, 3463);
        st.hasSelection = true;
    }

    private static void history() {
        HistoryListStore.set(List.of("edit set oak_planks (131,072)", "generate mountain 128 noise(perlin,stone,andesite) (1,204,331)",
            "clipboard paste (96)", "edit replace #wool stone_bricks (12,040)"), 3);
    }

    private static void commands() {
        GuiEditorPackets.bpCommand("selection info");
        GuiEditorPackets.bpCommand("selection count minecraft:stone,minecraft:andesite,minecraft:diorite,minecraft:granite");
        GuiEditorPackets.bpCommand("history list");
    }

    private static List<String> blueprints() {
        List<String> out = new ArrayList<>(List.of("castle/gatehouse_with_two_towers 1.2MB", "house 12KB", "bridge 48KB"));
        for (int i = 1; i <= 40; i++) out.add("trees/oak_variant_" + i + " " + i + "KB");
        return out;
    }

    private static void say(List<AiChatMessage> messages) {
        var session = AiProjectManager.getInstance().getActiveSession();
        if (session != null) session.setMessages(new ArrayList<>(messages));
    }
}
