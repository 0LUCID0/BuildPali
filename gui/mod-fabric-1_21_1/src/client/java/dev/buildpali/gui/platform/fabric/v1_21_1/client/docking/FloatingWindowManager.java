package dev.buildpali.gui.platform.fabric.v1_21_1.client.docking;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.BPUI;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 🪟 BuildPali 차세대 플로팅 윈도우 스튜디오 매니저 (FloatingWindowManager)
 * AXIOM / Blender처럼 3D 뷰포트 위에서 사용자가 마우스로 드래그 이동/리사이징/최소화할 수 있는
 * 다중 플로팅 윈도우 레이어를 독립적으로 총괄 관리한다.
 */
@Environment(EnvType.CLIENT)
public final class FloatingWindowManager {

    private static final FloatingWindowManager INSTANCE = new FloatingWindowManager();

    public static FloatingWindowManager getInstance() {
        return INSTANCE;
    }

    public static class WindowState {
        public final String id;
        public final Text title;
        public int x;
        public int y;
        public int width;
        public int height;
        public boolean minimized = false;
        public boolean visible = true;
        public final FlowLayout content;
        public FlowLayout windowContainer;

        public WindowState(String id, Text title, int x, int y, int width, int height, FlowLayout content) {
            this.id = id;
            this.title = title;
            this.x = x;
            this.y = y;
            this.width = Math.max(180, width);
            this.height = Math.max(120, height);
            this.content = content;
        }
    }

    private final List<WindowState> activeWindows = new ArrayList<>();
    private WindowState activeDraggingWindow = null;
    private int dragStartX = 0;
    private int dragStartY = 0;
    private int windowStartX = 0;
    private int windowStartY = 0;

    private FloatingWindowManager() {}

    /**
     * 새로운 독립 플로팅 창을 뷰포트 위에 띄운다.
     */
    public FlowLayout createFloatingWindow(String id, Text title, int defaultW, int defaultH, FlowLayout content) {
        // 기존 창이 있으면 닫고 새로 생성
        closeWindow(id);

        int initX = Math.max(20, AdaptiveContainer.resolveWidth(0.05, 20, 100));
        int initY = Math.max(40, AdaptiveContainer.resolveHeight(0.10, 40, 150));

        WindowState state = new WindowState(id, title, initX, initY, defaultW, defaultH, content);
        FlowLayout frame = buildWindowFrame(state);
        state.windowContainer = frame;

        activeWindows.add(state);
        return frame;
    }

    private FlowLayout buildWindowFrame(WindowState state) {
        FlowLayout card = Containers.verticalFlow(Sizing.fixed(state.width), state.minimized ? Sizing.content() : Sizing.fixed(state.height));
        card.surface(Surface.flat(0xEE1A1A1C));
        card.padding(Insets.of(6));
        card.gap(4);
        card.positioning(Positioning.absolute(state.x, state.y));

        // 1. 타이틀 바 (드래그 핸들 + 최소화 + 닫기)
        FlowLayout titleBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        titleBar.verticalAlignment(VerticalAlignment.CENTER);

        var titleLbl = BPUI.label(state.title, UIThemeManager.getColor("accent"));
        titleBar.child(titleLbl);
        titleBar.child(Containers.horizontalFlow(Sizing.fill(), Sizing.content())); // 스페이서

        // 최소화 버튼
        var minBtn = BPUI.button(Text.literal(state.minimized ? "🗖" : "🗕"), 18, 16, b -> {
            state.minimized = !state.minimized;
            card.sizing(Sizing.fixed(state.width), state.minimized ? Sizing.content() : Sizing.fixed(state.height));
            if (state.content != null) {
                state.content.verticalSizing(state.minimized ? Sizing.fixed(0) : Sizing.fill(100));
            }
        });
        titleBar.child(minBtn);

        // 닫기 버튼
        var closeBtn = BPUI.button(Text.literal("✖"), 18, 16, b -> {
            closeWindow(state.id);
            if (card.parent() != null) {
                card.parent().removeChild(card);
            }
        });
        titleBar.child(closeBtn);

        // 타이틀 바 드래그 이벤트 구독
        titleBar.mouseDown().subscribe((mx, my, btn) -> {
            if (btn == 0) {
                activeDraggingWindow = state;
                dragStartX = (int) mx;
                dragStartY = (int) my;
                windowStartX = state.x;
                windowStartY = state.y;
                bringToFront(state);
                return true;
            }
            return false;
        });

        card.child(titleBar);
        card.child(BPUI.separator(0xFF2A2A2D));

        // 2. 바디 내용물
        if (state.content != null) {
            state.content.sizing(Sizing.fill(100), Sizing.fill(100));
            card.child(state.content);
        }

        return card;
    }

    public void updateDragging(int currentMouseX, int currentMouseY) {
        if (activeDraggingWindow != null && activeDraggingWindow.windowContainer != null) {
            int dx = currentMouseX - dragStartX;
            int dy = currentMouseY - dragStartY;

            activeDraggingWindow.x = Math.max(0, windowStartX + dx);
            activeDraggingWindow.y = Math.max(0, windowStartY + dy);
            activeDraggingWindow.windowContainer.positioning(Positioning.absolute(activeDraggingWindow.x, activeDraggingWindow.y));
        }
    }

    public void endDragging() {
        activeDraggingWindow = null;
    }

    public void bringToFront(WindowState state) {
        if (activeWindows.remove(state)) {
            activeWindows.add(state);
        }
    }

    public void closeWindow(String id) {
        activeWindows.removeIf(w -> w.id.equals(id));
    }

    public List<WindowState> getActiveWindows() {
        return Collections.unmodifiableList(activeWindows);
    }
}
