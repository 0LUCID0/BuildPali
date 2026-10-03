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

    /**
     * The bar fits what it can, by importance, so nothing runs into anything on a small screen (it used to put all
     * of it in a row and let the middle guide overlap the coordinates): the selection, the tool in hand and the FPS
     * always; then the coordinates, the material, the snap and mirror, the AI state, and the mouse guide in the
     * middle - the last dropped first. Each kept item has its full text in its tooltip. The icons are glyphs the
     * game's font has (the emoji drew as boxes).
     */
    private void rebuild() {
        if (statusBar == null) return;
        statusBar.clearChildren();
        EditorState state = EditorState.get();
        MinecraftClient client = MinecraftClient.getInstance();
        var font = client.textRenderer;

        // the items, each with its importance (lower stays longer)
        String volumeText = state.hasSelection && !state.selectionSize.isBlank() ? state.selectionSize : "-";
        int shaped = SelectionShapeStore.size();
        if (state.hasSelection && shaped > 0) {
            // a magic / union / sphere selection: count its blocks, not its box's
            int cut = volumeText.indexOf(" (");
            String dims = cut > 0 ? volumeText.substring(0, cut) : volumeText;
            volumeText = dims + " (" + GuiText.tr("gui.server_parser.blocks_count", shaped).getString() + ")";
        }
        String toolSummary = activeToolSummary(state);
        int fps = client != null ? client.getCurrentFps() : 60;
        boolean aiBusy = state.hasActiveJob() && state.activeJob.toLowerCase().contains("ai");
        String coords = null;
        int px = 0, py = 0, pz = 0;
        if (client != null && client.player != null) {
            px = (int) Math.floor(client.player.getX());
            py = (int) Math.floor(client.player.getY());
            pz = (int) Math.floor(client.player.getZ());
            coords = String.format("@ %d,%d,%d", px, py, pz);
        }

        int width = statusBar.width() > 0 ? statusBar.width() : (client != null ? client.getWindow().getScaledWidth() : 480);
        int room = width - 12;   // the padding
        final int gap = 8;
        String sel = "▣ " + shortText(volumeText, 14);
        String tool = toolSummary == null ? null : "▸ " + toolSummary;
        String fpsText = fps + " FPS";
        int must = font.getWidth(sel) + font.getWidth(fpsText) + gap + (tool == null ? 0 : font.getWidth(tool) + gap);
        if (tool != null && must > room) {   // even the tool's name too long: its short form
            tool = "▸ " + shortText(toolSummary, Math.max(6, toolSummary.length() / 2));
            must = font.getWidth(sel) + font.getWidth(fpsText) + gap + font.getWidth(tool) + gap;
        }
        String mat = "■ " + shortText(materialSummary(state), 12);
        String snap = "⇄ " + transformSummary(state);
        Text ai = aiBusy ? Text.translatable("gui.statusbar.ai_busy") : Text.translatable("gui.statusbar.ai_idle");
        Text guide = Text.translatable("gui.status.mouse_guide_label");
        // what more fits, in order: coords, material, snap, AI, guide
        int used = must;
        boolean showCoords = coords != null && (used += font.getWidth(coords) + gap) <= room;
        if (!showCoords && coords != null) used -= font.getWidth(coords) + gap;
        boolean showMat = (used += font.getWidth(mat) + gap) <= room;
        if (!showMat) used -= font.getWidth(mat) + gap;
        boolean showSnap = (used += font.getWidth(snap) + gap) <= room;
        if (!showSnap) used -= font.getWidth(snap) + gap;
        boolean showAi = (used += font.getWidth(ai) + gap) <= room;
        if (!showAi) used -= font.getWidth(ai) + gap;
        boolean showGuide = used + font.getWidth(guide) + 2 * gap <= room;

        // 1. left: the selection, the material, snap and mirror, the tool
        FlowLayout leftGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        leftGroup.verticalAlignment(VerticalAlignment.CENTER);
        leftGroup.gap(gap);
        var selLabel = Components.label(Text.literal(sel));
        selLabel.color(Color.ofArgb(state.hasSelection ? 0xFFA5B4FC : 0xFF71717A));
        tooltip(selLabel, Text.translatable("gui.status.selection_tooltip", state.hasSelection ? volumeText : Text.translatable("gui.status.no_selection").getString()));
        leftGroup.child(w(selLabel));
        if (showMat) {
            var matLabel = Components.label(Text.literal(mat));
            matLabel.color(Color.ofArgb(0xFFE2E8F0));
            tooltip(matLabel, Text.translatable("gui.status.material_tooltip", materialSummary(state)));
            leftGroup.child(w(matLabel));
        }
        if (showSnap) {
            var transLabel = Components.label(Text.literal(snap));
            transLabel.color(Color.ofArgb(0xFF86EFAC));
            tooltip(transLabel, Text.translatable("gui.status.transform_tooltip"));
            leftGroup.child(w(transLabel));
        }
        if (tool != null) {   // the tool in hand (Axiom's badge)
            var toolLabel = Components.label(Text.literal(tool));
            toolLabel.color(Color.ofArgb(0xFFFACC15));
            tooltip(toolLabel, Text.literal(toolSummary).append("\n").append(Text.translatable("gui.status.active_tool_tooltip")));
            leftGroup.child(w(toolLabel));
        }
        statusBar.child(leftGroup);

        // 2. middle: the mouse and key guide, when there's room for it
        FlowLayout centerGroup = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        centerGroup.verticalAlignment(VerticalAlignment.CENTER);
        centerGroup.horizontalAlignment(HorizontalAlignment.CENTER);
        if (showGuide) {
            var hintLabel = Components.label(guide);
            tooltip(hintLabel, Text.translatable("gui.status.mouse_guide_tooltip"));
            centerGroup.child(w(hintLabel));
        }
        statusBar.child(centerGroup);

        // 3. right: the coordinates, the FPS, the AI state
        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        rightGroup.horizontalAlignment(HorizontalAlignment.RIGHT);
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.gap(gap);
        if (showCoords) {
            var coordLabel = Components.label(Text.literal(coords));
            coordLabel.color(Color.ofArgb(0xFFCBD5E1));
            tooltip(coordLabel, GuiText.tr("gui.statusbar.coords_tooltip", px, py, pz));
            rightGroup.child(w(coordLabel));
        }
        var fpsLabel = Components.label(Text.literal(fpsText));
        fpsLabel.color(Color.ofArgb(fps >= 45 ? 0xFF86EFAC : 0xFFF87171));
        rightGroup.child(w(fpsLabel));
        if (showAi) {
            var aiLabel = Components.label(ai);
            aiLabel.color(Color.ofArgb(aiBusy ? 0xFFF472B6 : 0xFFC084FC));
            tooltip(aiLabel, Text.translatable("gui.statusbar.ai_status_tooltip", (aiBusy ? Text.translatable("gui.statusbar.ai_busy_desc").getString() : Text.translatable("gui.statusbar.ai_idle_desc").getString())));
            rightGroup.child(w(aiLabel));
        }
        statusBar.child(rightGroup);
    }

    /** The bar's labels as laid out (for the harness). */
    public java.util.List<io.wispforest.owo.ui.component.LabelComponent> labels() {
        java.util.List<io.wispforest.owo.ui.component.LabelComponent> out = new java.util.ArrayList<>();
        if (statusBar != null) collectLabels(statusBar, out);
        return out;
    }

    /** The bar itself (for the harness). */
    public FlowLayout bar() {
        return statusBar;
    }

    private static void collectLabels(io.wispforest.owo.ui.core.ParentComponent p, java.util.List<io.wispforest.owo.ui.component.LabelComponent> out) {
        for (var c : p.children()) {
            if (c instanceof io.wispforest.owo.ui.component.LabelComponent l) out.add(l);
            else if (c instanceof io.wispforest.owo.ui.core.ParentComponent pc) collectLabels(pc, out);
        }
    }

    /** What the bar shows at this width (for the harness): the items kept, in order. */
    public java.util.List<String> shownItems() {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (statusBar == null) return out;
        collect(statusBar, out);
        return out;
    }

    private static void collect(io.wispforest.owo.ui.core.ParentComponent p, java.util.List<String> out) {
        for (var c : p.children()) {
            if (c instanceof io.wispforest.owo.ui.component.LabelComponent l) out.add(l.text().getString());
            else if (c instanceof io.wispforest.owo.ui.core.ParentComponent pc) collect(pc, out);
        }
    }

    private static String targetSummary(EditorState state) {
        if (state.clickReplaceActive) return "face";
        if (state.hasSelection) return "region";
        if (state.brushActive) return "brush";
        if (state.clipboardPreviewActive) return "clipboard";
        return "block";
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
            return "Builder ▸ " + state.builderTool;
        }
        if (t == null || t.isBlank()) return null;
        return switch (t) {
            case "shape" -> "Shape ▸ " + state.shapePreviewType + " r" + Math.max(1, state.shapePreviewRadius);
            case "left_brush" -> "Brush ▸ " + state.brushType + " r" + Math.max(1, state.brushRadius);
            case "box_select" -> "Box Select ▸ drag";
            case "wand" -> "Wand";
            case "sculpt" -> "Sculpt";
            case "biome_paint" -> "Biome";
            case "tree_plant" -> "Tree";
            case "clentaminator" -> "Clentaminator ▸ " + state.clentMode + " r" + state.clentRadius;
            case "mesh_deform" -> "Terrain ▸ " + state.meshDeformOp;
            default -> t.startsWith("sel_pos") ? ("Pos" + t.substring(7)) : t;
        };
    }

    private static String transformSummary(EditorState state) {
        String snap = state.selectedGridSnap > 0 ? ("S" + state.selectedGridSnap) : "S0";
        if (state.anyMirror()) {
            return state.mirrorSummary() + " " + snap;
        }
        return snap;
    }

    private static String shortText(String text, int maxLen) {
        if (text == null || text.isEmpty()) return "-";
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 1) + "…";
    }
}
