package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.component.ItemComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.ParentComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

/**
 * 하단 전용 상태 표시줄 관리자 (Bottom Status Bar Manager).
 *
 * <p>VS Code 및 DCC(Blender, Unreal) 스타일의 3단 분할 하단바를 제공하여
 * 뷰포트 화면을 가리지 않고 현재 선택영역, 블록 재질, 플레이어 좌표,
 * 마우스 조작 단축키 가이드, FPS 및 AI 코파일럿 상태를 상시 제공한다.</p>
 */
public class BuildPaliStatusBar {

    private static final int STATUS_H = 20;
    private static final int REFRESH_MS = 250;

    private FlowLayout statusBar;
    private long lastRefreshMs = 0;

    public FlowLayout createStatusBar() {
        statusBar = Containers.horizontalFlow(Sizing.fill(), Sizing.fixed(STATUS_H));
        statusBar.surface((context, component) -> {
            int x = component.x();
            int y = component.y();
            int w = component.width();
            int h = component.height();
            // 1px 상단 경계선
            context.fill(x, y, x + w, y + 1, EditorStyle.get(EditorStyle.Token.SEPARATOR));
            // 메인 배경 (#141416)
            context.fill(x, y + 1, x + w, y + h, EditorStyle.get(EditorStyle.Token.STATUS_BAR_BG));
        });
        statusBar.padding(Insets.of(1, 1, 6, 6));
        statusBar.verticalAlignment(VerticalAlignment.CENTER);
        rebuild();
        return statusBar;
    }

    public void tick() {
        if (statusBar == null) return;
        long now = System.currentTimeMillis();
        if (now - lastRefreshMs < REFRESH_MS) return;
        lastRefreshMs = now;
        rebuild();
    }

    /** A part of an item: an icon (white, tinted), a block or item as the game draws it, or text. */
    private record Part(Identifier icon, int argb, ItemStack item, String text, int color, boolean cap) {
        static Part icon(String name, int argb) {
            return new Part(GuiIconResources.icon16(name), argb, null, null, 0, false);
        }

        static Part item(ItemStack stack) {
            return new Part(null, 0, stack, null, 0, false);
        }

        static Part text(String t, int color) {
            return new Part(null, 0, null, t, color, false);
        }

        /** A key (Ctrl, Alt, Shift) as a keycap. */
        static Part cap(String key) {
            return new Part(null, 0, null, key, 0, true);
        }

        int width(TextRenderer font) {
            if (cap) return dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.InputChord.KeyCap.width(text);
            return text != null ? font.getWidth(text) : GuiIconResources.SIZE;
        }
    }

    /** An item of the bar: its parts, its tooltip, and optional left/right click actions. */
    private record Item(List<Part> parts, Text tooltip, Runnable onClick, Runnable onRightClick) {
        Item(List<Part> parts, Text tooltip) {
            this(parts, tooltip, null, null);
        }

        Item(List<Part> parts, Text tooltip, Runnable onClick) {
            this(parts, tooltip, onClick, null);
        }

        int width(TextRenderer font) {
            int w = 0;
            for (Part p : parts) w += p.width(font);
            return w + PART_GAP * Math.max(0, parts.size() - 1);
        }
    }

