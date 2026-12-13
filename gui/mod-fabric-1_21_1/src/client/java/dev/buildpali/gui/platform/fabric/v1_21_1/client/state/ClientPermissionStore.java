package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;

/**
 * Client-side cache of the connected server's BuildPali permission summary (§9.5), populated by
 * {@code permissions_summary} S2C packets on join, handshake, and live permission/config changes.
 */
public final class ClientPermissionStore {

    private static volatile Map<String, Boolean> permissions = Collections.emptyMap();
    private static volatile boolean received = false;
    private static volatile boolean landProtectionActive = false;
    private static volatile boolean singleplayerHost = false;

    private ClientPermissionStore() {}

    public static void set(Map<String, Boolean> map, boolean landProtection, boolean spHost) {
        permissions = map != null ? Map.copyOf(map) : Collections.emptyMap();
        landProtectionActive = landProtection;
        singleplayerHost = spHost;
        received = true;
    }

    public record Snapshot(Map<String, Boolean> permissions, boolean landProtection, boolean singleplayerHost, boolean received) {}

    public static Snapshot snapshot() {
        return new Snapshot(permissions, landProtectionActive, singleplayerHost, received);
    }

    public static void restore(Snapshot s) {
        if (s == null) {
            reset();
            return;
        }
        permissions = s.permissions() != null ? Map.copyOf(s.permissions()) : Collections.emptyMap();
        landProtectionActive = s.landProtection();
        singleplayerHost = s.singleplayerHost();
        received = s.received();
    }

    public static void reset() {
        permissions = Collections.emptyMap();
        landProtectionActive = false;
        singleplayerHost = false;
        received = false;
    }

    public static void request() {
        if (!received) {
            GuiEditorPackets.registryList("permissions");
        }
    }

    public static boolean has(String node) {
        if (node == null || node.isBlank()) return true;
        if (!received) return true;
        return Boolean.TRUE.equals(permissions.get(node));
    }

    public static boolean canOpenEditor() {
        return has("buildpali.editor");
    }

    public static boolean isLandProtectionActive() {
        return landProtectionActive;
    }

    public static boolean canApplyTutorialInWorld() {
        return singleplayerHost || landProtectionActive || has("buildpali.tutorial.apply");
    }

    public static void notifyDenied(String node) {
        String n = node == null || node.isBlank() ? "buildpali.edit" : node;
        ToastNotificationManager.getInstance().showToast(
            GuiText.tr("gui.permission.denied_feature", n).getString(),
            ToastNotificationManager.ToastType.WARNING);
    }

    public static String requiredNodeForCategory(LeftToolCatalog.Category cat) {
        if (cat == null) return null;
        return switch (cat) {
            case SELECT -> "buildpali.selection";
            case EDIT -> "buildpali.edit";
            case SHAPE -> "buildpali.shape";
            case SCULPT -> "buildpali.sculpt";
            case PAINT -> "buildpali.brush";
            case GEN -> "buildpali.generate";
        };
    }

    public static String requiredNodeForTool(LeftToolCatalog.ToolItem item) {
        if (item == null) return null;
        return switch (item.id()) {
            case "quick.tool.biome" -> "buildpali.generate";
            case "panel.world.mode.clent" -> "buildpali.brush";
            case "section.operations", "section.mask", "quick.tool.maze" -> "buildpali.edit"; // edit maze fills the selection
            default -> requiredNodeForCategory(item.category());
        };
    }

    public static String requiredNodeForScreen(EditorScreenId screen) {
        if (screen == null) return null;
        return switch (screen) {
            case SELECTION -> "buildpali.selection";
            case MASK, MASK_BUILDER, COLOR_FILTER, PROPERTY_FILTER, GRADIENT_BUILDER,
                 OPERATIONS, DEFORM_STUDIO, SCATTER_STUDIO, MULTI_GRADIENT,
                 OBJECT, ENTITY_EDITOR, BLOCK_ENTITY_EDITOR -> "buildpali.edit";
            case CLIPBOARD, CLIPBOARD_HISTORY -> "buildpali.clipboard";
            case IO, SCHEMATIC_BROWSER, EXPORT -> "buildpali.schematic";
            case HISTORY -> "buildpali.history";
            case AI -> "buildpali.ai";
            default -> null;
        };
    }

    public static String requiredNodeForPaletteEntry(PaletteEntry entry) {
        if (entry == null || entry.id() == null) return null;
        String id = entry.id();
        if (id.startsWith("tool:")) {
            String target = id.substring("tool:".length());
            LeftToolCatalog.ToolItem ti = LeftToolCatalog.find(target);
            if (ti != null) return requiredNodeForTool(ti);
            if ("sculpt".equals(target) || target.contains("sculpt")) return "buildpali.sculpt";
            if (target.contains("sel")) return "buildpali.selection";
            if (target.contains("shape")) return "buildpali.shape";
            if (target.contains("maze")) return "buildpali.edit"; // edit maze fills the selection
            if (target.contains("biome") || target.contains("tree") || target.contains("structure") || target.contains("text")) {
                return "buildpali.generate";
            }
            return "buildpali.brush";
        }
        if (id.startsWith("section:")) {
            return "buildpali.edit";
        }
        if (id.startsWith("screen:")) {
            EditorScreenId sid = EditorScreenId.find(id.substring("screen:".length()));
            return requiredNodeForScreen(sid);
        }
        String cmd = entry.command();
        if (cmd != null && cmd.startsWith("/bp ")) {
            String rest = cmd.substring(4).trim().toLowerCase(Locale.ROOT);
            int sp = rest.indexOf(' ');
            String root = sp > 0 ? rest.substring(0, sp) : rest;
            return switch (root) {
                case "selection", "s" -> "buildpali.selection";
                case "edit", "e" -> "buildpali.edit";
                case "shape" -> "buildpali.shape";
                case "generate", "g" -> "buildpali.generate";
                case "clipboard", "c" -> "buildpali.clipboard";
                case "schematic" -> "buildpali.schematic";
                case "brush", "b" -> "buildpali.brush";
                case "history", "h" -> "buildpali.history";
                case "ai" -> "buildpali.ai";
                case "system" -> {
                    if (rest.startsWith("system preset")) yield "buildpali.preset.manage";
                    if (rest.startsWith("system alias")) yield "buildpali.alias.manage";
                    yield null;
                }
                default -> null;
            };
        }
        return null;
    }
}
