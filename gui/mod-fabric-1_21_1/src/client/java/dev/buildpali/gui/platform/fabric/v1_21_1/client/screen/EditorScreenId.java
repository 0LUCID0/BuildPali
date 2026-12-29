package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Authoritative registry of editor screen, tool, section, panel, popup, modal, and window IDs
 * defined in {@code docs/spec/GUI_SCREEN_SPEC.md}.
 */
public enum EditorScreenId {

    // ── Left Quick Tools (12) ──
    QUICK_SELECT("quick.tool.select", "gui.tools.select", Presentation.TOOL, Stage.BASIC, null, "sel", "selection", "select", "region_select", "box", "cuboid"),
    QUICK_SHAPE("quick.tool.shape", "gui.tools.shape", Presentation.TOOL, Stage.BASIC, null, "shape", "shapes"),
    QUICK_LINE("quick.tool.line", "gui.tools.line", Presentation.TOOL, Stage.BASIC, null, "line", "curve", "path"),
    QUICK_SCULPT("quick.brush.sculpt", "gui.tools.brush.sculpt", Presentation.TOOL, Stage.BASIC, null, "sculpt", "brush", "erode", "erosion"),
    QUICK_TERRAIN("quick.brush.terrain", "gui.tools.brush.terrain", Presentation.TOOL, Stage.BASIC, null, "terrain", "trn"),
    QUICK_PAINT("quick.brush.paint", "gui.tools.brush.paint", Presentation.TOOL, Stage.BASIC, null, "paint"),
    QUICK_SCATTER("quick.brush.scatter", "gui.tools.brush.scatter", Presentation.TOOL, Stage.BASIC, null, "scatter"),
    QUICK_BIOME("quick.tool.biome", "gui.tools.biome", Presentation.TOOL, Stage.BASIC, null, "biome", "clent"),
    QUICK_TEXT("quick.tool.text", "gui.panel.tools.text", Presentation.TOOL, Stage.BASIC, null, "text"),
    QUICK_FEATURE("quick.tool.feature", "gui.panel.tools.tree", Presentation.TOOL, Stage.BASIC, null, "feature", "tree", "trees"),
    QUICK_STRUCTURE("quick.tool.structure", "gui.panel.tools.structure", Presentation.TOOL, Stage.BASIC, null, "structure", "structures"),
    QUICK_MAZE("quick.tool.maze", "gui.panel.tools.maze", Presentation.TOOL, Stage.BASIC, null, "maze"),

    // ── Left Selection Work Sections ──
    SELECTION("SELECTION", "gui.work.selection", Presentation.SECTION, Stage.BASIC, null, "selection_section", "multisel"),
    OPERATIONS("OPERATIONS", "gui.work.fill", Presentation.SECTION, Stage.BASIC, null, "ops", "operations", "fill", "block_replace"),
    MASK("MASK", "gui.work.mask", Presentation.SECTION, Stage.BASIC, null, "mask", "gmask"),
    OBJECT("OBJECT", "gui.panel.object.header", Presentation.SECTION, Stage.ADVANCED, null, "obj", "object"),
    GRADIENT_BUILDER("GRADIENT_BUILDER", "gui.panel.gradient.header", Presentation.SECTION, Stage.ADVANCED, null, "gradient", "grad"),
    COLOR_FILTER("COLOR_FILTER", "gui.panel.color.header", Presentation.SECTION, Stage.ADVANCED, null, "color", "colors"),
    PROPERTY_FILTER("PROPERTY_FILTER", "gui.panel.property_filter.header", Presentation.SECTION, Stage.ADVANCED, null, "propfilter"),

    // ── Right Activity Panels (4 activities, consolidated per spec §9.2) ──
    TARGET("TARGET", "gui.panel.properties.title", Presentation.RIGHT_PANEL, Stage.BASIC, RightGroup.INSPECTOR,
        "properties", "props", "prop", "block_state_inspector", "state", "blockstate", "block_viewport_3d", "inspect3d", "viewport3d", "nbt"),
    REGION_INFO("REGION_INFO", "gui.panel.region_info.title", Presentation.RIGHT_PANEL, Stage.BASIC, RightGroup.INSPECTOR,
        "region", "regioninfo"),
    ENTITY_MANAGER("ENTITY_MANAGER", "gui.panel.entity.title", Presentation.RIGHT_PANEL, Stage.ADVANCED, RightGroup.INSPECTOR,
        "entity", "entities", "entity_pose"),

    IO("IO", "gui.panel.io.title", Presentation.RIGHT_PANEL, Stage.BASIC, RightGroup.LIBRARY,
        "io", "schem", "schematic"),
    CLIPBOARD("CLIPBOARD", "gui.panel.clipboard.title", Presentation.RIGHT_PANEL, Stage.BASIC, RightGroup.LIBRARY,
        "clip", "clipboard"),
    HISTORY("HISTORY", "gui.panel.history.title", Presentation.RIGHT_PANEL, Stage.BASIC, RightGroup.LIBRARY,
        "hist", "history", "block_history", "blockhist"),

    WORLD("WORLD", "gui.panel.world.title", Presentation.RIGHT_PANEL, Stage.BASIC, RightGroup.WORLD_JOBS,
        "world"),
    MONITORING("MONITORING", "gui.panel.monitoring.title", Presentation.RIGHT_PANEL, Stage.BASIC, RightGroup.WORLD_JOBS,
        "jobs", "job", "task", "tasks", "monitoring", "job_monitor", "sys", "system"),

    AI("AI", "gui.panel.ai.title", Presentation.RIGHT_PANEL, Stage.BASIC, RightGroup.AI,
        "ai", "chat"),

