package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;

/**
 * 🎯 인스크린 방사형 파이 메뉴 모달 (BuildPaliRadialMenuModal)
 *
 * <p>바닐라 Screen 전환 없이 3D 뷰포트 위에서 직접 동작하여
 * 카메라 시점 및 도크 패널을 파괴하지 않고, 8방향 퀵 도구(선택, 브러시, 도형, 패턴, 마스크, 히스토리 등)를
 * 마우스 제스처 또는 숫자키(1~8)로 즉시 활성화하는 차세대 인스크린 원형 메뉴입니다.</p>
 */
public final class BuildPaliRadialMenuModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private static final int RADIUS = 92;
    private static final int ITEM_R = 26;
    private static final int CENTER_R = 22;

    private static final String[] PANEL_KEYS = {"sel", "shape", "ops", "brush", "pat", "mask", "hist", "set"};
    /** The wedges' icons (16px textures: the emoji they replaced came from the unicode font and broke at GUI scale 1). */
    private static final net.minecraft.util.Identifier[] ICONS = {
        PanelIcons.of(DockablePanel.PanelType.SELECTION), PanelIcons.of(DockablePanel.PanelType.SHAPE),
        PanelIcons.of(DockablePanel.PanelType.OPERATIONS), PanelIcons.of(DockablePanel.PanelType.BRUSH),
        PanelIcons.of(DockablePanel.PanelType.PATTERN), PanelIcons.of(DockablePanel.PanelType.MASK),
        PanelIcons.of(DockablePanel.PanelType.HISTORY), PanelIcons.of(DockablePanel.PanelType.SETTINGS)};
    private static final String[] LABEL_KEYS = {
            "gui.radial.sel", "gui.radial.shape", "gui.radial.ops", "gui.radial.brush",
            "gui.radial.pat", "gui.radial.mask", "gui.radial.hist", "gui.radial.set"
    };

    private static final int[] OFFSET_X = new int[8];
    private static final int[] OFFSET_Y = new int[8];

    static {
        for (int i = 0; i < 8; i++) {
            double angle = Math.toRadians(i * 45.0 - 90.0);
            OFFSET_X[i] = (int) Math.round(Math.cos(angle) * RADIUS);
            OFFSET_Y[i] = (int) Math.round(Math.sin(angle) * RADIUS);
        }
    }

    private FlowLayout overlay;
    private int hoveredIndex = -1;
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliRadialMenuModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
    }

    public FlowLayout buildModal() {
        int sw = 854, sh = 480;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) {
            sw = win.getScaledWidth();
            sh = win.getScaledHeight();
        }

        overlay = dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer.screenOverlay();
        overlay.positioning(Positioning.absolute(0, 0));
        overlay.surface(Surface.BLANK); // ScreenDimRenderer handles dimming
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.CENTER);
        ignoreFirstBackdropClick = true;

        final int centerX = sw / 2;
        final int centerY = sh / 2;

        // 키보드 내비게이션 (Esc: 닫기, 1~8: 즉시 선택, Enter: 호버 선택)
        overlay.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeModal();
                return true;
            }
            if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_8) {
                activateItem(keyCode - GLFW.GLFW_KEY_1);
                return true;
            }
            if (keyCode >= GLFW.GLFW_KEY_KP_1 && keyCode <= GLFW.GLFW_KEY_KP_8) {
                activateItem(keyCode - GLFW.GLFW_KEY_KP_1);
                return true;
            }
            if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && hoveredIndex >= 0 && hoveredIndex < 8) {
                activateItem(hoveredIndex);
                return true;
            }
            return false;
        });

        // 마우스 호버 및 클릭 감지
        overlay.mouseDown().subscribe((mx, my, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }

            int hit = getHoveredItem((int) mx, (int) my, centerX, centerY);
            if (hit >= 0 && hit < 8) {
                activateItem(hit);
                return true;
            }

            closeModal();
            return true;
        });

        // 원형 서피스 렌더러
        FlowLayout radialWheel = dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer.screenOverlay();
        radialWheel.surface((context, component) -> {
            var mc = MinecraftClient.getInstance();
            if (mc == null) return;
            var tr = mc.textRenderer;

            double mouseX = mc.mouse.getX() * (double) mc.getWindow().getScaledWidth() / (double) mc.getWindow().getWidth();
            double mouseY = mc.mouse.getY() * (double) mc.getWindow().getScaledHeight() / (double) mc.getWindow().getHeight();
            hoveredIndex = getHoveredItem((int) mouseX, (int) mouseY, centerX, centerY);

            // 1. 중앙 연결 링 라인 및 베이스 원
            fillCircle(context, centerX, centerY, RADIUS + 32, 0x55000000);
            drawCircleBorder(context, centerX, centerY, RADIUS, 0x884B5563);

            // 2. 8방향 아이템 슬롯 렌더링
            for (int i = 0; i < 8; i++) {
                int ix = centerX + OFFSET_X[i];
                int iy = centerY + OFFSET_Y[i];
                boolean hovered = (i == hoveredIndex);

                // 슬롯 배경 원
                int bgColor = hovered ? 0xFF2563EB : 0xDD1F2937;
                int borderColor = hovered ? 0xFF93C5FD : 0xFF4B5563;
                fillCircle(context, ix, iy, ITEM_R, bgColor);
                drawCircleBorder(context, ix, iy, ITEM_R, borderColor);

                // 아이콘
                GuiIconResources.draw(context, ICONS[i], ix - 8, iy - 17, 0xFFFFFFFF);   // above the label at iy + 2

                // 라벨 텍스트 (다국어화)
                String label = Text.translatable(LABEL_KEYS[i]).getString();
                int lblW = tr.getWidth(label);
                int lblColor = hovered ? 0xFFFFFFFF : 0xFFD1D5DB;
                context.drawText(tr, label, ix - lblW / 2, iy + 2, lblColor, false);
            }

            // 3. 중앙 허브 원
            int centerBg = (hoveredIndex == -1) ? 0xEE111827 : 0xDD1F2937;
            fillCircle(context, centerX, centerY, CENTER_R, centerBg);
            drawCircleBorder(context, centerX, centerY, CENTER_R, 0xFF3B82F6);
            String centerDot = "●";
            context.drawText(tr, centerDot, centerX - tr.getWidth(centerDot) / 2, centerY - 4, 0xFF38BDF8, false);
        });

        overlay.child(radialWheel);
        return overlay;
    }

    private int getHoveredItem(int mx, int my, int cx, int cy) {
        int dx = mx - cx;
        int dy = my - cy;
        if (dx * dx + dy * dy < CENTER_R * CENTER_R) {
            return -1; // 중앙 원 내부
        }

        for (int i = 0; i < 8; i++) {
            int ix = cx + OFFSET_X[i];
            int iy = cy + OFFSET_Y[i];
            int distSq = (mx - ix) * (mx - ix) + (my - iy) * (my - iy);
            if (distSq <= (ITEM_R + 4) * (ITEM_R + 4)) {
                return i;
            }
        }
        return -1;
    }

    private void activateItem(int index) {
        if (index < 0 || index >= PANEL_KEYS.length) return;
        playClickSound();
        String panelKey = PANEL_KEYS[index];
        closeModal();
        if (mainScreen != null) {
            BuildPaliSubScreenRouter.routeToPanel(mainScreen, panelKey);
        }
    }

    private static void fillCircle(OwoUIDrawContext ctx, int cx, int cy, int r, int color) {
        int rSq = r * r;
        for (int dy = -r; dy <= r; dy++) {
            int hw = (int) Math.sqrt(rSq - dy * dy);
            ctx.fill(cx - hw, cy + dy, cx + hw, cy + dy + 1, color);
        }
    }

    private static void drawCircleBorder(OwoUIDrawContext ctx, int cx, int cy, int r, int color) {
        int steps = 36;
        for (int i = 0; i < steps; i++) {
            double angle = (i * 2.0 * Math.PI) / steps;
            int x1 = cx + (int) Math.round(r * Math.cos(angle));
            int y1 = cy + (int) Math.round(r * Math.sin(angle));
            ctx.fill(x1, y1, x1 + 1, y1 + 1, color);
        }
    }

    public void closeModal() {
        playClickSound();
        if (onClose != null) onClose.run();
    }

    private void playClickSound() {
        var mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }
}
