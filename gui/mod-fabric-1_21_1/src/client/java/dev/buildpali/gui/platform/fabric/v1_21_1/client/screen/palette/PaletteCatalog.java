package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command.CommandCenterRouter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.RightActivity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.BrushPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.FeatureToolView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.ShapePanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.StructureToolView;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AliasListStore;
import java.util.HashSet;
import java.util.TreeSet;

/**
 * Everything the command palette can find, gathered when it opens: the operations and selection work (the sections
 * the tools dock used to fold, each now opening in its own small window), the tools, the panels, and every /bp command
 * from the command tree the client has (with its arguments' usage and the help page's description).
 */
public final class PaletteCatalog {

    private PaletteCatalog() {}

    /** The section titles that are selection work (the rest are operations). */
    private static final Set<String> SELECTION_SECTION_KEYS = Set.of("gui.work.selection", "gui.work.mask",
        "gui.panel.sel.filter", "gui.panel.prop_filter.header", "gui.panel.color.header");

    public static List<PaletteEntry> entries(BuildPaliOwoMainScreen screen) {
        List<PaletteEntry> out = new ArrayList<>();
        addSections(out, screen);
        addTools(out, screen);
        addPanels(out, screen);
        addCommands(out);
        addAliases(out);
        return out;
    }

    /**
     * The aliases the server says this player can run, with their usage (from AliasArgs on the server): choosing one puts
     * "/bp name " in the input, where each argument then gets its own suggestions.
     */
    private static void addAliases(List<PaletteEntry> out) {
        for (var a : AliasListStore.get()) {
            out.add(new PaletteEntry(PaletteEntry.Kind.COMMAND, "alias:" + a.name(), a.usage(), a.name() + " alias",
                Text.translatable("gui.palette.alias_owner", a.owner()).getString(), GuiIconResources.icon16("command"),
                "/bp " + a.name() + " ", null));
        }
    }

    // ── the sections (operations and selection work) ──

    private static void addSections(List<PaletteEntry> out, BuildPaliOwoMainScreen screen) {
        Set<String> selectionTitles = new HashSet<>();
        for (String k : SELECTION_SECTION_KEYS) selectionTitles.add(Text.translatable(k).getString());
        for (String title : sectionTitles(screen)) {
            boolean selection = selectionTitles.contains(title);
            String stableKey = PanelIcons.sectionKeyForTitle(title);
            String entryId = "section:" + (stableKey != null ? stableKey : title);
            out.add(new PaletteEntry(selection ? PaletteEntry.Kind.SELECTION : PaletteEntry.Kind.OPERATION, entryId, title,
                "", Text.translatable("gui.palette.opens_window").getString(),
                sectionIcon(title, selection), null,
                () -> openSectionOrDock(screen, title)));
        }
    }

    private static void openSectionOrDock(BuildPaliOwoMainScreen screen, String title) {
        if (screen == null) return;
        if (!LeftToolPanelView.isCompactScreen(screen)) {
            if (Text.translatable("gui.work.selection").getString().equals(title)) {
                LeftToolGlobalActionsView.activateSelectionTool(screen);
                return;
            }
            DockablePanel.PanelType dockPanel = dockPanelForSectionTitle(title);
            if (dockPanel != null) {
                screen.activateRightPanel(dockPanel);
                return;
            }
        }
        screen.modals().openSection(title);
    }

    private static DockablePanel.PanelType dockPanelForSectionTitle(String title) {
        if (Text.translatable("gui.work.fill").getString().equals(title)) return DockablePanel.PanelType.OPERATIONS;
        if (Text.translatable("gui.work.mask").getString().equals(title)) return DockablePanel.PanelType.MASK;
        if (Text.translatable("gui.panel.object.header").getString().equals(title)) return DockablePanel.PanelType.OBJECT;
        if (Text.translatable("gui.panel.color.header").getString().equals(title)) return DockablePanel.PanelType.COLOR_FILTER;
        if (Text.translatable("gui.panel.prop_filter.header").getString().equals(title)) return DockablePanel.PanelType.PROPERTY_FILTER;
        return null;
    }

    /** A section's own icon (PanelIcons), or its kind's when the map doesn't know it. */
    private static Identifier sectionIcon(String title, boolean selection) {
        Identifier own = PanelIcons.forSectionTitle(title);
        return own != null ? own : GuiIconResources.icon16(selection ? "marquee" : "fill");
    }

