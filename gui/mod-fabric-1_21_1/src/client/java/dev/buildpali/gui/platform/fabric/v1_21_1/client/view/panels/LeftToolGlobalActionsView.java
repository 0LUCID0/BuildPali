package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen.LeftToolMenu;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.MicroIconButton;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIImageButtonFactory;
import java.util.function.Supplier;
import net.minecraft.client.resource.language.I18n;

/**
 * 좌측 도구 독의 Goldilocks 16종 플랫 아이콘 팔레트 (4×4).
 *
 * <p>57개 도구를 한꺼번에 나열하던 난잡함과 과도한 트리 depth를 모두 없애고,
 * 자주 쓰는 16개 핵심 도구를 4열 아이콘 그리드(고유 16px 아이콘 + 한국어/영어 툴팁)로 노출합니다.
 * 세부 변형(선택 5종, 도형 9종, 브러시 계열 프리셋/모달, 선 4종, 바이옴/분사)은 아래 옵션 영역에서 1클릭으로 전환합니다.</p>
 */
public final class LeftToolGlobalActionsView {

    private LeftToolGlobalActionsView() {}

    /** One primary tool tile in the 4×4 dock grid. */
    record Tool(String id, String icon, String key, Predicate<EditorState> on, Consumer<Ctx> arm, Consumer<Ctx> off) {}

    /** What arming a tool needs: the state and the screen (null in a test). */
    record Ctx(EditorState st, BuildPaliOwoMainScreen screen) {
        void menu(LeftToolMenu m) {
            if (screen != null) screen.selectLeftToolMenu(m);
        }
    }

    /** Last used sub-mode per grouped primary tool so toggling keeps user workflow continuity. */
    private static String lastSelectionTool = "box_select";
    private static String lastSculptBrush = "smooth";
    private static String lastFormBrush = "pattern";
    private static String lastTerrainBrush = "noise";
    private static String lastPaintBrush = "paint";
    private static String lastScatterBrush = "scatter";
    private static String lastLineTool = "line";
    private static boolean lastClentMode = false;

    private static java.lang.ref.WeakReference<FlowLayout> lastPalette = new java.lang.ref.WeakReference<>(null);

    /** Remembers sub-mode picks from option panels / picker modal so clicking the parent primary tile resumes them. */
    public static void rememberBrushSelection(String brushType) {
        if (brushType == null || brushType.isBlank()) return;
        String family = familyOf(brushType);
        if (family == null) {
            // the line group's brushes (the sweep a line mode); the feature and structure brushes have their own tiles
            if ("sweep".equals(brushType)) lastLineTool = "sweep";
            return;
        }
        switch (family) {
            case "sculpt" -> lastSculptBrush = brushType;
            case "terrain" -> lastTerrainBrush = brushType;
            case "paint" -> lastPaintBrush = brushType;
            case "scatter" -> lastScatterBrush = brushType;
            default -> { }
        }
    }

    public static void rememberSelectionTool(String activeTool) {
        if (SelectionPanelView.isSelectionTool(activeTool)) {
            lastSelectionTool = activeTool;
        }
    }

    /** Activates the last used selection tool and opens the unified Selection panel in the Left Tools dock. */
    public static void activateSelectionTool(BuildPaliOwoMainScreen screen) {
        EditorState st = EditorState.get();
        switch (lastSelectionTool) {
            case "magic_select" -> st.activateMagicSelectTool();
            case "freehand_select" -> st.activateFreehandSelectTool();
            case "lasso_select" -> st.activateLassoTool();
            case "ruler" -> st.activateRulerTool();
            default -> st.activateBoxSelectTool();
        }
        if (screen != null) screen.selectLeftToolMenu(LeftToolMenu.SELECTION);
    }

    public static void rememberLineMode(String mode) {
        if ("line".equals(mode) || "catenary".equals(mode) || "gradient".equals(mode) || "sweep".equals(mode) || "path".equals(mode)) {
            lastLineTool = mode;
        }
    }

    public static void rememberBiomeClentMode(boolean clent) {
        lastClentMode = clent;
    }

    /** Resolves which of the 4 brush families owns {@code brushType}. */
    public static String brushFamily(String brushType) {
        String family = familyOf(brushType);
        return family == null ? "sculpt" : family;
    }

