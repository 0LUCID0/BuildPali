package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen.LeftToolMenu;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.MicroIconButton;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * The tools dock's picking: a strip of six tool groups down its left edge (select, transform, brush, place, line,
 * world), the tools of the group open beside it, and the 8 actions on the selection (undo ... deselect) that the
 * editor's header bar shows. A group picked arms the tool last used in it; picked again, it turns the tool off.
 */
public final class LeftToolGlobalActionsView {

    private LeftToolGlobalActionsView() {}

    /** One tool: its button id (the harness presses it), icon, name and tip keys, whether it is on, how it goes on and off. */
    record Tool(String id, String icon, String key, Predicate<EditorState> on, Consumer<Ctx> arm, Consumer<Ctx> off) {}

    record Group(String id, String icon, String key, List<Tool> tools) {}

    /** What arming a tool needs: the state and the screen (null in a test). */
    record Ctx(EditorState st, BuildPaliOwoMainScreen screen) {
        void menu(LeftToolMenu m) {
            if (screen != null) screen.selectLeftToolMenu(m);
        }
    }

    /** How far the tool row was scrolled, kept across the dock's rebuilds (it is built again on every pick). */
    private static double rowOffset;
    /** The tool that was on when the row was last built: a newly armed one is scrolled into view, once. */
    private static String lastShown;
    /** The group whose tools the row was last brought or paged to: its button shows pressed. */
    private static String shownGroup;

    private static Tool selectTool(String id, String icon, String key, String active, Consumer<EditorState> activate) {
        return new Tool("quick.tool." + id, icon, key, st -> active.equals(st.activeTool),
            c -> { activate.accept(c.st()); c.menu(LeftToolMenu.SELECTION); }, c -> c.st().deactivateActiveTool());
    }

    private static Tool simple(String id, String icon, String key, Predicate<EditorState> on, Consumer<EditorState> activate, LeftToolMenu menu) {
        return new Tool("quick.tool." + id, icon, key, on,
            c -> { c.st().deactivateActiveTool(); activate.accept(c.st()); c.menu(menu); }, c -> c.st().deactivateActiveTool());
    }

    /**
     * The groups, in the row's order. A brush or a shape is a tool of its own (no kind to pick in the options after it);
     * the brushes come in the picker's groups, each button showing the brush's item. What a tool places - a material, a
     * feature, a structure - is picked in its options, from lists too long for a row. A role two tools shared has one
     * button: the catenary and the path tools stand for the catenary and spline brushes, the sweep brush joins them.
     */
    /** Brushes whose role a tool in the row has already (they stay in the commands and the palette). */
    private static final java.util.Set<String> BRUSHES_LEFT_OUT = java.util.Set.of("catenary", "surfacespline", "sweep", "sphere", "cyl");

    /** The brush groups' icons, set before GROUPS is built (each stands for what its brushes do, not for one of them). */
    private static final java.util.Map<String, String> BRUSH_GROUP_ICON = java.util.Map.of(
        "form", "g_fill", "sculpt", "g_sculpt", "terrain", "world", "paint", "g_paint", "scatter", "g_scatter");

    static final List<Group> GROUPS = buildGroups();

    /** Every 16px icon the tool row draws: its groups' and their tools'. */
    public static java.util.Set<String> iconNames() {
        java.util.Set<String> out = new java.util.TreeSet<>();
        for (Group g : GROUPS) {
            out.add(g.icon());
            for (Tool t : g.tools()) out.add(t.icon());
        }
        return out;
    }

    /** What each icon in the tool row stands for: {"group" or "tool", id, lang key, icon}. For the harness. */
    public static List<String[]> iconUses() {
        List<String[]> out = new java.util.ArrayList<>();
        for (Group g : GROUPS) {
            out.add(new String[]{"group", g.id(), g.key(), g.icon()});
            for (Tool t : g.tools()) out.add(new String[]{"tool", t.id(), t.key(), t.icon()});
        }
        return out;
    }