    /** The titles of the sections the selection work is made of, in order. */
    public static List<String> sectionTitles(BuildPaliOwoMainScreen screen) {
        FlowLayout built = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        LeftToolPanelView.buildWork(built, screen, () -> { });
        List<String> titles = new ArrayList<>();
        for (var c : built.children()) {
            if (c instanceof FlowLayout header && BPViewBuilder.SECTION_ID.equals(header.id()) && !header.children().isEmpty()
                    && header.children().get(0) instanceof LabelComponent label) {
                String t = label.text().getString();
                if (!titles.contains(t)) titles.add(t);
            }
        }
        return titles;
    }

    // ── the tools ──

    private record ToolDef(String id, String labelKey, String icon, BuildPaliOwoMainScreen.LeftToolMenu menu, Consumer<EditorState> arm) {}

    private static final List<ToolDef> TOOLS = List.of(
        new ToolDef("box_select", "gui.panel.tools.box.tip", "selection", BuildPaliOwoMainScreen.LeftToolMenu.SELECTION, EditorState::activateBoxSelectTool),
        new ToolDef("magic_select", "gui.panel.tools.magic.tip", "magic", BuildPaliOwoMainScreen.LeftToolMenu.SELECTION, EditorState::activateMagicSelectTool),
        new ToolDef("freehand_select", "gui.panel.tools.free.tip", "freehand", BuildPaliOwoMainScreen.LeftToolMenu.SELECTION, EditorState::activateFreehandSelectTool),
        new ToolDef("lasso_select", "gui.panel.quick.lasso", "lasso", BuildPaliOwoMainScreen.LeftToolMenu.SELECTION, EditorState::activateLassoTool),
        new ToolDef("ruler", "gui.panel.tools.ruler.tip", "ruler", BuildPaliOwoMainScreen.LeftToolMenu.SELECTION, EditorState::activateRulerTool),
        new ToolDef("eyedropper", "gui.tools.eyedropper.tip", "eyedropper", BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE, st -> st.activeTool = "eyedropper"),
        new ToolDef("click_replace", "gui.tools.click_replace.tip", "replace_one", BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE, st -> st.activeTool = "click_replace"),
        new ToolDef("brush", "gui.palette.tool.brush", "brush", BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT, st -> {
            if (!BrushPanelView.INTERACTIVE_BRUSHES.contains(st.brushType)) st.brushType = "sphere";
            BrushPanelView.armBrushPaint(st);
        }),
        new ToolDef("shape", "gui.panel.tools.shape.tip", "shape", BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP, st -> ShapePanelView.armShapeTool()),
        new ToolDef("feature", "gui.panel.tools.tree.tip", "flower", BuildPaliOwoMainScreen.LeftToolMenu.GENERATE, st -> FeatureToolView.arm()),
        new ToolDef("structure", "gui.panel.tools.structure.tip", "house", BuildPaliOwoMainScreen.LeftToolMenu.GENERATE, st -> StructureToolView.arm()),
        new ToolDef("text", "gui.panel.tools.text.tip", "text", BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP, EditorState::activateTextPlaceTool),
        new ToolDef("maze", "gui.panel.tools.maze.tip", "maze", BuildPaliOwoMainScreen.LeftToolMenu.GENERATE, EditorState::activateMazeTool),
        new ToolDef("line", "gui.panel.tools.line.tip", "line", BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE, EditorState::activateLineTool),
        new ToolDef("catenary", "gui.panel.tools.cat.tip", "catenary", BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE, EditorState::activateCatenaryTool),
        new ToolDef("path", "gui.panel.tools.path.tip", "path", BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP, EditorState::activatePathTool),
        new ToolDef("gradient", "gui.panel.tools.gradient.tip", "gradient", BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE, EditorState::activateGradientTool),
        new ToolDef("biome", "gui.panel.tools.biome.tip", "biome", BuildPaliOwoMainScreen.LeftToolMenu.BIOME, st -> st.activateBiomeTool(st.biomeToolId, false)),
        new ToolDef("clentaminator", "gui.panel.tools.clent.tip", "spray", BuildPaliOwoMainScreen.LeftToolMenu.CLENT, st -> st.activateClentaminator(null)));

    /** The 16px icons of the command palette's tools. */
    public static Set<String> toolIconNames() {
        Set<String> out = new TreeSet<>();
        for (ToolDef t : TOOLS) out.add(t.icon());
        return out;
    }

