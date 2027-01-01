package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel.PanelType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;

/**
 * One 16px icon per panel and per work section, so a list never shows two different things with one picture: the panel
 * dropdown, the command centre's panels and sections, the right activity bar (its group's main panel) and the radial
 * menu all take theirs from here. Before, 31 panels shared 11 icons (eight of them "tools"). A section that is a part of
 * a panel shares the panel's icon only where it is that panel's own (the colour filter's actions, the gradient's presets).
 */
public final class PanelIcons {

    private PanelIcons() {}

    // LinkedHashMap instead of EnumMap: avoids ArrayIndexOutOfBoundsException if PanelType grows across hotswaps.
    private static final Map<PanelType, Identifier> PANELS = new LinkedHashMap<>();
    /** Work sections by their header's lang key. */
    private static final Map<String, String> SECTIONS = new LinkedHashMap<>();

    static {
        put(PanelType.AI, "chat_hammer");
        put(PanelType.PROPERTIES, "target_ray");
        put(PanelType.BLOCK_STATE_INSPECTOR, "eye");
        put(PanelType.BLOCK_VIEWPORT_3D, "camera");
        put(PanelType.HISTORY, "history");
        put(PanelType.BLOCK_HISTORY, "record");
        put(PanelType.REGION_INFO, "region");
        put(PanelType.NBT_EDITOR, "code");
        put(PanelType.OBJECT, "move");
        put(PanelType.GENERATE, "place");          // the tool row's place group: the same thing
        put(PanelType.SELECTION, "selection");      // the tool row's select group
        put(PanelType.SHAPE, "shape");
        put(PanelType.OPERATIONS, "fill");
        put(PanelType.BRUSH, "brush");
        put(PanelType.CLIPBOARD, "copy");
        put(PanelType.TERRAIN, "mountain");             // the tool row's terrain group
        put(PanelType.IO, "folder");
        put(PanelType.WORLD, "sun");
        put(PanelType.BIOME, "biome");             // the biome tool
        put(PanelType.PATTERN, "palette");
        put(PanelType.MASK, "mask");               // a lock is a tool you may not use
        put(PanelType.GRADIENT_BUILDER, "gradient");
        put(PanelType.COLOR_FILTER, "filter_color");
        put(PanelType.PROPERTY_FILTER, "filter");
        put(PanelType.PALETTE_MANAGER, "stack");
        put(PanelType.CUSTOM_COLLECTION, "star");
        put(PanelType.ENTITY_MANAGER, "rule_mobs");
        put(PanelType.INVENTORY, "person");
        put(PanelType.CREATIVE, "blocks");
        put(PanelType.MONITORING, "monitoring");
        put(PanelType.SETTINGS, "settings");

        SECTIONS.put("gui.work.selection", "selection");
        SECTIONS.put("gui.work.mask", "mask");
        SECTIONS.put("gui.panel.sel.filter", "deselect");
        SECTIONS.put("gui.panel.prop_filter.header", "filter");
        SECTIONS.put("gui.panel.prop_filter.actions_header", "filter");       // the property filter's own actions
        SECTIONS.put("gui.panel.color.header", "filter_color");
        SECTIONS.put("gui.panel.color.actions_header", "filter_color");      // the colour filter's own actions
        SECTIONS.put("gui.panel.object.header", "move");
        SECTIONS.put("gui.panel.object.move_header", "extrude");
        SECTIONS.put("gui.panel.object.rot_flip_header", "rotate");
        SECTIONS.put("gui.panel.object.manage_header", "cut");
        SECTIONS.put("gui.panel.object.replace_header", "replace");
        SECTIONS.put("gui.panel.object.repeat_header", "play");
        SECTIONS.put("gui.panel.edit.structure_header", "frame");
        SECTIONS.put("gui.panel.edit.light_header", "light_bulb");
        SECTIONS.put("gui.panel.edit.terrain_header", "refresh");
        SECTIONS.put("gui.panel.edit.nature_header", "rule_growth");
        SECTIONS.put("gui.panel.edit.replace", "replace");                    // the same act as the object's replace
        SECTIONS.put("gui.panel.edit.distort", "deform");                     // the deform brush's act
        SECTIONS.put("gui.panel.edit.autoshade", "shade");
        SECTIONS.put("gui.panel.edit.shatter", "shatter");                    // the shatter brush's act
        SECTIONS.put("gui.panel.gen.header", "place");                        // the generate panel's own
        SECTIONS.put("gui.work.fill", "fill");                                // the operations panel's own
        SECTIONS.put("gui.work.palette_replace", "swap");
        SECTIONS.put("gui.panel.gradient.header", "gradient");                // the gradient panel's own
        SECTIONS.put("gui.panel.gradient.presets_header", "gradient");
        SECTIONS.put("gui.multi_gradient_modal.title", "gradient");
    }

