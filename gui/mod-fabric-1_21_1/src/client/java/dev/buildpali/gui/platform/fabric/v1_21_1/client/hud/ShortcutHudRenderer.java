package dev.buildpali.gui.platform.fabric.v1_21_1.client.hud;

import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Canvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * 게임 화면 단축키 HUD 오버레이.
 *
 * <p>GUI가 닫혀 있을 때 화면 좌측 하단에 BuildPali 단축키를 표시한다.
 * Axiom의 "tool hint" 기능과 동일한 UX.</p>
 */
public final class ShortcutHudRenderer {

    private ShortcutHudRenderer() {}

    /**
     * 화면 좌측 하단에 단축키 힌트를 렌더링한다.
     * {@link EditorHudRenderer#render(DrawContext, int, int)} 와 함께 호출.
     */
    public static void render(DrawContext context, int screenW, int screenH) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen != null) return;
        if (client.player == null) return;

        TextRenderer tr = client.textRenderer;
        if (tr == null) return;

        EditorState f = EditorState.get();

        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        String grabKey = GuiEventHandler.getGrabKeyName();
        String objectGrabKey = "-".equals(grabKey) ? "-" : "Shift+" + grabKey;

        record Shortcut(String key, String desc, boolean active) {}

        Shortcut[] shortcuts = {
            new Shortcut(GuiEventHandler.getOpenGuiKeyName(),                      Text.translatable("gui.shortcut.open_gui").getString(),      false),
            new Shortcut(GuiEventHandler.getEditorCameraKeyName(),                 Text.translatable("gui.shortcut.editor_cam").getString(),    EditorCameraManager.isActive()),
            new Shortcut(grabKey,                                                  Text.translatable("gui.shortcut.face_grab").getString(),     SelectionGrabHandler.isGrabbing()),
            new Shortcut(objectGrabKey,                                            Text.translatable("gui.shortcut.object_grab").getString(),   SelectionGrabHandler.isObjectGrabbing()),
            new Shortcut(GuiEventHandler.getBuilderContextKeyName(),               Text.translatable("gui.shortcut.radial_menu").getString(),   f.radialOpen),
            new Shortcut(GuiEventHandler.getEyedropperKeyName(),                   Text.translatable("gui.shortcut.eyedropper").getString(),    f.eyedropperActive),
            new Shortcut(km.getCompactDisplay("add_selection"),                    Text.translatable("gui.shortcut.add_selection").getString(), false),
            new Shortcut(km.getPresetRangeDisplay("tool_preset_1", "tool_preset_5"), Text.translatable("gui.shortcut.tool_preset").getString(), false),
        };

        // 패널 크기 계산 (사용자 커스텀 키 길이에 맞춰 열 너비 자동 확장)
        int lineH  = 11;
        int padX   = 5, padY = 4;
        int colW   = 120;
        for (Shortcut s : shortcuts) {
            colW = Math.max(colW, tr.getWidth(s.key()) + 3 + tr.getWidth(s.desc()) + 8);
        }
        int panelW = colW * 2 + padX * 2;
        int panelH = padY * 2 + lineH * ((shortcuts.length + 1) / 2) + 2;
        int px = 6;
        int py = screenH - panelH - 6;

        // 배경
        context.fill(px - 1, py - 1, px + panelW + 1, py + panelH + 1, EditorStyle.get(EditorStyle.Token.BORDER));
        context.fill(px, py, px + panelW, py + panelH, Canvas.HUD_BACKDROP);

        // "BuildPali 단축키" 제목
        int cy = py + padY;
        int cx = px + padX;

        // 단축키들 (2열 배치)
        int accentCol = EditorStyle.get(EditorStyle.Token.ACCENT);
        int mutedCol  = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        for (int i = 0; i < shortcuts.length; i++) {
            Shortcut s = shortcuts[i];
            int col = i % 2;
            int row = i / 2;
            int x = cx + col * colW;
            int y = cy + row * lineH;

            int keyColor  = s.active() ? Semantic.SUCCESS : accentCol;
            int descColor = s.active() ? Semantic.SUCCESS : mutedCol;

            context.drawTextWithShadow(tr,
                s.key(), x, y, keyColor);
            context.drawTextWithShadow(tr,
                s.desc(), x + tr.getWidth(s.key()) + 3, y, descColor);
        }
    }
}