    private static List<Group> buildGroups() {
        List<Group> out = new java.util.ArrayList<>();
        out.add(new Group("select", "g_select", "gui.tools.group.select", List.of(
            selectTool("box", "selection", "gui.panel.tools.box", "box_select", EditorState::activateBoxSelectTool),
            selectTool("magic", "magic", "gui.panel.tools.magic", "magic_select", EditorState::activateMagicSelectTool),
            // freehand paints the selection on (a brush's stroke); the lasso draws round it: two tools, two buttons
            new Tool("quick.tool.free", "t_freehand", "gui.panel.tools.free", st -> "freehand_select".equals(st.activeTool),
                c -> { c.st().activateFreehandSelectTool(); c.menu(LeftToolMenu.SELECTION); }, c -> c.st().deactivateActiveTool()),
            new Tool("quick.tool.lasso", "lasso", "gui.panel.quick.lasso", st -> "lasso_select".equals(st.activeTool),
                c -> { c.st().activateLassoTool(); c.menu(LeftToolMenu.SELECTION); }, c -> c.st().deactivateActiveTool()),
            selectTool("ruler", "ruler", "gui.panel.tools.ruler", "ruler", EditorState::activateRulerTool))));
        // one block at a time: its kind taken as the material, its kind replaced through the selection
        out.add(new Group("block", "g_block", "gui.tools.group.block", List.of(
            simple("eyedropper", "t_eyedropper", "gui.tools.eyedropper", st -> "eyedropper".equals(st.activeTool),
                st -> st.activeTool = "eyedropper", LeftToolMenu.EDIT_CORE),
            simple("click_replace", "t_replace_one", "gui.tools.click_replace", st -> "click_replace".equals(st.activeTool),
                st -> st.activeTool = "click_replace", LeftToolMenu.EDIT_CORE))));
        // moving and turning the selection's blocks is the viewport's: its gizmo's arrows, faces and rings, and their menu
        for (String[][] g : BrushPanelView.BRUSH_GROUPS) {
            List<Tool> brushes = new java.util.ArrayList<>();
            for (int i = 1; i < g.length; i++) if (!BRUSHES_LEFT_OUT.contains(g[i][0])) brushes.add(brush(g[i][0], g[i][1]));
            if (!brushes.isEmpty()) out.add(new Group("brush_" + g[0][0], BRUSH_GROUP_ICON.getOrDefault(g[0][0], "brush"),
                "gui.picker.brush.group." + g[0][0], brushes));
        }
        out.add(new Group("line", "g_line", "gui.tools.group.line", List.of(
            new Tool("quick.tool.line", "line", "gui.panel.tools.line", st -> "line".equals(st.activeTool),
                c -> { c.st().activateLineTool(); c.menu(LeftToolMenu.EDIT_CORE); }, c -> c.st().deactivateActiveTool()),
            new Tool("quick.tool.catenary", "t_catenary", "gui.panel.tools.cat", st -> "catenary".equals(st.activeTool),
                c -> { c.st().activateCatenaryTool(); c.menu(LeftToolMenu.EDIT_CORE); }, c -> c.st().deactivateActiveTool()),
            new Tool("quick.tool.path", "path", "gui.panel.tools.path", st -> "path".equals(st.activeTool),
                c -> { c.st().activatePathTool(); c.menu(LeftToolMenu.SHAPE_STAMP); }, c -> c.st().deactivateActiveTool()),
            new Tool("quick.tool.gradient", "t_gradient", "gui.panel.tools.gradient", st -> "gradient".equals(st.activeTool),
                c -> { c.st().activateGradientTool(); c.menu(LeftToolMenu.EDIT_CORE); }, c -> c.st().deactivateActiveTool()),
            brush("sweep", "string"))));
        List<Tool> shapes = new java.util.ArrayList<>();
        for (String t : ShapePanelView.SHAPE_TYPES) shapes.add(shape(t));
        out.add(new Group("shape", "g_shape", "gui.tools.group.shape", shapes));
        out.add(new Group("place", "g_place", "gui.tools.group.place", List.of(
            new Tool("quick.tool.feature", "t_feature", "gui.panel.tools.tree", FeatureToolView::isActive,
                c -> { FeatureToolView.arm(); c.menu(LeftToolMenu.GENERATE); }, c -> c.st().deactivateActiveTool()),
            new Tool("quick.tool.structure", "t_house", "gui.panel.tools.structure", StructureToolView::isActive,
                c -> { StructureToolView.arm(); c.menu(LeftToolMenu.GENERATE); }, c -> c.st().deactivateActiveTool()),
            simple("text", "text", "gui.panel.tools.text", st -> "text_place".equals(st.activeTool),
                EditorState::activateTextPlaceTool, LeftToolMenu.SHAPE_STAMP),
            simple("maze", "t_maze", "gui.panel.tools.maze", st -> "maze".equals(st.activeTool),
                EditorState::activateMazeTool, LeftToolMenu.GENERATE))));
        out.add(new Group("world", "g_world", "gui.tools.group.world", List.of(
            simple("biome", "t_biome", "gui.panel.tools.biome", st -> "biome_paint".equals(st.activeTool),
                st -> st.activateBiomeTool(st.biomeToolId, false), LeftToolMenu.BIOME),
            simple("clent", "spray", "gui.panel.tools.clent", st -> "clentaminator".equals(st.activeTool),
                st -> st.activateClentaminator(null), LeftToolMenu.CLENT))));
        return List.copyOf(out);
    }