    /**
     * The brush tile {@code brushType} belongs to, or null for the brushes that belong to another tile: the line
     * group's (the sweep is a line mode) and the feature and structure brushes. Any other brush not in a group (the
     * pattern brush, a form brush) is a sculpt brush, as before. Those three used to fall to "sculpt" too: after the
     * sweep the sculpt tile opened the sweep again, and painting features or structures lit the sculpt tile instead
     * of their own.
     */
    static String familyOf(String brushType) {
        if (brushType == null || brushType.isBlank()) return "sculpt";
        if ("feature".equals(brushType) || "structure".equals(brushType)) return null;
        for (String[][] g : BrushPanelView.BRUSH_GROUPS) {
            String fam = g[0][0];
            for (int i = 1; i < g.length; i++) {
                if (!brushType.equals(g[i][0])) continue;
                if ("line".equals(fam)) return null;
                return "form".equals(fam) ? "sculpt" : fam;
            }
        }
        return "sculpt";
    }

    static final List<Tool> PRIMARY_TOOLS = buildPrimaryTools();

    private static Tool simple(String id, String icon, String key, Predicate<EditorState> on,
                               Consumer<EditorState> activate, LeftToolMenu menu) {
        return new Tool("quick.tool." + id, icon, key, on,
            c -> { c.st().deactivateActiveTool(); activate.accept(c.st()); c.menu(menu); },
            c -> c.st().deactivateActiveTool());
    }

    private static Tool brushFamilyTool(String family, String icon, String key, Supplier<String> defaultBrush) {
        return new Tool("quick.brush." + family, icon, key,
            st -> "left_brush".equals(st.activeTool) && family.equals(familyOf(st.brushType)),
            c -> {
                String target = defaultBrush.get();
                rememberBrushSelection(target);
                BrushPanelView.pickBrush(target, null);
                c.menu(LeftToolMenu.BRUSH_SCULPT);
            },
            c -> { c.st().deactivateActiveTool(); GhostPreviewRenderer.invalidateCache(); });
    }

    private static List<Tool> buildPrimaryTools() {
        return List.of(
            // Row 1: Core Geometry & Volume (Select, Shape, Line/Vector, Sculpt)
            new Tool("quick.tool.select", "selection", "gui.tools.select",
                st -> SelectionPanelView.isSelectionTool(st.activeTool),
                c -> activateSelectionTool(c.screen()),
                c -> c.st().deactivateActiveTool()),

            new Tool("quick.tool.shape", "shapes", "gui.tools.shape",
                st -> "shape".equals(st.activeTool),
                c -> {
                    c.st().deactivateActiveTool();
                    if (c.st().shapePreviewType == null || c.st().shapePreviewType.isBlank()) {
                        c.st().shapePreviewType = "sphere";
                    }
                    ShapePanelView.armShapeTool();
                    c.menu(LeftToolMenu.SHAPE_STAMP);
                },
                c -> c.st().deactivateShapeTool()),

            new Tool("quick.tool.line", "line", "gui.tools.line",
                st -> "line".equals(st.activeTool) || "catenary".equals(st.activeTool) || "gradient".equals(st.activeTool)
                    || ("left_brush".equals(st.activeTool) && "sweep".equals(st.brushType))
                    || "path".equals(st.activeTool),
                c -> {
                    c.st().deactivateActiveTool();
                    switch (lastLineTool) {
                        case "catenary" -> c.st().activateCatenaryTool();
                        case "gradient" -> c.st().activateGradientTool();
                        case "path" -> c.st().activatePathTool();
                        case "sweep" -> BrushPanelView.pickBrush("sweep", null);
                        default -> c.st().activateLineTool();
                    }
                    c.menu(LeftToolMenu.EDIT_CORE);
                },
                c -> { c.st().deactivateActiveTool(); GhostPreviewRenderer.invalidateCache(); }),

            brushFamilyTool("sculpt", "sculpt", "gui.tools.brush.sculpt", () -> lastSculptBrush),

            // Row 2: Surface, Terrain & Finishing (Terrain, Paint, Scatter, Biome)
            brushFamilyTool("terrain", "mountain", "gui.tools.brush.terrain", () -> lastTerrainBrush),

            brushFamilyTool("paint", "strokes", "gui.tools.brush.paint", () -> lastPaintBrush),

            brushFamilyTool("scatter", "particle_spray", "gui.tools.brush.scatter", () -> lastScatterBrush),

            new Tool("quick.tool.biome", "biome", "gui.tools.biome",
                st -> "biome_paint".equals(st.activeTool) || "clentaminator".equals(st.activeTool),
                c -> {
                    c.st().deactivateActiveTool();
                    if (lastClentMode) {
                        c.st().activateClentaminator(null);
                        c.menu(LeftToolMenu.CLENT);
                    } else {
                        c.st().activateBiomeTool(c.st().biomeToolId, false);
                        c.menu(LeftToolMenu.BIOME);
                    }
                },
                c -> c.st().deactivateActiveTool()),

            // Row 3: Interactive Placement Generators (Text, Feature, Structure, Maze)
            simple("text", "text", "gui.panel.tools.text", st -> "text_place".equals(st.activeTool),
                EditorState::activateTextPlaceTool, LeftToolMenu.SHAPE_STAMP),

            new Tool("quick.tool.feature", "flower", "gui.panel.tools.tree", FeatureToolView::isActive,
                c -> { c.st().deactivateActiveTool(); FeatureToolView.arm(); c.menu(LeftToolMenu.GENERATE); },
                c -> c.st().deactivateActiveTool()),

            new Tool("quick.tool.structure", "house", "gui.panel.tools.structure", StructureToolView::isActive,
                c -> { c.st().deactivateActiveTool(); StructureToolView.arm(); c.menu(LeftToolMenu.GENERATE); },
                c -> c.st().deactivateActiveTool()),

            simple("maze", "maze", "gui.panel.tools.maze", st -> "maze".equals(st.activeTool),
                EditorState::activateMazeTool, LeftToolMenu.GENERATE)
        );
    }

