package dev.buildpali.gui.platform.fabric.v1_21_1.client.hud;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

import java.util.List;

/**
 * Minimal 1st-person HUD strip above the hotbar showing the active builder tool mode
 * and enabled CapabilityState / Symmetry flags.
 */
public final class FirstPersonBuilderHud {

    private FirstPersonBuilderHud() {}

    public static void register() {
        HudRenderCallback.EVENT.register(FirstPersonBuilderHud::render);
    }

    static String buildStatusLine(FirstPersonToolMode.Mode mode, List<String> tags) {
        if (mode == FirstPersonToolMode.Mode.NONE && (tags == null || tags.isEmpty())) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (mode != FirstPersonToolMode.Mode.NONE) {
            sb.append('[').append(FirstPersonToolMode.getActiveModeDisplayText().getString()).append(']');
        }
        if (tags != null && !tags.isEmpty()) {
            if (sb.length() > 0) sb.append("  ");
            sb.append(String.join(" | ", tags));
        }
        return sb.toString();
    }

    private static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null || mc.currentScreen != null) return;
        if (mc.options.hudHidden) return;

        FirstPersonToolMode.Mode mode = FirstPersonToolMode.getActive();
        List<String> tags = FirstPersonToolMode.getActiveCapabilityTags();
        String line = buildStatusLine(mode, tags);
        if (line.isEmpty()) return;

        TextRenderer tr = mc.textRenderer;
        int screenW = mc.getWindow().getScaledWidth();
        int screenH = mc.getWindow().getScaledHeight();

        int textW = tr.getWidth(line);
        int padX = 6;
        int boxW = textW + padX * 2;
        int boxH = 14;
        int x = (screenW - boxW) / 2;
        int y = screenH - 58;

        int bgColor = EditorStyle.withAlpha(EditorStyle.get(EditorStyle.Token.POPUP_BG), 0xC8);
        int borderColor = EditorStyle.get(EditorStyle.Token.BORDER);
        int textColor = mode != FirstPersonToolMode.Mode.NONE
                ? EditorStyle.get(EditorStyle.Token.ACCENT)
                : EditorStyle.get(EditorStyle.Token.TEXT);

        ctx.fill(x, y, x + boxW, y + boxH, bgColor);
        ctx.drawBorder(x, y, boxW, boxH, borderColor);
        ctx.drawText(tr, line, x + padX, y + 3, textColor, !EditorStyle.isLightTheme());
    }
}