    private static void put(PanelType type, String icon) {
        PANELS.put(type, GuiIconResources.icon16(icon));
    }

    /** The panel's icon ({@code help} for one this map doesn't know: the harness checks every type is in it). */
    public static Identifier of(PanelType type) {
        Identifier id = type == null ? null : PANELS.get(type);
        return id != null ? id : GuiIconResources.HELP;
    }

    /** The 16px icon name of a right-dock activity group, taken from its primary panel. */
    public static String forRightGroup(EditorScreenId.RightGroup group) {
        if (group == null) return "command";
        return switch (group) {
            case INSPECTOR -> forScreen(EditorScreenId.TARGET);
            case LIBRARY -> forScreen(EditorScreenId.IO);
            case WORLD_JOBS -> forScreen(EditorScreenId.WORLD);
            case AI -> forScreen(EditorScreenId.AI);
        };
    }

    /** The icons16 name of an editor screen: its panel's, or its own where no panel shows the same thing. */
    public static String forScreen(EditorScreenId screen) {
        if (screen == null) return "command";
        return switch (screen) {
            case TARGET -> nameOf(PanelType.PROPERTIES);
            case MASK_BUILDER -> nameOf(PanelType.MASK);
            case SCHEMATIC_BROWSER -> nameOf(PanelType.IO);
            case CLIPBOARD_HISTORY -> nameOf(PanelType.CLIPBOARD);
            case MULTI_GRADIENT -> nameOf(PanelType.GRADIENT_BUILDER);
            case EXPORT -> "export";
            case KEYBIND_SHEET -> "keyboard";
            case PICKER -> "search";
            case DEFORM_STUDIO -> "deform";
            case SCATTER_STUDIO -> "scatter";
            case ACTION_STUDIO -> "script";
            case ENTITY_EDITOR -> "pose_stand";
            case BLOCK_ENTITY_EDITOR -> "chest";
            default -> {
                for (PanelType t : PANELS.keySet()) if (t.name().equals(screen.name())) yield nameOf(t);
                yield "command";
            }
        };
    }

    private static String nameOf(PanelType type) {
        String path = of(type).getPath();
        return path.substring(path.lastIndexOf('/') + 1, path.length() - ".png".length());
    }

    /** Whether every panel type has its own icon here. For the harness. */
    public static boolean coversEveryPanel() {
        return PANELS.size() == PanelType.values().length;
    }

    /** Returns the stable lang key for the work section whose header reads {@code title} in the current language, or null. */
    public static String sectionKeyForTitle(String title) {
        if (title == null) return null;
        for (String key : SECTIONS.keySet()) {
            if (Text.translatable(key).getString().equals(title)) return key;
        }
        return null;
    }

    /** The icon of the work section whose header reads {@code title} in the current language, or null. */
    public static Identifier forSectionTitle(String title) {
        String key = sectionKeyForTitle(title);
        return key != null ? GuiIconResources.icon16(SECTIONS.get(key)) : null;
    }

    /** The sections' lang keys and icon names. For the harness. */
    public static Map<String, String> sections() {
        return Collections.unmodifiableMap(SECTIONS);
    }
}