    private static void addTools(List<PaletteEntry> out, BuildPaliOwoMainScreen screen) {
        for (ToolDef t : TOOLS) {
            String full = Text.translatable(t.labelKey()).getString();
            int colon = full.indexOf(':');
            String label = colon > 0 ? full.substring(0, colon).trim() : full;
            String desc = colon > 0 ? full.substring(colon + 1).trim() : "";
            out.add(new PaletteEntry(PaletteEntry.Kind.TOOL, "tool:" + t.id(), label, t.id().replace('_', ' '), desc,
                GuiIconResources.icon16(t.icon()), null, () -> {
                    EditorState st = EditorState.get();
                    st.deactivateActiveTool();
                    st.builderTool = "";
                    t.arm().accept(st);
                    screen.activateLeftPanel(null);
                    screen.selectLeftToolMenu(t.menu());
                }));
        }
    }

    // ── the panels ──

    private static void addPanels(List<PaletteEntry> out, BuildPaliOwoMainScreen screen) {
        for (RightActivity act : RightActivity.values()) {
            for (DockablePanel.PanelType type : act.getPanelTypes()) {
                out.add(new PaletteEntry(PaletteEntry.Kind.PANEL, "panel:" + type.name(), type.getDisplayName(),
                    type.name().toLowerCase(Locale.ROOT).replace('_', ' '), Text.translatable(act.titleKey).getString(), PanelIcons.of(type), null,
                    () -> screen.activateRightPanel(type)));
            }
        }
        // the windows and the mode the palette used to have buttons for, which no panel or tool above opens
        String[][] extras = {{"panel:settings", "gui.palette.action.settings", "jump:settings", "settings"},
            {"tool:sculpt", "gui.palette.action.sculpt", "tool:sculpt", "sculpt"}};
        for (String[] x : extras) {
            String label = Text.translatable(x[1]).getString().replaceFirst("^[^\\p{L}\\p{N}]+", "");
            var route = CommandCenterRouter.route(x[2]);
            out.add(new PaletteEntry(x[0].startsWith("tool:") ? PaletteEntry.Kind.TOOL : PaletteEntry.Kind.PANEL, x[0], label,
                x[2].substring(x[2].indexOf(':') + 1), "", GuiIconResources.icon16(x[3]), null, () -> CommandCenterRouter.run(screen, route)));
        }
        // Workspace layout presets & vertical right-dock split
        for (var preset : dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState.WorkspacePreset.values()) {
            out.add(new PaletteEntry(
                PaletteEntry.Kind.PANEL,
                "workspace:" + preset.name().toLowerCase(Locale.ROOT),
                Text.translatable(preset.titleKey).getString(),
                "workspace preset layout " + preset.name().toLowerCase(Locale.ROOT),
                Text.translatable(preset.descKey).getString(),
                GuiIconResources.LAYERS,
                null,
                () -> dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliDockManager.applyWorkspacePreset(screen, preset)
            ));
        }
        out.add(new PaletteEntry(
            PaletteEntry.Kind.PANEL,
            "workspace:toggle_split",
            Text.translatable("gui.workspace.action.toggle_split").getString(),
            "workspace split dock right vertical",
            Text.translatable("gui.workspace.action.toggle_split.desc").getString(),
            GuiIconResources.LAYERS,
            null,
            () -> {
                if (screen == null) return;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState.get()
                        .toggleRightSplit(screen.getActiveRightPanelType(), screen.getActiveLeftPanelType());
                screen.refreshLayoutAndDocks();
            }
        ));
        out.add(new PaletteEntry(
            PaletteEntry.Kind.PANEL,
            "workspace:toggle_float",
            Text.translatable("gui.workspace.action.toggle_float").getString(),
            "workspace float detach undock panel window",
            Text.translatable("gui.workspace.action.toggle_float.desc").getString(),
            GuiIconResources.EXPAND,
            null,
            () -> {
                if (screen == null) return;
                var layout = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState.get();
                if (layout.isFloatingPanelOpen()) {
                    layout.setFloatingPanel(null);
                    screen.refreshLayoutAndDocks();
                } else {
                    screen.toggleFloatRightPanel(screen.getActiveRightPanelType());
                }
            }
        ));
    }

    // ── the commands ──

