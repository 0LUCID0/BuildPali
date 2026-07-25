package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 사이드바 UI 관리자 (Activity Sidebar & Dock Manager)
 * SRP 원칙에 따라 좌/우 30px 액티비티 바 및 접이식 독 컨테이너(Left/Right Dock)를 독립 관리한다.
 */
public class BuildPaliActivitySidebar {

    private static final int LEFT_W = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private static final int RIGHT_W = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
    private static final int C_TAB_BAR = 0xFF121212;
    private static final int C_BG_DARK = 0xFF161616;

    private FlowLayout leftDockContainer;
    private FlowLayout rightDockContainer;
    private boolean isLeftDockCollapsed = false;
    private boolean isRightDockCollapsed = false;

    public FlowLayout createLeftActivityBar() {
        FlowLayout leftActivityBar = Containers.verticalFlow(Sizing.fixed(30), Sizing.fill(100));
        leftActivityBar.surface(Surface.flat(C_TAB_BAR));
        leftActivityBar.padding(Insets.of(4, 3, 4, 3));
        leftActivityBar.gap(4);

        var btnTools = iconBtn("🛠️", "도구함 (Tools)", b -> toggleLeftDock());
        var btnPalette = iconBtn("🎨", "팔레트 (Palette)", b -> toggleLeftDock());
        var btnWorld = iconBtn("🗺️", "월드 속성 (World)", b -> toggleLeftDock());
        var btnSettings = iconBtn("⚙️", "설정 (Settings)", b -> toggleLeftDock());

        leftActivityBar.child(w(btnTools));
        leftActivityBar.child(w(btnPalette));
        leftActivityBar.child(w(btnWorld));
        leftActivityBar.child(w(btnSettings));
        return leftActivityBar;
    }

    public FlowLayout createRightActivityBar() {
        FlowLayout rightActivityBar = Containers.verticalFlow(Sizing.fixed(30), Sizing.fill(100));
        rightActivityBar.surface(Surface.flat(C_TAB_BAR));
        rightActivityBar.padding(Insets.of(4, 3, 4, 3));
        rightActivityBar.gap(4);

        var btnAi = iconBtn("🤖", "AI Copilot", b -> toggleRightDock());
        var btnClip = iconBtn("📋", "클립보드", b -> toggleRightDock());
        var btnHist = iconBtn("📜", "히스토리", b -> toggleRightDock());
        var btnHelp = iconBtn("❓", "도움말", b -> toggleRightDock());

        rightActivityBar.child(w(btnAi));
        rightActivityBar.child(w(btnClip));
        rightActivityBar.child(w(btnHist));
        rightActivityBar.child(w(btnHelp));
        return rightActivityBar;
    }

    public FlowLayout createLeftDockContainer() {
        leftDockContainer = Containers.verticalFlow(Sizing.fixed(LEFT_W), Sizing.fill(100));
        leftDockContainer.surface(Surface.flat(C_BG_DARK)).padding(Insets.of(0));
        return leftDockContainer;
    }

    public FlowLayout createRightDockContainer() {
        rightDockContainer = Containers.verticalFlow(Sizing.fixed(RIGHT_W), Sizing.fill(100));
        rightDockContainer.surface(Surface.flat(C_BG_DARK)).padding(Insets.of(0));
        return rightDockContainer;
    }

    public void toggleLeftDock() {
        isLeftDockCollapsed = !isLeftDockCollapsed;
        if (leftDockContainer != null) {
            leftDockContainer.sizing(isLeftDockCollapsed ? Sizing.fixed(0) : Sizing.fixed(LEFT_W), Sizing.fill(100));
        }
    }

    public void toggleRightDock() {
        isRightDockCollapsed = !isRightDockCollapsed;
        if (rightDockContainer != null) {
            rightDockContainer.sizing(isRightDockCollapsed ? Sizing.fixed(0) : Sizing.fixed(RIGHT_W), Sizing.fill(100));
        }
    }

    public FlowLayout getLeftDockContainer() { return leftDockContainer; }
    public FlowLayout getRightDockContainer() { return rightDockContainer; }

    private Component iconBtn(String icon, String tipText, java.util.function.Consumer<io.wispforest.owo.ui.component.ButtonComponent> onPress) {
        var btn = Components.button(Text.literal(icon), onPress::accept);
        size(btn, Sizing.fixed(24), Sizing.fixed(24));
        tooltip(btn, Text.literal(tipText));
        return (Component)(Object) btn;
    }
}
