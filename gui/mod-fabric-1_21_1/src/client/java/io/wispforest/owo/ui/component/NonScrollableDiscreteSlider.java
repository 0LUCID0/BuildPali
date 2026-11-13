package io.wispforest.owo.ui.component;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * A {@link DiscreteSliderComponent} that only responds to mouse wheel scrolling
 * when explicitly focused (e.g. clicked by the user) AND currently hovered.
 * <p>
 * When unfocused or when the mouse is scrolling elsewhere, mouse scroll events pass through
 * to the parent {@link io.wispforest.owo.ui.container.ScrollContainer}, ensuring seamless panel
 * scrolling without accidental slider adjustments.
 * </p>
 */
public class NonScrollableDiscreteSlider extends DiscreteSliderComponent {

    public NonScrollableDiscreteSlider(Sizing horizontalSizing, double min, double max) {
        super(horizontalSizing, min, max);
    }

    public boolean isFocusedInHierarchy() {
        Component c = (Component) (Object) this;
        FocusHandler handler = c.focusHandler();
        return handler != null && handler.focused() == c;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Component c = (Component) (Object) this;
        FocusHandler handler = c.focusHandler();
        if (handler != null) {
            handler.focus(c, Component.FocusSource.MOUSE_CLICK);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!isFocusedInHierarchy()) {
            return false;
        }

        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN) {
            this.setFromDiscreteValue(this.discreteValue() - 1);
            return true;
        } else if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP) {
            this.setFromDiscreteValue(this.discreteValue() + 1);
            return true;
        } else if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
            Component c = (Component) (Object) this;
            FocusHandler handler = c.focusHandler();
            if (handler != null) {
                handler.focus(null, Component.FocusSource.KEYBOARD_CYCLE);
            }
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        // Only adjust slider value via scroll wheel if this component is actively focused AND hovered!
        // Unfocused scrolling passes through (returns false) so the parent scroll container scrolls smoothly.
        if (!isHovered() || !isFocusedInHierarchy()) {
            return false;
        }

        return super.onMouseScroll(mouseX, mouseY, amount);
    }

    @Override
    public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        int x = this.getX(), y = this.getY(), w = this.getWidth(), h = this.getHeight();
        if (w <= 4 || h <= 4) return;

        double frac = Math.max(0.0, Math.min(1.0, this.value));
        boolean hoverOrActive = this.isHovered() || isFocusedInHierarchy();

        int trackH = Math.min(6, Math.max(4, h - 8));
        int trackY = y + (h - trackH) / 2;
        int trackBg = EditorStyle.tone(EditorStyle.Token.WINDOW_BG, EditorStyle.Token.BORDER, 0.35f);
        int trackBorder = EditorStyle.get(hoverOrActive ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER);
        EditorStyle.drawChamferedFrame(context, x, trackY, w, trackH, trackBg, trackBorder, 0);

        int accent = EditorStyle.get(this.active ? EditorStyle.Token.ACCENT : EditorStyle.Token.BUTTON_DISABLED);
        int sheen = EditorStyle.blend(accent, EditorStyle.get(EditorStyle.Token.TEXT), 0.22f);
        EditorStyle.withPhysicalPixels(context, s -> {
            int pw = w * s, ph = trackH * s, px = x * s, py = trackY * s;
            int innerPw = Math.max(0, pw - 2);
            int fillPw = (int) Math.round(innerPw * frac);
            if (fillPw > 0 && ph >= 4) {
                context.fill(px + 1, py + 1, px + 1 + fillPw, py + ph - 1, accent);
                context.fill(px + 1, py + 1, px + 1 + fillPw, py + 2, sheen);
            }
        });

        int thumbW = EditorStyle.guiScale() >= 2 ? Math.min(7, Math.max(5, w / 9)) : Math.min(8, Math.max(5, w / 8));
        int thumbH = Math.min(h - 2, trackH + 6);
        int thumbX = x + (int) Math.round(Math.max(0, w - thumbW) * frac);
        int thumbY = y + (h - thumbH) / 2;
        int thumbBg = this.active
            ? EditorStyle.blend(EditorStyle.get(EditorStyle.Token.TEXT), accent, hoverOrActive ? 0.15f : 0.0f)
            : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        EditorStyle.drawChamferedFrame(context, thumbX, thumbY, thumbW, thumbH, thumbBg, trackBorder, 0);

        var msg = this.getMessage();
        if (msg != null && !msg.getString().isEmpty()) {
            var tr = MinecraftClient.getInstance().textRenderer;
            String s = msg.getString();
            int tw = tr.getWidth(s);
            context.drawText(tr, s, x + (w - tw) / 2, y + (h - 8) / 2,
                EditorStyle.get(EditorStyle.Token.TEXT), false);
        }
        if (isFocusedInHierarchy()) {
            EditorStyle.drawFocusOutline(context, x, y, w, h);
        }
    }
}