    /** Each brush's own icon, drawn to show what it does (the picker keeps its items). */
    public static String brushIcon(String type) {
        return switch (type == null ? "" : type) {
            case "paint" -> "t_roller";
            case "replace" -> "t_roller_replace";
            case "draw" -> "t_pencil";
            case "sphere" -> "sphere";
            case "cyl" -> "cylinder";
            case "pattern", "fill", "fluid", "layer", "recursive", "script", "smooth", "raise", "lower", "flatten", "erosion",
                 "dilate", "melt", "roughen", "blend", "weld", "deform", "gravity", "snowsmooth", "shatter", "noise",
                 "heightmap", "image", "surface", "snow", "scatter", "splatter", "sweep", "catenary" -> "t_" + type;
            default -> "brush";
        };
    }

    /** One brush as a tool: on when the brush in hand is this one. */
    private static Tool brush(String type, String item) {
        return new Tool("quick.brush." + type, brushIcon(type), "gui.panel.brush.mode." + type,
            st -> "left_brush".equals(st.activeTool) && type.equals(st.brushType),
            c -> {
                BrushPanelView.pickBrush(type, null);
                c.menu(LeftToolMenu.BRUSH_SCULPT);
            },
            c -> { c.st().deactivateActiveTool(); GhostPreviewRenderer.invalidateCache(); });
    }

    /** A shape's own icon (the status bar shows the same one for the shape in hand). */
    public static String shapeIcon(String type) {
        return switch (ShapePanelView.bareShape(type)) {
            case "cuboid" -> "cube";
            case "sphere", "dome", "cylinder", "cone", "pyramid", "ellipsoid", "torus", "circle" -> ShapePanelView.bareShape(type);
            default -> "shape";
        };
    }

    /** One shape as a tool: the shape stamp with that shape, hollow or not as it was. */
    private static Tool shape(String type) {
        return new Tool("quick.shape." + type, shapeIcon(type), "gui.panel.shape." + type,
            st -> "shape".equals(st.activeTool) && type.equals(ShapePanelView.bareShape(st.shapePreviewType)),
            c -> {
                c.st().deactivateActiveTool();
                boolean hollow = c.st().shapePreviewType != null && c.st().shapePreviewType.startsWith("h")
                    && !c.st().shapePreviewType.equals("hollow");
                c.st().shapePreviewType = hollow ? "h" + type : type;
                ShapePanelView.armShapeTool();
                c.menu(LeftToolMenu.SHAPE_STAMP);
            },
            c -> c.st().deactivateShapeTool());
    }

