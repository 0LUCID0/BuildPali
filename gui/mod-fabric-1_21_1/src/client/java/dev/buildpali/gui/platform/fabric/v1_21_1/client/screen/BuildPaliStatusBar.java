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

    private final String[] LENS_NAMES = { "35mm Wide", "50mm Standard", "85mm Telephoto", "Orthographic CAD" };

    public FlowLayout createStatusBar() {
        FlowLayout statusBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(STATUS_H));
        statusBar.surface(Surface.flat(C_STATUS_BG));
        statusBar.padding(Insets.of(2, 8, 2, 8));
        statusBar.verticalAlignment(VerticalAlignment.CENTER);

        EditorState state = EditorState.get();

        // ── 1. [좌측 그룹] 3D 선택 영역 및 좌표 ──
        FlowLayout leftGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill(100));
        leftGroup.verticalAlignment(VerticalAlignment.CENTER);
        leftGroup.gap(10);

        String selText = state.hasSelection ? "📍 선택 영역: " + state.selectionSize : "📍 선택 영역: 없음";
        leftGroup.child(Components.label(Text.literal(selText)).color(Color.ofArgb(0xFFCCCCCC)));

        if (!state.pos1.isEmpty()) {
            leftGroup.child(Components.label(Text.literal("P1: " + state.pos1)).color(Color.ofArgb(0xFF4A9EFF)));
        }
        if (!state.pos2.isEmpty()) {
            leftGroup.child(Components.label(Text.literal("P2: " + state.pos2)).color(Color.ofArgb(0xFF55FF55)));
        }
        statusBar.child(leftGroup);

        // ── 2. [중앙 스페이서] ──
        FlowLayout spacer = Containers.horizontalFlow(Sizing.fill(), Sizing.fill(100));
        statusBar.child(spacer);

        // ── 3. [우측 그룹] 카메라 렌즈/스케일, FPS, 툴체인 ──
        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill(100));
        rightGroup.horizontalAlignment(HorizontalAlignment.RIGHT);
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.gap(10);

        // 3-1. 카메라 렌즈 / CAD 스케일 상태
        String lensName = LENS_NAMES[Math.min(state.selectedLens, LENS_NAMES.length - 1)];
        rightGroup.child(Components.label(Text.literal("📷 렌즈: " + lensName)).color(Color.ofArgb(0xFFFFAA00)));

        // 3-2. FPS 및 모드
        MinecraftClient client = MinecraftClient.getInstance();
        int fps = client != null ? client.getCurrentFps() : 60;
        rightGroup.child(Components.label(Text.literal("⚡ FPS: " + fps)).color(Color.ofArgb(0xFF888888)));
        rightGroup.child(Components.label(Text.literal("🛠️ BuildPali 1.21.1")).color(Color.ofArgb(0xFF357ABD)));
        statusBar.child(rightGroup);

        return statusBar;
    }
}
