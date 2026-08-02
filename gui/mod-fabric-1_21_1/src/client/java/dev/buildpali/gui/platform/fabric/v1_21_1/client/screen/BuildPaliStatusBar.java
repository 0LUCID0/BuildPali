package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/**
 * 📊 하단 전용 상태 표시줄 관리자 (Bottom Status Bar Manager)
 * 3D 뷰포트 캔버스 위를 더럽히지 않고, 모든 정보(선택영역, P1/P2 좌표, 렌즈/스케일, FPS)를 
 * 오직 하단바 영역으로만 통합하여 깔끔하게 렌더링한다.
 */
public class BuildPaliStatusBar {

    private static final int STATUS_H = 22;
    private static final int C_STATUS_BG = 0xFF141416;
    private static final int REFRESH_MS = 250;

    private FlowLayout statusBar;
    private long lastRefreshMs = 0;

    public FlowLayout createStatusBar() {
        statusBar = Containers.horizontalFlow(Sizing.fill(), Sizing.fixed(STATUS_H));
        statusBar.surface(Surface.flat(C_STATUS_BG));
        statusBar.padding(Insets.of(2, 8, 2, 8));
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

        FlowLayout leftGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        leftGroup.verticalAlignment(VerticalAlignment.CENTER);
        leftGroup.gap(8);

        String volume = state.hasSelection && !state.selectionSize.isBlank() ? state.selectionSize : "-";
        leftGroup.child(Components.label(Text.literal("📦 " + shortText(volume, 20))).color(Color.ofArgb(0xFFCCCCCC)));

        leftGroup.child(Components.label(Text.literal("🎯 " + targetSummary(state))).color(Color.ofArgb(0xFF9BD4FF)));
        leftGroup.child(Components.label(Text.literal("🧱 " + shortText(materialSummary(state), 12))).color(Color.ofArgb(0xFFE5E5E5)));
        leftGroup.child(Components.label(Text.literal("↔ " + transformSummary(state))).color(Color.ofArgb(0xFF8ED58E)));
        statusBar.child(leftGroup);

        FlowLayout spacer = Containers.horizontalFlow(Sizing.fill(), Sizing.fill());
        statusBar.child(spacer);

        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        rightGroup.horizontalAlignment(HorizontalAlignment.RIGHT);
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.gap(8);

        String clip = state.clipboardPreviewActive
                ? (state.clipboardW + "×" + state.clipboardH + "×" + state.clipboardD)
                : "-";
        rightGroup.child(Components.label(Text.literal("📋 " + clip)).color(Color.ofArgb(0xFFB4E6B4)));

        int pendingJobs = state.getPendingJobs().size() + (state.hasActiveJob() ? 1 : 0);
        rightGroup.child(Components.label(Text.literal("⏱ " + pendingJobs)).color(Color.ofArgb(0xFFFFD38A)));

        MinecraftClient client = MinecraftClient.getInstance();
        int fps = client != null ? client.getCurrentFps() : 60;
        rightGroup.child(Components.label(Text.literal("⚡ " + fps)).color(Color.ofArgb(0xFFA6A6A6)));
        rightGroup.child(Components.label(Text.literal("🧠 " + aiSummary(state))).color(Color.ofArgb(0xFFB997FF)));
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

    private static String transformSummary(EditorState state) {
        String mirror = state.anyMirror() ? state.mirrorSummary() : "-";
        String snap = state.selectedGridSnap > 0 ? ("S" + state.selectedGridSnap) : "S0";
        return mirror + " " + snap;
    }

    private static String aiSummary(EditorState state) {
        if (state.hasActiveJob() && state.activeJob.toLowerCase().contains("ai")) return "run";
        return "idle";
    }

    private static String shortText(String text, int maxLen) {
        if (text == null || text.isEmpty()) return "-";
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 1) + "…";
    }
}
