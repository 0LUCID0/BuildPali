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
 * 📊 하단 상태 표시줄 관리자 (Bottom Status Bar Manager)
 * 에디터 하단에 선택 영역 크기, 좌표, 뷰포트 FPS, 툴 상태를 정밀하게 렌더링한다.
 */
public class BuildPaliStatusBar {

    private static final int STATUS_H = 22;
    private static final int C_STATUS_BG = 0xFF141416;

    public FlowLayout createStatusBar() {
        FlowLayout statusBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(STATUS_H));
        statusBar.surface(Surface.flat(C_STATUS_BG));
        statusBar.padding(Insets.of(2, 8, 2, 8));
        statusBar.verticalAlignment(VerticalAlignment.CENTER);

        EditorState state = EditorState.get();

        // ── 1. [좌측 상태] 선택 영역 & 현재 좌표 정보 ──
        FlowLayout leftGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill(100));
        leftGroup.verticalAlignment(VerticalAlignment.CENTER);
        leftGroup.gap(12);

        String selText = state.hasSelection ? "📍 선택 영역: " + state.selectionSize : "📍 선택 영역: 없음";
        leftGroup.child(Components.label(Text.literal(selText)).color(Color.ofArgb(0xFFCCCCCC)));

        if (!state.pos1.isEmpty()) {
            leftGroup.child(Components.label(Text.literal("P1: " + state.pos1)).color(Color.ofArgb(0xFF4A9EFF)));
        }
        if (!state.pos2.isEmpty()) {
            leftGroup.child(Components.label(Text.literal("P2: " + state.pos2)).color(Color.ofArgb(0xFF55FF55)));
        }

        statusBar.child(leftGroup);

        // ── 2. [중앙 빈 공간 Flex Spacer] ──
        FlowLayout spacer = Containers.horizontalFlow(Sizing.fill(), Sizing.fill(100));
        statusBar.child(spacer);

        // ── 3. [우측 상태] 렌더링 FPS & 툴체인 정보 ──
        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.content(), Sizing.fill(100));
        rightGroup.horizontalAlignment(HorizontalAlignment.RIGHT);
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.gap(10);

        MinecraftClient client = MinecraftClient.getInstance();
        int fps = client != null ? client.getCurrentFps() : 60;
        rightGroup.child(Components.label(Text.literal("⚡ FPS: " + fps)).color(Color.ofArgb(0xFF888888)));
        rightGroup.child(Components.label(Text.literal("🛠️ BuildPali 1.21.1 Client")).color(Color.ofArgb(0xFF357ABD)));

        statusBar.child(rightGroup);

        return statusBar;
    }
}