    /** The group holding the button {@code toolId} ("quick.brush.smooth" -> "brush_sculpt"), or null. */
    public static String groupOf(String toolId) {
        for (Group g : GROUPS) for (Tool t : g.tools()) if (t.id().equals(toolId)) return g.id();
        return null;
    }

    private static java.lang.ref.WeakReference<ToolRow> lastRow = new java.lang.ref.WeakReference<>(null);

    /** The row scrolled so button {@code toolId} is wholly in view (the harness presses buttons it has not paged to). */
    public static void reveal(String toolId) {
        ToolRow row = lastRow.get();
        if (row == null) return;
        for (var c : row.child().children()) if (toolId.equals(c.id())) row.reveal(c);
    }

    /** The group whose button shows pressed (last brought or paged to), or null. */
    public static String shownGroup() {
        return shownGroup;
    }

    /** Whether the tool behind button {@code toolId} is on. */
    public static boolean isOn(String toolId) {
        for (Group g : GROUPS) for (Tool t : g.tools()) if (t.id().equals(toolId)) return t.on().test(EditorState.get());
        return false;
    }

    /** Every button id in the row, in order (the harness presses each). */
    public static List<String> toolIds() {
        List<String> ids = new java.util.ArrayList<>();
        for (Group g : GROUPS) for (Tool t : g.tools()) ids.add(t.id());
        return ids;
    }

    /** The counts the harness checks the dock against. */
    public static int groupCount() {
        return GROUPS.size();
    }

    public static int toolCount() {
        int n = 0;
        for (Group g : GROUPS) n += g.tools().size();
        return n;
    }

    /** The tool that is on, or null. */
    static Tool activeTool(EditorState st) {
        for (Group g : GROUPS) for (Tool t : g.tools()) if (t.on().test(st)) return t;
        return null;
    }