    /** Every 16px icon name drawn by the 4×4 primary palette. */
    public static Set<String> iconNames() {
        Set<String> out = new TreeSet<>();
        for (Tool t : PRIMARY_TOOLS) out.add(t.icon());
        return out;
    }

    /** What each icon in the tool grid stands for: {"tool", id, lang key, icon}. For the harness. */
    public static List<String[]> iconUses() {
        List<String[]> out = new ArrayList<>();
        for (Tool t : PRIMARY_TOOLS) out.add(new String[]{"tool", t.id(), t.key(), t.icon()});
        return out;
    }

    /** Maps each brush type explicitly to its visual icon shape name in icons16. */
    public static String brushIcon(String type) {
        return switch (type == null ? "" : type) {
            case "paint" -> "roller";
            case "replace" -> "roller_swap";
            case "draw" -> "pencil";
            case "sphere" -> "sphere";
            case "cyl" -> "cylinder";
            case "catenary" -> "catenary";
            case "layer" -> "layers";
            case "pattern" -> "checkerboard";
            case "fill" -> "pour_bucket";
            case "fluid" -> "droplet";
            case "noise" -> "terrain_noise";
            case "smooth" -> "wave_smooth";
            case "snow" -> "snowflake";
            case "snowsmooth" -> "snow_drift";
            case "recursive", "script", "raise", "lower", "flatten", "erosion",
                 "dilate", "melt", "roughen", "blend", "weld", "deform", "gravity",
                 "shatter", "heightmap", "image", "surface", "scatter", "splatter", "sweep" -> type;
            default -> "brush";
        };
    }

    /** A shape's own icon (the status bar shows the same one for the shape in hand). */
    public static String shapeIcon(String type) {
        return switch (ShapePanelView.bareShape(type)) {
            case "cuboid" -> "cube";
            case "sphere", "dome", "cylinder", "cone", "pyramid", "ellipsoid", "torus", "circle" -> ShapePanelView.bareShape(type);
            default -> "shape";
        };
    }

    /** Flat palette: group id is null for all top-level tools. */
    public static String groupOf(String toolId) {
        return null;
    }

    public static String shownGroup() {
        return null;
    }

    public static void reveal(String toolId) {
        // 4×4 grid stays pinned at the top of the dock; every tool is always visible without scrolling.
    }

    public static boolean isOn(String toolId) {
        for (Tool t : PRIMARY_TOOLS) if (t.id().equals(toolId)) return t.on().test(EditorState.get());
        return false;
    }

    public static List<String> toolIds() {
        List<String> ids = new ArrayList<>();
        for (Tool t : PRIMARY_TOOLS) ids.add(t.id());
        return ids;
    }

    public static int groupCount() {
        return 0;
    }

    public static int toolCount() {
        return PRIMARY_TOOLS.size();
    }

    static Tool activeTool(EditorState st) {
        for (Tool t : PRIMARY_TOOLS) if (t.on().test(st)) return t;
        return null;
    }

    public static void toolPicker(FlowLayout content, BuildPaliOwoMainScreen screen, Runnable onRebuild, EditorState st) {
        toolPicker(content, content, screen, onRebuild, st);
    }