    private static void withMainScreen(Consumer<BuildPaliOwoMainScreen> action) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.currentScreen instanceof BuildPaliOwoMainScreen scr) {
            action.accept(scr);
        }
    }

    private static final int PART_GAP = 2, ITEM_GAP = 8;

    /**
     * The bar shows icons and numbers, each item's words in its tooltip, and fits what it can by importance, so
     * nothing runs into anything on a small screen (it put everything in a row of words and the middle guide ran over
     * the coordinates): the selection, the tool in hand and the FPS always; then the coordinates, the material (its
     * block, as the game draws it), snap and mirror (only when on), the AI state (its icon's colour), and the mouse
     * guide in the middle - the last dropped first.
     */
    private void rebuild() {
        if (statusBar == null) return;
        statusBar.clearChildren();
        EditorState state = EditorState.get();
        MinecraftClient client = MinecraftClient.getInstance();
        var font = client.textRenderer;

        String volumeText = state.hasSelection && !state.selectionSize.isBlank() ? state.selectionSize : "-";
        // a selection that is not exactly a box (sphere, union, magic, lasso...): its blocks, never its box's size
        long shaped = state.hasSelection ? SelectionShapeStore.blockCount() : -1;
        String displayedText = volumeText;
        if (shaped >= 0) {
            displayedText = GuiText.tr("gui.server_parser.blocks_count", shaped).getString();
            volumeText = volumeText + " (" + displayedText + ")";
        } else {
            int cut = volumeText.indexOf(" (");
            if (cut > 0) displayedText = volumeText.substring(0, cut);
        }
        int selColor = state.hasSelection ? EditorStyle.get(EditorStyle.Token.ACCENT) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        Item sel = new Item(List.of(Part.icon("selection", selColor),
            Part.text(displayedText, selColor)),
            Text.translatable("gui.status.selection_tooltip", state.hasSelection ? volumeText : Text.translatable("gui.status.no_selection").getString()),
            () -> withMainScreen(scr -> scr.activateLeftPanel(null)),
            () -> withMainScreen(scr -> scr.activateRightPanel(DockablePanel.PanelType.REGION_INFO)));
        Item tool = toolItem(state, this::rebuild);
        int fps = client.getCurrentFps();
        int fpsColor = fps >= 45 ? EditorStyle.get(EditorStyle.Token.TEXT_MUTED)
            : (fps >= 25 ? EditorStyle.semanticWarningText() : EditorStyle.semanticDangerText());
        Item fpsItem = new Item(List.of(Part.icon("fps", fpsColor), Part.text(String.valueOf(fps), fpsColor)),
            Text.literal(fps + " FPS"),
            () -> withMainScreen(scr -> scr.activateRightPanel(DockablePanel.PanelType.MONITORING)),
            () -> withMainScreen(scr -> scr.modals().openJobMonitorModal()));
        Item coords = null;
        if (client.player != null) {
            int px = (int) Math.floor(client.player.getX()), py = (int) Math.floor(client.player.getY()), pz = (int) Math.floor(client.player.getZ());
            int coordCol = EditorStyle.get(EditorStyle.Token.TEXT);
            coords = new Item(List.of(Part.icon("pin", coordCol), Part.text(px + ", " + py + ", " + pz, coordCol)),
                GuiText.tr("gui.statusbar.coords_tooltip", px, py, pz),
                () -> withMainScreen(scr -> scr.activateRightPanel(DockablePanel.PanelType.WORLD)));
        }
        Item material = materialItem(state);
        Item snap = snapItem(state, this::rebuild);
        boolean aiBusy = state.hasActiveJob() && state.activeJob.toLowerCase().contains("ai");
        Item ai = aiBusy
            ? new Item(List.of(Part.icon("sparkles", EditorStyle.get(EditorStyle.Token.ACCENT))),
                Text.translatable("gui.statusbar.ai_busy").append("\n").append(Text.translatable(
                    "gui.statusbar.ai_status_tooltip", Text.translatable("gui.statusbar.ai_busy_desc").getString())),
                () -> withMainScreen(scr -> scr.activateRightPanel(DockablePanel.PanelType.AI)),
                () -> BuildPaliOwoMainScreen.openSettings(BuildPaliSettingsModal.CAT_AI))
            : null;
        Item guide = buildGuideItem(state);

        int width = statusBar.width() > 0 ? statusBar.width() : client.getWindow().getScaledWidth();
        int room = width - 12;
        int used = sel.width(font) + fpsItem.width(font) + ITEM_GAP + (tool == null ? 0 : tool.width(font) + ITEM_GAP);
        Set<Item> kept = new HashSet<>();
        for (Item it : new Item[]{coords, material, snap, ai}) {   // by importance
            if (it == null) continue;
            int w = it.width(font) + ITEM_GAP;
            if (used + w <= room) {
                kept.add(it);
                used += w;
            }
        }
        boolean showGuide = used + guide.width(font) + 2 * ITEM_GAP <= room;

        int leftW = groupWidth(font, sel, kept.contains(material) ? material : null,
            snap != null && kept.contains(snap) ? snap : null, tool);
        int rightW = groupWidth(font, coords != null && kept.contains(coords) ? coords : null,
            fpsItem, ai != null && kept.contains(ai) ? ai : null);
        Sizing leftSizing = Sizing.content();
        Sizing rightSizing = Sizing.content();
        if (showGuide) {
            int slack = room - (leftW + rightW + guide.width(font) + 2 * ITEM_GAP);
            if (slack > 0 && leftW != rightW) {
                int pad = Math.min(Math.abs(leftW - rightW), slack);
                if (leftW < rightW) {
                    leftSizing = Sizing.fixed(leftW + pad);
                    rightSizing = Sizing.fixed(rightW);
                } else {
                    leftSizing = Sizing.fixed(leftW);
                    rightSizing = Sizing.fixed(rightW + pad);
                }
            }
        }

        FlowLayout leftGroup = group(HorizontalAlignment.LEFT, leftSizing);
        leftGroup.child(itemLayout(sel));
        if (kept.contains(material)) leftGroup.child(itemLayout(material));
        if (snap != null && kept.contains(snap)) leftGroup.child(itemLayout(snap));
        if (tool != null) leftGroup.child(itemLayout(tool));
        statusBar.child(leftGroup);

        FlowLayout centerGroup = group(HorizontalAlignment.CENTER, Sizing.expand());
        if (showGuide) centerGroup.child(itemLayout(guide));
        statusBar.child(centerGroup);

        FlowLayout rightGroup = group(HorizontalAlignment.RIGHT, rightSizing);
        if (coords != null && kept.contains(coords)) rightGroup.child(itemLayout(coords));
        rightGroup.child(itemLayout(fpsItem));
        if (ai != null && kept.contains(ai)) rightGroup.child(itemLayout(ai));
        statusBar.child(rightGroup);
    }

    private static int groupWidth(TextRenderer font, Item... items) {
        int total = 0, count = 0;
        for (Item it : items) {
            if (it == null) continue;
            total += it.width(font);
            count++;
        }
        return total + ITEM_GAP * Math.max(0, count - 1);
    }

    private static Item buildGuideItem(EditorState state) {
        int grey = EditorStyle.get(EditorStyle.Token.TEXT_MUTED), white = EditorStyle.get(EditorStyle.Token.TEXT);
        // what the viewport really does with each button (MouseInputRouter / ViewportMouseInteractionHandler /
        // MainScreenMouseHandler): it used to say Place / Remove / Radius whatever was armed
        String active = state.activeTool == null ? "" : state.activeTool;
        boolean dragPaint = state.isDragPaintTool();
        boolean editorCam = EditorCameraManager.isActive();
        String scheme = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.normalize(state.mouseScheme);
        String lmbText;
        if (active.isEmpty()) {
            // with no tool, what the mouse scheme gives a plain left drag (Minecraft: look; Blender: nothing)
            lmbText = editorCam ? guideWord(dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.drag(scheme, 0, false, false, false, true))
                : Text.translatable("gui.status.guide.look").getString();
        } else if ("box_select".equals(active) || "magic_select".equals(active)
                || "freehand_select".equals(active) || "lasso_select".equals(active) || "wand".equals(active)) {
            lmbText = Text.translatable("gui.panel.quick.select").getString();
        } else if ("eyedropper".equals(active)) {
            lmbText = Text.translatable("gui.tools.eyedropper").getString();
        } else {
            lmbText = Text.translatable("gui.status.guide.use").getString();
        }
        // the editor camera (on whenever the editor is open): the mouse scheme's drags (camera.MouseScheme, the same
        // the viewport follows). Off (its key): right drag moves forward / back, unless a drag tool holds the left
        // button, middle drag pans, and the wheel moves forward / back
        String rmbText = editorCam ? guideWord(dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.drag(scheme, 1, false, false, false, active.isEmpty()))
            : Text.translatable(dragPaint ? "gui.status.guide.look" : "gui.status.guide.move").getString();
        String mmbText = editorCam ? guideWord(dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.drag(scheme, 2, false, false, false, active.isEmpty()))
            : Text.translatable("gui.status.guide.pan").getString();
        String wheelText = Text.translatable(editorCam && !dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.wheelDollies(scheme)
            ? "gui.status.guide.speed" : "gui.status.guide.move").getString();

        List<Part> parts = new ArrayList<>(List.of(
            Part.icon("mouse_left", grey), Part.text(lmbText, white),
            Part.text(" ", white), Part.icon("mouse_right", grey), Part.text(rmbText, white),
            Part.text(" ", white), Part.icon("mouse_middle", grey), Part.text(mmbText, white),
            Part.text(" ", white), Part.icon("mouse_wheel", grey), Part.text(wheelText, white)));
        if ("left_brush".equals(active) || "shape".equals(active)) {
            parts.add(Part.text(" ", grey));
            parts.add(Part.cap("Ctrl"));
            parts.add(Part.text("+", grey));
            parts.add(Part.icon("mouse_wheel", grey));
            parts.add(Part.text(Text.translatable("gui.status.guide.radius").getString(), white));
        }
        var keys = BuildPaliKeybindingManager.get();
        return new Item(parts,
            Text.translatable(!editorCam ? "gui.status.mouse_guide_tooltip_free"
                    : dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.BLENDER.equals(scheme)
                        ? "gui.status.mouse_guide_tooltip_blender" : "gui.status.mouse_guide_tooltip",
                keys.getDisplay("undo"), keys.getDisplay("redo")),
            () -> withMainScreen(scr -> scr.modals().openKeybindCheatSheetModal()));
    }

    /** The guide's word for what a drag does. */
    private static String guideWord(dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.Action a) {
        return Text.translatable(switch (a) {
            case LOOK -> "gui.status.guide.look";
            case ORBIT -> "gui.status.guide.orbit";
            case PAN -> "gui.status.guide.pan";
            case DOLLY -> "gui.status.guide.move";
            case NONE -> "gui.status.guide.none";
        }).getString();
    }

    private static FlowLayout group(HorizontalAlignment align, Sizing width) {
        FlowLayout g = Containers.horizontalFlow(width, Sizing.fill());
        g.verticalAlignment(VerticalAlignment.CENTER);
        g.horizontalAlignment(align);
        g.gap(ITEM_GAP);
        return g;
    }

    /** An item as a row: its icons, blocks and text, its tooltip over all of it, and click bridge to sidebars/modals. */
    private FlowLayout itemLayout(Item it) {
        FlowLayout row = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.gap(PART_GAP);
        for (Part p : it.parts()) {
            Component c;
            if (p.cap()) {
                c = new dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.InputChord.KeyCap(p.text());
            } else if (p.text() != null) {
                var l = Components.label(Text.literal(p.text()));
                l.color(Color.ofArgb(p.color()));
                c = l;
            } else if (p.item() != null) {
                c = Components.item(p.item());
            } else {
                c = new Icon(p.icon(), p.argb());
            }
            row.child(c);
        }
        row.tooltip(it.tooltip());
        if (it.onClick() != null || it.onRightClick() != null) {
            row.mouseDown().subscribe((mouseX, mouseY, button) -> {
                if (button == 0 && it.onClick() != null) {
                    MinecraftClient.getInstance().getSoundManager().play(
                        PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                    it.onClick().run();
                    return true;
                }
                if (button == 1 && it.onRightClick() != null) {
                    MinecraftClient.getInstance().getSoundManager().play(
                        PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 0.9f));
                    it.onRightClick().run();
                    return true;
                }
                return false;
            });
        }
        return row;
    }

    /** One of the 16px line icons, tinted. */
    private static final class Icon extends BaseComponent {
        final Identifier id;
        final int argb;

        Icon(Identifier id, int argb) {
            this.id = id;
            this.argb = argb;
            sizing(Sizing.fixed(GuiIconResources.SIZE), Sizing.fixed(GuiIconResources.SIZE));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            GuiIconResources.draw(ctx, id, x, y, argb);
        }
    }

    /** The tool in hand: its icon, its shape's, its size. Null with none armed. */
    private static Item toolItem(EditorState state, Runnable onRebuild) {
        String t = state.activeTool;
        String summary = activeToolSummary(state);
        if (summary == null) return null;
        int accent = EditorStyle.semanticWarningText();
        List<Part> parts = new ArrayList<>();
        if ((t == null || t.isBlank()) && state.builderTool != null && !state.builderTool.isEmpty()) {
            String b = state.builderTool;
            parts.add(Part.icon(switch (b) {
                case "move" -> "move";
                case "clone" -> "copy";
                case "stack" -> "stack";
                case "rotate" -> "rotate";
                case "flip" -> "flip";
                case "extrude" -> "extrude";
                default -> "tools";
            }, accent));
        } else {
            switch (t) {
                case "left_brush" -> {
                    // the brush's own icon, the one its button in the tools row has
                    parts.add(Part.icon(LeftToolGlobalActionsView.brushIcon(state.brushType), accent));
                    parts.add(Part.text(String.valueOf(Math.max(1, state.brushRadius)), accent));
                }
                case "shape" -> {
                    String st = state.shapePreviewType == null ? "" : state.shapePreviewType;
                    parts.add(Part.icon(LeftToolGlobalActionsView.shapeIcon(st), accent));
                    parts.add(Part.text(String.valueOf(Math.max(1, state.shapePreviewRadius)), accent));
                }
                case "box_select" -> parts.add(Part.icon("selection", accent));
                case "magic_select" -> parts.add(Part.icon("magic", accent));
                case "wand" -> parts.add(Part.icon("selection", accent));   // the in-game wand picks a box, as box select does
                case "freehand_select" -> parts.add(Part.icon("freehand", accent));
                case "eyedropper" -> parts.add(Part.icon("eyedropper", accent));
                case "click_replace" -> parts.add(Part.icon("replace_one", accent));
                case "structure_place" -> parts.add(Part.icon("house", accent));
                case "feature_place" -> parts.add(Part.icon("flower", accent));
                case "text_place" -> parts.add(Part.icon("text", accent));
                case "sculpt" -> parts.add(Part.icon("sculpt", accent));     // in-game sculpt mode paints spheres
                case "biome_paint" -> parts.add(Part.icon("biome", accent));
                case "tree_plant" -> parts.add(Part.icon("tree", accent));
                case "lasso_select" -> parts.add(Part.icon("lasso", accent));
                case "path" -> parts.add(Part.icon("path", accent));
                case "line" -> parts.add(Part.icon("line", accent));
                case "catenary" -> parts.add(Part.icon("catenary", accent));
                case "gradient" -> parts.add(Part.icon("gradient", accent));
                case "maze" -> parts.add(Part.icon("maze", accent));
                case "ruler" -> parts.add(Part.icon("ruler", accent));
                case "clentaminator" -> {
                    parts.add(Part.icon("spray", accent));
                    parts.add(Part.text(String.valueOf(state.clentRadius), accent));
                }
                default -> parts.add(Part.text(summary, accent));
            }
        }
        return new Item(parts,
            Text.literal(summary).append("\n").append(Text.translatable("gui.status.active_tool_tooltip")),
            () -> withMainScreen(scr -> scr.activateLeftPanel(null)),
            () -> {
                state.deactivateActiveTool();
                state.builderTool = "";
                if (onRebuild != null) onRebuild.run();
                withMainScreen(BuildPaliOwoMainScreen::rebuildAllDockTabs);
            });
    }

    /** The material: its block as the game draws it ("+" when the pattern mixes blocks); its name if it has no item. */
    private static Item materialItem(EditorState state) {
        String raw = materialSummary(state);
        String first = raw.split(",")[0].trim();
        int pct = first.indexOf('%');
        if (pct >= 0) first = first.substring(pct + 1).trim();
        int bracket = first.indexOf('[');
        if (bracket >= 0) first = first.substring(0, bracket);
        var id = Identifier.tryParse(first.contains(":") ? first : "minecraft:" + first);
        List<Part> parts = new ArrayList<>();
        var itemOf = id == null || !Registries.BLOCK.containsId(id) ? Items.AIR
            : Registries.BLOCK.get(id).asItem();
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        if (itemOf == Items.AIR) parts.add(Part.text(shortText(raw, 10), textCol));
        else parts.add(Part.item(new ItemStack(itemOf)));
        if (raw.contains(",") || raw.contains("%")) parts.add(Part.text("+", textCol));
        return new Item(parts, Text.translatable("gui.status.material_tooltip", raw),
            () -> withMainScreen(scr -> scr.modals().openPatternModal()));
    }

    /** Snap and mirror, only when one is on. */
    private static Item snapItem(EditorState state, Runnable onRebuild) {
        if (state.selectedGridSnap <= 0 && !state.anyMirror()) return null;
        int accentCol = EditorStyle.get(EditorStyle.Token.ACCENT);
        List<Part> parts = new ArrayList<>();
        if (state.selectedGridSnap > 0) {
            parts.add(Part.icon("ruler", accentCol));
            parts.add(Part.text(new String[]{"1", "0.5", "2", "4"}[Math.min(3, state.selectedGridSnap)], accentCol));
        }
        if (state.anyMirror()) {
            parts.add(Part.icon("flip", accentCol));
            parts.add(Part.text(state.mirrorSummary(), accentCol));
        }
        return new Item(parts, Text.translatable("gui.status.transform_tooltip"),
            () -> BuildPaliOwoMainScreen.openSettings(
                BuildPaliSettingsModal.CAT_BUILD,
                BuildingSettingsPanel.SEC_SNAP),
            () -> {
                state.selectedGridSnap = 0;
                state.mirrorX = false;
                state.mirrorY = false;
                state.mirrorZ = false;
                if (onRebuild != null) onRebuild.run();
                withMainScreen(BuildPaliOwoMainScreen::rebuildAllDockTabs);
            });
    }

    /** The bar's drawn parts - its icons, blocks and labels - as laid out (for the harness). */
    public List<Component> parts() {
        List<Component> out = new ArrayList<>();
        if (statusBar != null) collectParts(statusBar, out);
        return out;
    }

    /** A part's name for a report: a label's text, "icon", or the block's id. */
    public static String partName(Component c) {
        if (c instanceof LabelComponent l) return l.text().getString();
        if (c instanceof ItemComponent ic) return "[" + Registries.ITEM.getId(ic.stack().getItem()).getPath() + "]";
        if (c instanceof Icon i) return "<" + i.id.getPath().replace("textures/gui/icons16/", "").replace(".png", "") + ">";
        return c.getClass().getSimpleName();
    }

    private static void collectParts(ParentComponent p, List<Component> out) {
        for (var c : p.children()) {
            if (c instanceof ParentComponent pc) collectParts(pc, out);
            else out.add(c);
        }
    }

    /** The bar itself (for the harness). */
    public FlowLayout bar() {
        return statusBar;
    }

    private static String materialSummary(EditorState state) {
        String raw = state.clickReplaceActive ? state.clickReplaceMaterial : state.brushBlock;
        if (raw == null || raw.isBlank()) raw = "stone";
        return raw.replace("minecraft:", "");
    }

    /** 현재 arm 된 뷰포트 도구 요약. arm 안 됐으면 null. */
    private static String activeToolSummary(EditorState state) {
        String t = state.activeTool;
        if ((t == null || t.isBlank()) && state.builderTool != null && !state.builderTool.isEmpty()) {
            return "Builder: " + state.builderTool;
        }
        if (t == null || t.isBlank()) return null;
        return switch (t) {
            case "shape" -> "Shape: " + state.shapePreviewType + " r" + Math.max(1, state.shapePreviewRadius);
            case "left_brush" -> "Brush: " + state.brushType + " r" + Math.max(1, state.brushRadius);
            case "box_select" -> "Drag Select: " + (state.selectionMode == null ? "cuboid" : state.selectionMode);
            case "wand" -> "Wand";
            case "sculpt" -> "Sculpt";
            case "biome_paint" -> "Biome";
            case "tree_plant" -> "Tree";
            case "clentaminator" -> "Clentaminator: " + state.clentMode + " r" + state.clentRadius;
            default -> t.startsWith("sel_pos") ? ("Pos" + t.substring(7)) : t;
        };
    }

    private static String shortText(String text, int maxLen) {
        if (text == null || text.isEmpty()) return "-";
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 1) + "…";
    }
}
