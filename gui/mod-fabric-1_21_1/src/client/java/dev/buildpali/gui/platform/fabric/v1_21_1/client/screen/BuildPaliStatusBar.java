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
            context.fill(x, y, x + w, y + 1, dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.SEPARATOR));
            // 메인 배경 (#141416)
            context.fill(x, y + 1, x + w, y + h, dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.STATUS_BAR_BG));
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

    private void rebuild() {
        if (statusBar == null) return;
        statusBar.clearChildren();
        EditorState state = EditorState.get();

        // 1. 좌측 영역: 선택영역, 블록 재질, 스냅/대칭
        FlowLayout leftGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        leftGroup.verticalAlignment(VerticalAlignment.CENTER);
        leftGroup.gap(8);

        String volumeText = state.hasSelection && !state.selectionSize.isBlank() ? state.selectionSize : "-";
        int shaped = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.size();
        if (state.hasSelection && shaped > 0) {
            // a magic / union / sphere selection: count its blocks, not its box's
            int cut = volumeText.indexOf(" (");
            String dims = cut > 0 ? volumeText.substring(0, cut) : volumeText;
            volumeText = dims + " (" + Text.translatable("gui.server_parser.blocks_count", shaped).getString() + ")";
        }
        var selLabel = Components.label(Text.literal("📐 " + shortText(volumeText, 14)));
        selLabel.color(Color.ofArgb(state.hasSelection ? 0xFFA5B4FC : 0xFF71717A));
        tooltip(selLabel, Text.translatable("gui.status.selection_tooltip", state.hasSelection ? volumeText : Text.translatable("gui.status.no_selection").getString()));
        leftGroup.child(w(selLabel));

        var matLabel = Components.label(Text.literal("🧱 " + shortText(materialSummary(state), 12)));
        matLabel.color(Color.ofArgb(0xFFE2E8F0));
        tooltip(matLabel, Text.translatable("gui.status.material_tooltip", materialSummary(state)));
        leftGroup.child(w(matLabel));

        var transLabel = Components.label(Text.literal("↔ " + transformSummary(state)));
        transLabel.color(Color.ofArgb(0xFF86EFAC));
        tooltip(transLabel, Text.translatable("gui.status.transform_tooltip"));
        leftGroup.child(w(transLabel));

        // 활성 뷰포트 도구 뱃지 (AXIOM 스타일: 현재 arm 된 도구 상시 표시)
        String toolSummary = activeToolSummary(state);
        if (toolSummary != null) {
            var toolLabel = Components.label(Text.literal("🖱 " + toolSummary));
            toolLabel.color(Color.ofArgb(0xFFFACC15));
            tooltip(toolLabel, Text.translatable("gui.status.active_tool_tooltip"));
            leftGroup.child(w(toolLabel));
        }

        statusBar.child(leftGroup);

        // 2. 중앙 영역: 핵심 마우스/키 조작 가이드 (DCC/AXIOM 스타일)
        FlowLayout centerGroup = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        centerGroup.verticalAlignment(VerticalAlignment.CENTER);
        centerGroup.horizontalAlignment(HorizontalAlignment.CENTER);

        var hintLabel = Components.label(Text.translatable("gui.status.mouse_guide_label"));
        tooltip(hintLabel, Text.translatable("gui.status.mouse_guide_tooltip"));
        centerGroup.child(w(hintLabel));

        statusBar.child(centerGroup);

        // 3. 우측 영역: 플레이어 좌표, FPS, AI 코파일럿 상태
        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        rightGroup.horizontalAlignment(HorizontalAlignment.RIGHT);
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.gap(8);

        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            int px = (int) Math.floor(client.player.getX());
            int py = (int) Math.floor(client.player.getY());
            int pz = (int) Math.floor(client.player.getZ());
            var coordLabel = Components.label(Text.literal(String.format("📍 %d,%d,%d", px, py, pz)));
            coordLabel.color(Color.ofArgb(0xFFCBD5E1));
            tooltip(coordLabel, Text.translatable("gui.statusbar.coords_tooltip", px, py, pz));
            rightGroup.child(w(coordLabel));
        }

        int fps = client != null ? client.getCurrentFps() : 60;
        var fpsLabel = Components.label(Text.literal("⚡ " + fps + " FPS"));
        fpsLabel.color(Color.ofArgb(fps >= 45 ? 0xFF86EFAC : 0xFFF87171));
        rightGroup.child(w(fpsLabel));

        boolean aiBusy = state.hasActiveJob() && state.activeJob.toLowerCase().contains("ai");
        var aiLabel = Components.label(aiBusy ? Text.translatable("gui.statusbar.ai_busy") : Text.translatable("gui.statusbar.ai_idle"));
        aiLabel.color(Color.ofArgb(aiBusy ? 0xFFF472B6 : 0xFFC084FC));
        tooltip(aiLabel, Text.translatable("gui.statusbar.ai_status_tooltip", (aiBusy ? Text.translatable("gui.statusbar.ai_busy_desc").getString() : Text.translatable("gui.statusbar.ai_idle_desc").getString())));
        rightGroup.child(w(aiLabel));

        statusBar.child(rightGroup);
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
            return "Builder ▸ " + state.builderTool + " (drag axis handle)";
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