    /** Renders the pinned 4×4 primary icon grid into {@code pinnedHeader}. */
    public static void toolPicker(FlowLayout pinnedHeader, FlowLayout content, BuildPaliOwoMainScreen screen, Runnable onRebuild, EditorState st) {
        Tool on = activeTool(st);

        FlowLayout palette = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        palette.gap(2);
        palette.padding(Insets.of(3, 3, 2, 2));
        palette.horizontalAlignment(HorizontalAlignment.CENTER);
        lastPalette = new java.lang.ref.WeakReference<>(palette);

        int cols = 4;
        for (int rowStart = 0; rowStart < PRIMARY_TOOLS.size(); rowStart += cols) {
            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
            row.gap(2);
            row.horizontalAlignment(HorizontalAlignment.CENTER);
            for (int c = 0; c < cols; c++) {
                int idx = rowStart + c;
                if (idx >= PRIMARY_TOOLS.size()) {
                    row.child(BPViewBuilder.emptySlot(24));
                    continue;
                }
                Tool t = PRIMARY_TOOLS.get(idx);
                boolean isOn = t == on;
                // on or off read when pressed, not when drawn: a tool turned off without a rebuild (Esc, a command,
                // a finished edit) made the next press turn it "off" again and nothing armed
                ButtonComponent b = iconButton(t.icon(), tip(t.key()), isOn,
                    btn -> onToolPressed(t, activeTool(EditorState.get()) == t, EditorState.get(), screen, onRebuild));
                size(b, Sizing.fixed(24), Sizing.fixed(24));
                row.child(w(b).id(t.id()));
            }
            palette.child(row);
        }

        pinnedHeader.child(palette);
    }

    private static void onToolPressed(Tool t, boolean isOn, EditorState st, BuildPaliOwoMainScreen screen, Runnable onRebuild) {
        Ctx c = new Ctx(st, screen);
        if (isOn) {
            t.off().accept(c);
            toWork(screen);
        } else {
            turnOffAll(c);
            t.arm().accept(c);
            st.showToast(Text.translatable(t.key()).getString(), false);
        }
        if (onRebuild != null) onRebuild.run();
    }

    private static ButtonComponent iconButton(String icon, String tip, boolean on, Consumer<ButtonComponent> press) {
        return MicroIconButton.icon(GuiIconResources.icon16(icon), "", tip, on, press);
    }

    private static String tip(String key) {
        String name = Text.translatable(key).getString();
        return I18n.hasTranslation(key + ".tip")
            ? name + " - " + Text.translatable(key + ".tip").getString() : name;
    }

    /**
     * A panel asked for that the tools dock took in (the biome panel, the brush panel...): its tool goes on, so the dock
     * shows that tool's options, unless a tool of that kind is on already.
     */
    public static void armForMenu(LeftToolMenu menu, BuildPaliOwoMainScreen screen) {
        String id = switch (menu) {
            case BIOME -> {
                rememberBiomeClentMode(false);
                yield "quick.tool.biome";
            }
            case CLENT -> {
                rememberBiomeClentMode(true);
                yield "quick.tool.biome";
            }
            case BRUSH_SCULPT -> "quick.brush." + brushFamily(EditorState.get().brushType);
            case TERRAIN -> {
                rememberBrushSelection("erosion");
                yield "quick.brush.terrain";
            }
            case SHAPE_STAMP -> "quick.tool.shape";
            case GENERATE -> "quick.tool.feature";
            case SELECTION -> "quick.tool.select";
            default -> null;
        };
        if (id == null) return;
        EditorState st = EditorState.get();
        for (Tool t : PRIMARY_TOOLS) {
            if (!t.id().equals(id)) continue;
            Tool on = activeTool(st);
            if (on == t) return;
            Ctx c = new Ctx(st, screen);
            turnOffAll(c);
            t.arm().accept(c);
        }
    }

    /** Whatever tool is on, off: a builder tool and an active tool can both be set. */
    private static void turnOffAll(Ctx c) {
        if (c.st().builderTool != null && !c.st().builderTool.isBlank()) c.st().builderTool = "";
        if (c.st().activeTool != null && !c.st().activeTool.isBlank()) c.st().deactivateActiveTool();
    }

    /**
     * Kept for legacy callers: Cut/Copy/Paste/Fill/Air/Clear now live contextually in {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ViewportSelectionBar},
     * and global Undo/Redo live in {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliHeaderBar}.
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
        row.child(UIImageButtonFactory.create(id, px, tip, press).id("action." + key));
    }

    /** A tool turned off: the dock goes back to its hint. */
    private static void toWork(BuildPaliOwoMainScreen mainScreen) {
        if (mainScreen != null) mainScreen.selectLeftToolMenu(LeftToolMenu.EDIT_CORE);
    }
}