    private static void addCommands(List<PaletteEntry> out) {
        var handler = MinecraftClient.getInstance().getNetworkHandler();
        if (handler == null) return;
        CommandDispatcher<CommandSource> dispatcher = handler.getCommandDispatcher();
        CommandSource source = handler.getCommandSource();
        CommandNode<CommandSource> bp = dispatcher.getRoot().getChild("bp");
        if (bp == null) return;
        walk(dispatcher, source, bp, "bp", 1, out);
        out.sort(Comparator.comparing(PaletteEntry::label));
    }

    private static void walk(CommandDispatcher<CommandSource> dispatcher, CommandSource source, CommandNode<CommandSource> node,
                             String path, int depth, List<PaletteEntry> out) {
        boolean hasArgs = false;
        for (CommandNode<CommandSource> child : node.getChildren()) if (!(child instanceof LiteralCommandNode)) hasArgs = true;
        if (depth > 1 && (node.getCommand() != null || hasArgs)) {
            String[] usage = dispatcher.getAllUsage(node, source, true);
            String args = "";
            for (String u : usage) if (!u.isBlank() && (args.isEmpty() || u.length() < args.length())) args = u;
            out.add(new PaletteEntry(PaletteEntry.Kind.COMMAND, "cmd:" + path, "/" + path + (args.isEmpty() ? "" : " " + args), path,
                "", GuiIconResources.icon16("command"), "/" + path + " ", null));
        }
        if (depth >= 4) return;
        for (CommandNode<CommandSource> child : node.getChildren()) {
            if (child instanceof LiteralCommandNode<CommandSource> lit && child.canUse(source)) {
                walk(dispatcher, source, child, path + " " + lit.getLiteral(), depth + 1, out);
            }
        }
    }

    // ── searching ──

    /** The entries matching {@code query} (name, alias or description), best first: name starts, name has, the rest. */
    public static List<PaletteEntry> search(List<PaletteEntry> all, String query, PaletteEntry.Kind onlyKind, int limit) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<PaletteEntry> hits = new ArrayList<>();
        for (PaletteEntry e : all) {
            if (onlyKind != null && e.kind() != onlyKind) continue;
            if (q.isEmpty() || rank(e, q) < 3) hits.add(e);
        }
        hits.sort(Comparator.comparingInt((PaletteEntry e) -> q.isEmpty() ? 0 : rank(e, q)).thenComparing(e -> e.kind().ordinal()));
        return hits.size() > limit ? hits.subList(0, limit) : hits;
    }

    private static int rank(PaletteEntry e, String q) {
        String label = e.label().toLowerCase(Locale.ROOT);
        String bare = label.startsWith("/bp ") ? label.substring(4) : label;
        if (label.startsWith(q) || bare.startsWith(q)) return 0;
        if (label.contains(q)) return 1;
        if (e.alias().contains(q) || e.description().toLowerCase(Locale.ROOT).contains(q)) return 2;
        return 3;
    }

    /** Resolved recent entry from {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color.PaletteHistoryStore}. */
    public record RecentItem(PaletteEntry entry, String command) {}

    /** Resolves valid recent items up to {@code maxItems}, dropping stale/unresolved entries. */
    public static List<RecentItem> resolveRecent(List<String> rawRecent, List<PaletteEntry> entries, int maxItems) {
        if (rawRecent == null || rawRecent.isEmpty() || maxItems <= 0) {
            return List.of();
        }
        List<RecentItem> out = new ArrayList<>();
        for (String r : rawRecent) {
            if (out.size() >= maxItems) break;
            if (r == null || r.isBlank()) continue;
            if (r.startsWith("entry:")) {
                PaletteEntry e = byId(entries, r.substring(6));
                if (e == null) continue;
                out.add(new RecentItem(e, null));
            } else {
                String c = r.startsWith("/") ? r : "/" + r;
                out.add(new RecentItem(null, c));
            }
        }
        return out;
    }

    /** The entry with {@code id}, or null (falls back to matching section labels for legacy history IDs). */
    public static PaletteEntry byId(List<PaletteEntry> all, String id) {
        if (all == null || id == null) return null;
        for (PaletteEntry e : all) if (e.id().equals(id)) return e;
        if (id.startsWith("section:")) {
            String legacyTitle = id.substring("section:".length());
            for (PaletteEntry e : all) {
                if (e.id().startsWith("section:") && e.label().equals(legacyTitle)) {
                    return e;
                }
            }
        }
        return null;
    }

    static Identifier icon(String name) {
        return GuiIconResources.icon16(name);
    }
}