    // ── Popups (no backdrop dim; outside click closes & consumes) ──
    COMMAND_PALETTE("command_palette", "gui.palette.title", Presentation.POPUP, Stage.BASIC, null, "cmd", "command", "palette_cmd"),
    PICKER("picker", "gui.picker.title", Presentation.POPUP, Stage.BASIC, null, "picker"),
    CLIPBOARD_HISTORY("clipboard_history", "gui.clipboard_history.title", Presentation.POPUP, Stage.ADVANCED, null, "cliphist"),
    SECTION_POPUP("section_popup", "gui.section.popup.title", Presentation.POPUP, Stage.BASIC, null, "section"),

    // ── Modals (dims viewport; blocks editor hotkeys) ──
    SETTINGS("settings", "gui.settings.title", Presentation.MODAL, Stage.BASIC, null, "set", "settings_modal", "preset"),
    MASK_BUILDER("mask_builder", "gui.mask_builder.title", Presentation.MODAL, Stage.ADVANCED, null, "mask_builder", "mask_builder.brush"),
    SCHEMATIC_BROWSER("schematic_browser", "gui.schematic_browser.title", Presentation.MODAL, Stage.BASIC, null, "schematic_browser", "schem_browser"),
    EXPORT("export", "gui.export.title", Presentation.MODAL, Stage.ADVANCED, null, "export"),
    DECISION("decision", "gui.decision.title", Presentation.MODAL, Stage.BASIC, null, "decision", "confirm"),

    // ── Non-Modal Windows (multiple concurrent, staggered in viewport, spec §9.3) ──
    PATTERN("pattern", "gui.pattern.title", Presentation.WINDOW, Stage.BASIC, null, "pat", "material", "palette", "inv", "inventory", "creative", "palette_manager", "custom_collection"),
    KEYBIND_SHEET("keybind_sheet", "gui.keybind_sheet.title", Presentation.WINDOW, Stage.BASIC, null, "keys", "keybinds", "help"),
    DEFORM_STUDIO("deform_studio", "gui.deform_studio.title", Presentation.WINDOW, Stage.ADVANCED, null, "deform"),
    SCATTER_STUDIO("scatter_studio", "gui.scatter_studio.title", Presentation.WINDOW, Stage.ADVANCED, null, "scatter_studio"),
    MULTI_GRADIENT("multi_gradient", "gui.multi_gradient.title", Presentation.WINDOW, Stage.ADVANCED, null, "multi_gradient"),
    ACTION_STUDIO("action_studio", "gui.action_studio.title", Presentation.WINDOW, Stage.ADVANCED, null, "macro", "action_studio"),
    ENTITY_EDITOR("entity_editor", "gui.entity_editor.title", Presentation.WINDOW, Stage.ADVANCED, null, "nbt_editor"),
    BLOCK_ENTITY_EDITOR("block_entity_editor", "gui.block_entity_editor.title", Presentation.WINDOW, Stage.ADVANCED, null, "block_entity_editor");

    public enum Presentation { TOOL, SECTION, RIGHT_PANEL, POPUP, MODAL, WINDOW }
    public enum Stage { BASIC, ADVANCED }

    public enum RightGroup {
        INSPECTOR("gui.activity.inspector"),
        LIBRARY("gui.activity.library"),
        WORLD_JOBS("gui.activity.world_jobs"),
        AI("gui.activity.ai");

        public final String langKey;

        RightGroup(String langKey) {
            this.langKey = langKey;
        }

        public EditorScreenId primaryPanel() {
            return switch (this) {
                case INSPECTOR -> EditorScreenId.TARGET;
                case LIBRARY -> EditorScreenId.IO;
                case WORLD_JOBS -> EditorScreenId.WORLD;
                case AI -> EditorScreenId.AI;
            };
        }
    }

    public final String id;
    public final String langKey;
    public final Presentation presentation;
    public final Stage stage;
    public final RightGroup rightGroup;
    private final String[] aliases;

    private static final Map<String, EditorScreenId> BY_KEY = new LinkedHashMap<>();

    static {
        for (EditorScreenId s : values()) {
            BY_KEY.put(s.id.toLowerCase(Locale.ROOT), s);
            BY_KEY.put(s.name().toLowerCase(Locale.ROOT), s);
            for (String alias : s.aliases) {
                BY_KEY.putIfAbsent(alias.toLowerCase(Locale.ROOT), s);
            }
        }
    }

    EditorScreenId(String id, String langKey, Presentation presentation, Stage stage, RightGroup rightGroup, String... aliases) {
        this.id = id;
        this.langKey = langKey;
        this.presentation = presentation;
        this.stage = stage;
        this.rightGroup = rightGroup;
        this.aliases = aliases;
    }

    /** Finds a screen entry by canonical ID, enum name, or legacy alias (case-insensitive). */
    public static EditorScreenId find(String idOrAlias) {
        if (idOrAlias == null || idOrAlias.isBlank()) return null;
        return BY_KEY.get(idOrAlias.trim().toLowerCase(Locale.ROOT));
    }

    public static List<EditorScreenId> byPresentation(Presentation p) {
        List<EditorScreenId> out = new ArrayList<>();
        for (EditorScreenId s : values()) {
            if (s.presentation == p) out.add(s);
        }
        return out;
    }

    public static List<EditorScreenId> byRightGroup(RightGroup g) {
        List<EditorScreenId> out = new ArrayList<>();
        for (EditorScreenId s : values()) {
            if (s.rightGroup == g) out.add(s);
        }
        return out;
    }
}