    /**
     * The tool picking: a row of the six groups, and under it every tool in one row scrolled sideways, a line between
     * the groups. A group pressed brings its tools to the row's start; the arrows page the row; the wheel stays with the
     * dock (a sideways row inside a scrolling dock would take the wheel from it).
     */
    public static void toolPicker(FlowLayout content, BuildPaliOwoMainScreen screen, Runnable onRebuild, EditorState st) {
        FlowLayout tools = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(28));
        tools.gap(2);
        tools.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);
        ToolRow row = new ToolRow(tools);
        lastRow = new java.lang.ref.WeakReference<>(row);
        Tool on = activeTool(st);
        Map<String, io.wispforest.owo.ui.core.Component> firstOf = new HashMap<>();
        io.wispforest.owo.ui.core.Component onButton = null;
        for (int gi = 0; gi < GROUPS.size(); gi++) {
            Group g = GROUPS.get(gi);
            if (gi > 0) {
                FlowLayout line = Containers.horizontalFlow(Sizing.fixed(1), Sizing.fixed(18));
                line.surface(io.wispforest.owo.ui.core.Surface.flat(0xFF3A3A44));
                line.margins(Insets.horizontal(2));
                tools.child(line);
            }
            for (Tool t : g.tools()) {
                boolean isOn = t == on;
                ButtonComponent b = iconButton(t.icon(), tip(t.key()), isOn, btn -> {
                    // the row draws only the buttons wholly in it: one cut by its edge is not there to press
                    if (!row.wholly(w(btn))) return;
                    rowOffset = row.offset();
                    shownGroup = g.id();
                    Ctx c = new Ctx(st, screen);
                    if (isOn) {
                        t.off().accept(c);
                        toWork(screen);
                    } else {
                        turnOffAll(c);
                        t.arm().accept(c);
                    }
                    if (onRebuild != null) onRebuild.run();
                });
                size(b, Sizing.fixed(22), Sizing.fixed(22));
                tools.child(w(b).id(t.id()));
                firstOf.putIfAbsent(g.id(), w(b));
                if (isOn) onButton = w(b);
            }
        }

        FlowLayout groups = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        groups.gap(2);
        groups.padding(Insets.of(2, 0, 1, 0));
        FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row1.gap(2);
        row1.horizontalAlignment(io.wispforest.owo.ui.core.HorizontalAlignment.CENTER);
        FlowLayout row2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row2.gap(2);
        row2.horizontalAlignment(io.wispforest.owo.ui.core.HorizontalAlignment.CENTER);
        Group onGroup = null;
        for (Group g : GROUPS) for (Tool t : g.tools()) if (t == on) onGroup = g;
        // pressed: the group last brought or paged to, else the one whose tool is on
        String pressed = shownGroup != null ? shownGroup : onGroup == null ? null : onGroup.id();
        int split = (GROUPS.size() + 1) / 2; // 6 in row 1, 5 in row 2
        for (int i = 0; i < GROUPS.size(); i++) {
            Group g = GROUPS.get(i);
            ButtonComponent b = iconButton(g.icon(), Text.translatable(g.key()).getString(), g.id().equals(pressed), btn -> {
                    row.bring(firstOf.get(g.id()));
                    rowOffset = row.offset();
                    shownGroup = g.id();
                    if (onRebuild != null) onRebuild.run();   // its button shows pressed
                });
            size(b, Sizing.fixed(18), Sizing.fixed(18));   // six in a row even in the narrowest 130px dock
            (i < split ? row1 : row2).child(w(b).id("tools.group." + g.id()));
        }
        groups.child(row1);
        groups.child(row2);
        content.child(groups);

        FlowLayout line = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        line.verticalAlignment(io.wispforest.owo.ui.core.VerticalAlignment.CENTER);
        line.child(pageButton("‹", row, -1).id("tools.page.prev"));
        line.child(row);
        line.child(pageButton("›", row, 1).id("tools.page.next"));
        content.child(line);

        // where the row was; a tool just armed (by a key, the palette, a button) is brought into view
        String onId = on == null ? null : on.id();
        io.wispforest.owo.ui.core.Component bringOn = onId != null && !onId.equals(lastShown) ? onButton : null;
        if (onId == null) lastShown = null;
        row.restore(rowOffset, bringOn, onId);
    }

    /** A row button: an icon of the GUI's own ("rotate") or an item's ("item:gravel"), no label (the tooltip has it). */
    private static ButtonComponent iconButton(String icon, String tip, boolean on, Consumer<ButtonComponent> press) {
        return icon.startsWith("item:")
            ? MicroIconButton.item(new net.minecraft.item.ItemStack(net.minecraft.registry.Registries.ITEM.get(
                Identifier.ofVanilla(icon.substring(5)))), "", tip, on, press)
            : MicroIconButton.icon(GuiIconResources.icon16(icon), "", tip, on, press);
    }

    /** "Name - what it does", the second part only when the lang files have it. */
    private static String tip(String key) {
        String name = Text.translatable(key).getString();
        return net.minecraft.client.resource.language.I18n.hasTranslation(key + ".tip")
            ? name + " - " + Text.translatable(key + ".tip").getString() : name;
    }

    private static io.wispforest.owo.ui.core.Component pageButton(String arrow, ToolRow row, int dir) {
        var b = io.wispforest.owo.ui.component.Components.button(Text.literal(arrow), btn -> {
            row.page(dir);
            rowOffset = row.offset();
        });
        size(b, Sizing.fixed(10), Sizing.fixed(22));
        b.renderer(ButtonComponent.Renderer.flat(0x00000000, 0xFF35353E, 0x00000000));
        return w(b);
    }

    /** The tools in one row, scrolled sideways by the arrows and the groups only (the wheel goes on to the dock). */
    public static final class ToolRow extends io.wispforest.owo.ui.container.ScrollContainer<FlowLayout> {
        ToolRow(FlowLayout tools) {
            super(ScrollDirection.HORIZONTAL, Sizing.expand(), Sizing.fixed(30), tools);
            scrollbarThiccness(2);
        }

        @Override
        public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
            return false;
        }

        /** Only the buttons wholly in view are drawn: one cut by the row's edge looked like a different, broken icon. */
        @Override
        protected void drawChildren(io.wispforest.owo.ui.core.OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks,
                                    float delta, List<? extends io.wispforest.owo.ui.core.Component> children) {
            int from = Integer.MAX_VALUE, to = Integer.MIN_VALUE;
            for (var c : child.children()) {
                if (c.id() == null) continue;   // the lines between the groups
                if (c.x() >= x && c.x() + c.width() <= x + width) {
                    from = Math.min(from, c.x());
                    to = Math.max(to, c.x() + c.width());
                }
            }
            if (from > to) {
                super.drawChildren(context, mouseX, mouseY, partialTicks, delta, children);
                return;
            }
            context.enableScissor(from, y, to, y + height);
            super.drawChildren(context, mouseX, mouseY, partialTicks, delta, children);
            context.disableScissor();
        }

        double offset() {
            return scrollOffset;
        }

        /**
         * Whether {@code c} is wholly inside the row where it was last drawn - the test the drawing uses (drawChildren)
         * and the place a click finds it at (the buttons move only as the row is drawn). By the row's scroll instead,
         * which slides on between draws, a button the picture showed cut could still be pressed just after the arrows.
         */
        boolean wholly(io.wispforest.owo.ui.core.Component c) {
            if (width <= 0) return true;   // not laid out (a shut dock): nothing is drawn cut, nothing to refuse
            return c.x() >= x && c.x() + c.width() <= x + width;
        }

        /**
         * Scrolled at once so {@code c} is wholly in view (to the row's start, or its end if the row ends sooner), the
         * buttons moved there now (they otherwise move at the next draw).
         */
        void reveal(io.wispforest.owo.ui.core.Component c) {
            if (wholly(c)) return;
            scrollOffset = centredFrom(c.x() - child.x());
            currentScrollPosition = scrollOffset;
            rowOffset = scrollOffset;
            child.updateX(x - (int) currentScrollPosition + padding.get().left() + child.margins().get().left());
        }

        /** While the row slides, the editor's UI is redrawn each frame (it is otherwise drawn when it can have changed). */
        @Override
        protected void parentUpdate(float delta, int mouseX, int mouseY) {
            super.parentUpdate(delta, mouseX, mouseY);
            if (Math.abs(currentScrollPosition - scrollOffset) > 0.01)
                dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.UiFrameCache.markDirty();
        }

        /** Done sliding: the row is where the arrows sent it (its buttons are where they are drawn). */
        public boolean settled() {
            return Math.abs(currentScrollPosition - scrollOffset) < 0.5;
        }

        /** Laid out again: the centred offset kept (owo clamps it to 0..the end, which undid the centring at both ends). */
        @Override
        public void layout(io.wispforest.owo.ui.core.Size space) {
            double keep = scrollOffset;
            super.layout(space);
            if (keep < 0 || keep > maxScroll) scrollOffset = Math.max(-width / 2.0, Math.min(keep, maxScroll + width / 2.0));
        }

        /** The buttons' spans in the row, {start, end} from the row's own start, in order. */
        private java.util.List<double[]> spans() {
            java.util.List<double[]> out = new java.util.ArrayList<>();
            for (var c : child.children()) {
                if (c.id() == null) continue;   // the lines between the groups
                double s = c.x() - child.x();
                out.add(new double[]{s, s + c.width()});
            }
            return out;
        }

        /**
         * The offset that shows the whole buttons from the one starting at {@code from} (as many as fit), centred: the
         * room left over split evenly at both ends (a button cut by the row's end, not drawn, left a gap on one side
         * only - the row looked lopsided). Near the row's end, the last buttons that fit, centred the same way.
         */
        private double centredFrom(double from) {
            var s = spans();
            if (s.isEmpty() || width <= 0) return 0;
            int first = 0;
            while (first < s.size() - 1 && s.get(first)[0] < from - 0.5) first++;
            int last = first;
            while (last + 1 < s.size() && s.get(last + 1)[1] - s.get(first)[0] <= width) last++;
            // at the end: back up while earlier buttons still fit with the last one
            if (last == s.size() - 1) {
                while (first > 0 && s.get(last)[1] - s.get(first - 1)[0] <= width) first--;
            }
            double used = s.get(last)[1] - s.get(first)[0];
            return s.get(first)[0] - (width - used) / 2.0;
        }

        /** The first button wholly in view at {@code offset} (its start), or 0. */
        private double firstAt(double offset) {
            for (double[] sp : spans()) if (sp[0] >= offset - 0.5) return sp[0];
            return 0;
        }

        /** The first button wholly in view now (its start), or 0. */
        private double firstShown() {
            for (double[] sp : spans()) if (sp[0] >= currentScrollPosition - 0.5) return sp[0];
            return 0;
        }

        /** A row's worth on: from the first button not shown whole; back: so the row ends where it began. */
        void page(int dir) {
            var s = spans();
            if (s.isEmpty()) return;
            double target;
            if (dir > 0) {
                double end = currentScrollPosition + width;
                double next = s.get(s.size() - 1)[0];
                for (double[] sp : s) if (sp[1] > end + 0.5) { next = sp[0]; break; }
                target = centredFrom(next);
            } else {
                double start = firstShown();
                double from = 0;
                for (double[] sp : s) if (sp[0] >= start - width - 0.5) { from = sp[0]; break; }
                target = centredFrom(from);
            }
            scrollOffset = target;
        }

        /** A group's first tool to the row's start, at once (sliding there across fifty tools took seconds at low frame rates). */
        void bring(io.wispforest.owo.ui.core.Component c) {
            if (c == null) return;
            scrollOffset = centredFrom(c.x() - child.x());
            currentScrollPosition = scrollOffset;
        }

        private double pendingOffset = Double.NaN;
        private io.wispforest.owo.ui.core.Component pendingBring;
        private String pendingId;

        /** At the first draw (positions are laid out then): the offset kept, or the tool just armed brought into view. */
        void restore(double offset, io.wispforest.owo.ui.core.Component bringIn, String id) {
            pendingOffset = offset;
            pendingBring = bringIn;
            pendingId = id;
        }

        @Override
        public void draw(io.wispforest.owo.ui.core.OwoUIDrawContext context, int mouseX, int mouseY, float partialTicks, float delta) {
            if (!Double.isNaN(pendingOffset)) {
                // the place kept, centred again (the row's width may have changed with the dock's)
                scrollOffset = centredFrom(pendingOffset + width / 2.0 > 0 ? firstAt(pendingOffset) : 0);
                currentScrollPosition = scrollOffset;
                pendingOffset = Double.NaN;
                var c = pendingBring;
                pendingBring = null;
                if (c != null) {
                    // where it sits with the offset applied: in view, or brought to the row's start
                    double at = c.x() - child.x();
                    if (at < scrollOffset || at + c.width() > scrollOffset + width) {
                        scrollOffset = centredFrom(at);
                        currentScrollPosition = scrollOffset;
                    }
                    rowOffset = scrollOffset;
                    // shown only once it is drawn: the dock is often built twice in a tick, the first never drawn
                    lastShown = pendingId;
                }
            }
            super.draw(context, mouseX, mouseY, partialTicks, delta);
        }
    }

    /**
     * A panel asked for that the tools dock took in (the biome panel, the brush panel...): its tool goes on, so the dock
     * shows that tool's options, unless a tool of that kind is on already.
     */
    public static void armForMenu(LeftToolMenu menu, BuildPaliOwoMainScreen screen) {
        String id = switch (menu) {
            case BIOME -> "quick.tool.biome";
            case CLENT -> "quick.tool.clent";
            case BRUSH_SCULPT -> brushButton(EditorState.get().brushType);
            case TERRAIN -> "quick.brush.erosion";
            case SHAPE_STAMP -> "quick.shape." + ShapePanelView.bareShape(EditorState.get().shapePreviewType);
            case GENERATE -> "quick.tool.feature";
            case SELECTION -> "quick.tool.box";
            default -> null;
        };
        if (id == null) return;
        EditorState st = EditorState.get();
        for (Group g : GROUPS) for (Tool t : g.tools()) {
            if (!t.id().equals(id)) continue;
            Tool on = activeTool(st);
            if (on != null && g.tools().contains(on)) return;
            Ctx c = new Ctx(st, screen);
            turnOffAll(c);
            t.arm().accept(c);
        }
    }

    /** The row's button for brush {@code type}; a sphere or cylinder brush is the shape tool's (no brush button). */
    private static String brushButton(String type) {
        if (type == null || type.isBlank() || "sphere".equals(type)) return "quick.shape.sphere";
        if ("cyl".equals(type)) return "quick.shape.cylinder";
        return BRUSHES_LEFT_OUT.contains(type) ? "quick.shape.sphere" : "quick.brush." + type;
    }

    /** Whatever tool is on, off: a builder tool and an active tool can both be set. */
    private static void turnOffAll(Ctx c) {
        if (c.st().builderTool != null && !c.st().builderTool.isBlank()) c.st().builderTool = "";
        if (c.st().activeTool != null && !c.st().activeTool.isBlank()) c.st().deactivateActiveTool();
    }

    /**
     * The 8 actions on the selection and the clipboard, as small icon buttons of {@code px} (the header bar shows them):
     * undo, redo, cut, copy, paste, fill with the material, empty, deselect.
     */
    public static void actions(FlowLayout row, int px) {
        action(row, px, "undo", "undo", b -> ClipboardCommandHelper.sendUndoCommand());
        action(row, px, "redo", "redo", b -> ClipboardCommandHelper.sendRedoCommand());
        action(row, px, "cut", "cut", b -> {
            CommandContextHelper.sendCommand("clip cut");
            EditorState.get().showToast(Text.translatable("gui.toast.clip_cut").getString(), false);
        });
        action(row, px, "copy", "copy", b -> ClipboardCommandHelper.sendCopyCommandWithTracking());
        action(row, px, "paste", "paste", b -> ClipboardCommandHelper.sendPasteCommand());
        action(row, px, "fill", "fill", b -> {
            var state = WorldEditorPanelState.get();
            EditCommandHelper.sendSetCommand(state != null ? state.buildPatternExpr() : "stone");
        });
        action(row, px, "air", "air", b -> EditCommandHelper.sendSetCommand("air"));
        action(row, px, "deselect", "clear", b -> SelectionCommandHelper.sendClearSelectionCommand());
    }

    private static void action(FlowLayout row, int px, String icon, String key, Consumer<ButtonComponent> press) {
        String tip = Text.translatable("gui.panel.actions." + key).getString() + " - " + Text.translatable("gui.panel.actions." + key + ".tip").getString();
        Identifier id = GuiIconResources.icon16(icon);
        row.child(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIImageButtonFactory.create(id, px, tip, press).id("action." + key));
    }

    /** A tool turned off: the dock goes back to its hint. */
    private static void toWork(BuildPaliOwoMainScreen mainScreen) {
        if (mainScreen != null) mainScreen.selectLeftToolMenu(LeftToolMenu.EDIT_CORE);
    }
}
